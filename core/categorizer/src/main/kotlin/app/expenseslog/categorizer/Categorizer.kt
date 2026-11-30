package app.expenseslog.categorizer

import app.expenseslog.sms.Channel
import app.expenseslog.sms.Direction
import app.expenseslog.sms.ParsedTransaction

enum class RuleMatch { VPA, NAME, KEYWORD }

enum class RuleSource { USER, BUILT_IN }

/** A user correction ("always use this for this merchant") or a built-in rule. */
data class CategoryRule(
    val match: RuleMatch,
    val pattern: String,
    val categoryKey: String,
    val subcategoryKey: String?,
    val source: RuleSource = RuleSource.USER,
)

enum class Confidence { HIGH, MEDIUM, NONE }

enum class CategorySource { USER_RULE, SYSTEM, DICTIONARY, KEYWORD, NONE }

data class Categorization(
    val categoryKey: String,
    val subcategoryKey: String?,
    val confidence: Confidence,
    val source: CategorySource,
    /** Goes to "Needs your attention" on the home screen. */
    val needsReview: Boolean,
    /** Up to three subcategory keys offered as one-tap chips when [needsReview]. */
    val suggestions: List<String> = emptyList(),
) {
    val isUncategorized get() = categoryKey == DefaultCategories.UNCATEGORIZED
}

/** What the categorizer needs to know about a transaction. Works for SMS and manual entries. */
data class CategorizationInput(
    val direction: Direction,
    val amountPaise: Long,
    val counterparty: String?,
    val vpa: String?,
    val channel: Channel,
    val isRefund: Boolean = false,
    val isCardBillPayment: Boolean = false,
    /** Raw SMS text, used only for keyword hints such as "salary" or "interest". */
    val text: String = "",
) {
    companion object {
        fun from(txn: ParsedTransaction, rawText: String) = CategorizationInput(
            direction = txn.direction,
            amountPaise = txn.amountPaise,
            counterparty = txn.counterparty,
            vpa = txn.vpa,
            channel = txn.channel,
            isRefund = txn.isRefund,
            isCardBillPayment = txn.isCardBillPayment,
            text = rawText,
        )
    }
}

/**
 * Priority order from PROJECT_CONTEXT.md section 3, first match wins:
 * user rules, system rules (card bill, ATM, refunds), merchant dictionary,
 * keyword heuristics, then Uncategorized with suggestions.
 */
class Categorizer(private val userRules: List<CategoryRule> = emptyList()) {

    fun categorize(input: CategorizationInput): Categorization {
        val c = categorizeRaw(input)
        val suggestions = c.suggestions.mapNotNull { Legacy.remapSub(it) }.distinct()
        // User rules already store current keys (or a special target such as "not an expense").
        if (c.isUncategorized || c.source == CategorySource.USER_RULE) return c.copy(suggestions = suggestions)
        val cat = c.subcategoryKey?.substringBefore('.') ?: DefaultCategories.categoryOf(c.categoryKey)
        return c.copy(categoryKey = cat, suggestions = suggestions)
    }

    private fun categorizeRaw(input: CategorizationInput): Categorization {
        val name = normalise(input.counterparty)
        val vpa = input.vpa?.lowercase()?.trim()
        val handle = vpa?.substringBefore('@')?.let(::normalise).orEmpty()
        val haystack = listOf(name, handle).filter { it.isNotEmpty() }.joinToString(" ")
        val text = input.text.lowercase()

        userRule(name, vpa, haystack)?.let { return it }
        systemRule(input, text)?.let { return it }

        if (input.direction == Direction.DEBIT) {
            MerchantDictionary.match(haystack)?.let { entry ->
                return Categorization(
                    categoryKey = entry.categoryKey,
                    // Amazon-like merchants: the category is known, the subcategory needs the user.
                    subcategoryKey = if (entry.ambiguous) null else DefaultCategories.sub(entry.categoryKey, entry.subName),
                    confidence = if (entry.ambiguous) Confidence.MEDIUM else Confidence.HIGH,
                    source = CategorySource.DICTIONARY,
                    needsReview = entry.ambiguous,
                    suggestions = if (entry.ambiguous) shoppingSuggestions else emptyList(),
                )
            }
            Keywords.match(haystack)?.let { (cat, sub) ->
                return Categorization(cat, DefaultCategories.sub(cat, sub), Confidence.MEDIUM, CategorySource.KEYWORD, needsReview = false)
            }
        } else {
            incomeRule(input, haystack, text)?.let { return it }
        }

        return Categorization(
            categoryKey = DefaultCategories.UNCATEGORIZED,
            subcategoryKey = null,
            confidence = Confidence.NONE,
            source = CategorySource.NONE,
            needsReview = true,
            suggestions = suggestionsFor(input, looksLikePerson(name, vpa)),
        )
    }

    private fun userRule(name: String, vpa: String?, haystack: String): Categorization? {
        val rule = userRules.firstOrNull { r ->
            when (r.match) {
                RuleMatch.VPA -> vpa != null && vpa == r.pattern.lowercase()
                RuleMatch.NAME -> name.isNotEmpty() && name == normalise(r.pattern)
                RuleMatch.KEYWORD -> MerchantDictionary.containsWord(haystack, normalise(r.pattern))
            }
        } ?: return null
        return Categorization(rule.categoryKey, rule.subcategoryKey, Confidence.HIGH, CategorySource.USER_RULE, needsReview = false)
    }

    private fun systemRule(input: CategorizationInput, text: String): Categorization? {
        fun sys(cat: String, sub: String) =
            Categorization(cat, DefaultCategories.sub(cat, sub), Confidence.HIGH, CategorySource.SYSTEM, needsReview = false)
        return when {
            input.isCardBillPayment -> sys("transfers", "Credit card bill payment")
            input.direction == Direction.DEBIT && input.channel == Channel.ATM -> sys("misc", "Cash withdrawal (unaccounted)")
            input.direction == Direction.DEBIT && walletTopUp.containsMatchIn(text) -> sys("transfers", "Wallet top-up")
            input.direction == Direction.CREDIT && cashback.containsMatchIn(text) -> sys("refunds", "Cashback")
            input.direction == Direction.CREDIT && input.isRefund -> sys("refunds", "Refund")
            else -> null
        }
    }

    private fun incomeRule(input: CategorizationInput, haystack: String, text: String): Categorization? {
        fun inc(cat: String, sub: String, confidence: Confidence = Confidence.HIGH, review: Boolean = false) =
            Categorization(cat, DefaultCategories.sub(cat, sub), confidence, CategorySource.SYSTEM, review,
                if (review) incomeSuggestions else emptyList())
        return when {
            salary.containsMatchIn(text) || salary.containsMatchIn(haystack) -> inc("salary", "Salary")
            interest.containsMatchIn(text) -> inc("investment_income", "Interest")
            dividend.containsMatchIn(text) -> inc("investment_income", "Dividends")
            input.channel == Channel.BANK_TRANSFER && company.containsMatchIn(haystack) ->
                inc("salary", "Salary", Confidence.MEDIUM, review = true)
            else -> null
        }
    }

    private fun suggestionsFor(input: CategorizationInput, person: Boolean): List<String> = when {
        input.direction == Direction.CREDIT -> incomeSuggestions
        person && input.amountPaise <= 300_00 -> listOf(
            DefaultCategories.sub("transport", "Auto"),
            DefaultCategories.sub("food", "Tea & snacks"),
            DefaultCategories.sub("food", "Lunch"),
        )
        person -> listOf(
            DefaultCategories.sub("home", "House help"),
            DefaultCategories.sub("personal", "Family"),
            DefaultCategories.sub("transfers", "Lent or borrowed"),
        )
        else -> listOf(
            DefaultCategories.sub("food", "Groceries"),
            DefaultCategories.sub("food", "Eating out"),
            DefaultCategories.sub("shopping", "Online shopping"),
        )
    }

    companion object {
        private val walletTopUp = Regex("""add(?:ed)? money|wallet top ?-?up|loaded to (?:your )?wallet""")
        private val cashback = Regex("""cashback""")
        private val salary = Regex("""\bsalary\b|\bsal\b|payroll""")
        private val interest = Regex("""\binterest\b|\bint\.? ?(?:cr|pd|paid)\b""")
        private val dividend = Regex("""dividend|\bdiv\b""")
        private val company = Regex("""\b(pvt|private|ltd|limited|llp|inc|technologies|solutions|services|corp)\b""")
        private val personalHandles = setOf("okaxis", "okicici", "oksbi", "okhdfcbank", "ybl", "ibl", "axl", "apl", "upi", "kotak", "naviaxis", "yapl", "pthdfc", "ptsbi", "ptaxis", "ptyes")

        private val shoppingSuggestions = listOf(
            DefaultCategories.sub("shopping", "Online shopping"),
            DefaultCategories.sub("shopping", "Electronics & gadgets"),
            DefaultCategories.sub("shopping", "Home & kitchen"),
        )
        private val incomeSuggestions = listOf(
            DefaultCategories.sub("income", "Gift"),
            DefaultCategories.sub("income", "Refund"),
            DefaultCategories.sub("income", "Salary"),
        )

        fun normalise(s: String?): String =
            s.orEmpty().lowercase().replace("&", " and ").replace(Regex("""[^a-z0-9]+"""), " ").trim()

        /** A payee with no dictionary hit that reads like a person's name or a personal UPI id. */
        fun looksLikePerson(name: String, vpa: String?): Boolean {
            if (company.containsMatchIn(name)) return false
            val domain = vpa?.substringAfter('@', "")
            val handle = vpa?.substringBefore('@').orEmpty()
            if (domain != null && domain in personalHandles && !handle.startsWith("q") && !handle.startsWith("paytmqr")) return true
            val words = name.split(' ').filter { it.isNotEmpty() }
            return words.size in 1..4 && words.all { w -> w.all { it.isLetter() } } && Keywords.match(name) == null
        }
    }
}

/** Words in the payee name that hint at the category (PROJECT_CONTEXT.md section 3, step 3). */
internal object Keywords {
    private val rules: List<Triple<Regex, String, String>> = listOf(
        Triple(Regex("""\b(medical|medicals|pharma|pharmacy|chemist|chemists|drug|drugs|medicos?)\b"""), "health", "Medicines / pharmacy"),
        Triple(Regex("""\b(hospital|hospitals|nursing home)\b"""), "health", "Hospital"),
        Triple(Regex("""\b(clinic|dr|doctor|dental|dentist)\b"""), "health", "Doctor consultation"),
        Triple(Regex("""\b(diagnostics?|pathology|labs?)\b"""), "health", "Lab tests"),
        Triple(Regex("""\b(optical|opticals|eye care)\b"""), "health", "Eye care"),
        Triple(Regex("""\b(gym|fitness)\b"""), "health", "Gym / fitness"),
        Triple(Regex("""\b(petrol|petroleum|fuel|fuels|filling station|service station)\b"""), "transport", "Fuel"),
        Triple(Regex("""\b(parking)\b"""), "transport", "Parking"),
        Triple(Regex("""\b(toll|fastag)\b"""), "transport", "Tolls / FASTag"),
        Triple(Regex("""\b(motors|automobiles?|garage|tyres?)\b"""), "transport", "Vehicle service & repair"),
        Triple(Regex("""\b(restaurant|restaurants|dhaba|biryani|kitchen|hotel and restaurant|bar and restaurant|grill|pizzeria|darshini|udupi|bhavan|bhojanalaya)\b"""), "food", "Restaurants"),
        Triple(Regex("""\b(cafe|coffee)\b"""), "food", "Cafe & coffee"),
        Triple(Regex("""\b(tea|chai)\b"""), "food", "Tea & snacks"),
        Triple(Regex("""\b(bakery|bakers|sweets|sweet house|mithai)\b"""), "food", "Sweets & bakery"),
        Triple(Regex("""\b(dairy|milk)\b"""), "food", "Dairy & milk"),
        Triple(Regex("""\b(fruits?|vegetables?|sabzi)\b"""), "food", "Fruits & vegetables"),
        Triple(Regex("""\b(wines?|liquor|beer|spirits)\b"""), "food", "Alcohol"),
        Triple(Regex("""\b(supermarket|super market|kirana|provision|provisions|general stores?|mart|grocery|groceries|traders)\b"""), "food", "Groceries"),
        Triple(Regex("""\b(salon|saloon|parlour|parlor|hair|barber|unisex)\b"""), "personal_care", "Salon / haircut"),
        Triple(Regex("""\b(spa|massage)\b"""), "personal_care", "Spa / massage"),
        Triple(Regex("""\b(school|college|university|academy|institute|tuition|coaching|classes)\b"""), "education", "Coaching / tuition"),
        Triple(Regex("""\b(book|books|book depot)\b"""), "education", "Books"),
        Triple(Regex("""\b(electricity|power)\b"""), "bills", "Electricity"),
        Triple(Regex("""\b(broadband|fibernet|internet)\b"""), "bills", "Internet / broadband"),
        Triple(Regex("""\b(recharge|prepaid)\b"""), "bills", "Mobile recharge"),
        Triple(Regex("""\b(temple|mandir|gurudwara|church|masjid|devasthanam)\b"""), "gift", "Religious / temple"),
        Triple(Regex("""\b(foundation|charitable|trust|ngo)\b"""), "gift", "Donations / charity"),
        Triple(Regex("""\b(garments|fashion|textiles|tailors?|boutique|apparel)\b"""), "shopping", "Clothing"),
        Triple(Regex("""\b(footwear|shoes)\b"""), "shopping", "Footwear"),
        Triple(Regex("""\b(electronics|mobiles|computers)\b"""), "shopping", "Electronics & gadgets"),
        Triple(Regex("""\b(furniture|furnishing)\b"""), "housing", "Furniture & furnishing"),
        Triple(Regex("""\b(laundry|dry clean|drycleaners?)\b"""), "housing", "Cleaning & laundry"),
        Triple(Regex("""\b(hotels?|resort|residency|lodge|inn)\b"""), "travel", "Hotels / stays"),
        Triple(Regex("""\b(travels|tours)\b"""), "travel", "Holiday packages"),
        Triple(Regex("""\b(insurance)\b"""), "insurance", "Other insurance"),
    )

    fun match(haystack: String): Pair<String, String>? =
        rules.firstOrNull { it.first.containsMatchIn(haystack) }?.let { it.second to it.third }
}
