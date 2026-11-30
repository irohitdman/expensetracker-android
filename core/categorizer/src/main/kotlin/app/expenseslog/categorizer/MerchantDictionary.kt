package app.expenseslog.categorizer

/**
 * Built-in mapping of common Indian merchants and billers. Patterns are matched as whole
 * words against the cleaned payee name plus the UPI handle, so `swiggy` matches
 * "SWIGGY", "swiggy@icici" and "Bundl Technologies Swiggy". More specific entries come
 * first: "swiggy instamart" must win over "swiggy".
 */
object MerchantDictionary {

    data class Entry(val patterns: List<String>, val categoryKey: String, val subName: String, val ambiguous: Boolean = false)

    private fun e(cat: String, sub: String, vararg p: String) = Entry(p.toList(), cat, sub)
    private fun ambiguous(cat: String, sub: String, vararg p: String) = Entry(p.toList(), cat, sub, ambiguous = true)

    val entries: List<Entry> = listOf(
        // Food
        e("food", "Groceries", "swiggy instamart", "instamart", "bigbasket", "bb now", "blinkit", "grofers", "zepto",
            "dmart", "avenue supermarts", "jiomart", "more retail", "spencers", "nature s basket", "ratnadeep",
            "star bazaar", "reliance fresh", "reliance smart", "smart bazaar", "dunzo", "kpn fresh", "flipkart minutes"),
        e("food", "Ordering in", "zomato", "swiggy", "eatsure", "box8", "faasos", "rebel foods", "dominos",
            "domino s", "pizza hut", "eat club"),
        e("food", "Dairy & milk", "country delight", "milkbasket", "amul", "nandini", "mother dairy", "akshayakalpa"),
        e("food", "Cafe & coffee", "starbucks", "tata starbucks", "third wave", "blue tokai", "cafe coffee day", "ccd",
            "barista", "costa coffee"),
        e("food", "Tea & snacks", "chai point", "chaayos", "chai sutta"),
        e("food", "Restaurants", "mcdonalds", "mcdonald s", "kfc", "burger king", "subway", "haldiram", "barbeque nation",
            "truffles", "meghana foods", "paradise biryani", "wow momo"),
        e("food", "Sweets & bakery", "theobroma", "karachi bakery", "anand sweets"),
        // Transport
        e("transport", "Bike taxi", "rapido"),
        e("transport", "Cab", "uber", "ola", "olacabs", "ani technologies", "blusmart", "meru"),
        e("transport", "Metro", "dmrc", "delhi metro", "bmrcl", "namma metro", "mumbai metro", "mmrcl", "hmrl",
            "chennai metro", "kochi metro"),
        e("transport", "Local train", "mumbai suburban"),
        e("transport", "Bus", "bmtc", "dtc"),
        e("transport", "Fuel", "indian oil", "iocl", "hpcl", "hindustan petroleum", "bpcl", "bharat petroleum",
            "shell", "nayara", "jio bp"),
        e("transport", "Tolls / FASTag", "fastag", "nhai", "netc"),
        e("transport", "Parking", "parking"),
        // Bills
        e("bills", "Mobile recharge", "airtel", "jio", "reliance jio", "vodafone", "vi", "vodafone idea", "bsnl"),
        e("bills", "Electricity", "bescom", "msedcl", "mahadiscom", "tata power", "adani electricity", "bses",
            "tneb", "tangedco", "tsspdcl", "kseb", "cesc", "uppcl", "pspcl", "torrent power", "electricity"),
        e("bills", "Internet / broadband", "act fibernet", "atria convergence", "hathway", "excitel", "jiofiber",
            "airtel xstream fiber", "you broadband"),
        e("bills", "Gas / LPG / piped gas", "indane", "hp gas", "bharat gas", "mahanagar gas", "igl",
            "indraprastha gas", "gail gas", "adani total gas"),
        e("bills", "DTH / cable", "tata play", "tata sky", "dish tv", "d2h", "sun direct"),
        e("bills", "Water", "bwssb", "water board", "jal board"),
        e("bills", "Society maintenance", "nobroker", "mygate", "apnacomplex"),
        // Health
        e("health", "Medicines / pharmacy", "apollo pharmacy", "apollopharmacy", "apollo", "pharmeasy", "tata 1mg", "1mg", "netmeds",
            "medplus", "wellness forever", "truemeds"),
        e("health", "Lab tests", "thyrocare", "dr lal", "lal pathlabs", "metropolis", "healthians", "redcliffe"),
        e("health", "Doctor consultation", "practo", "mfine"),
        e("health", "Gym / fitness", "cult fit", "cultfit", "curefit", "cure fit", "gold s gym", "anytime fitness"),
        // Entertainment
        e("entertainment", "OTT subscriptions", "netflix", "hotstar", "disney", "jiohotstar", "prime video",
            "sonyliv", "zee5", "jiocinema", "youtube premium"),
        e("entertainment", "Music subscriptions", "spotify", "gaana", "jiosaavn", "apple music", "youtube music"),
        e("entertainment", "Movies", "bookmyshow", "pvr", "inox", "cinepolis"),
        e("entertainment", "Events & concerts", "insider", "paytm insider", "skillbox"),
        // Travel
        e("travel", "Long-distance trains", "irctc"),
        e("travel", "Flights", "indigo", "interglobe", "air india", "akasa", "spicejet", "vistara"),
        e("travel", "Intercity bus", "redbus", "abhibus", "zingbus", "intrcity"),
        e("travel", "Hotels / stays", "oyo", "airbnb", "treebo", "fabhotels", "booking com", "agoda", "zostel"),
        e("travel", "Holiday packages", "makemytrip", "goibibo", "yatra", "cleartrip", "easemytrip", "ixigo"),
        // Shopping
        e("shopping", "Clothing", "myntra", "ajio", "max fashion", "westside", "zudio", "pantaloons", "h m",
            "uniqlo", "decathlon"),
        e("shopping", "Electronics & gadgets", "croma", "reliance digital", "vijay sales", "apple india", "samsung"),
        e("shopping", "Home & kitchen", "ikea", "pepperfry", "urban ladder", "home centre"),
        e("shopping", "Footwear", "bata", "metro shoes", "mochi"),
        ambiguous("shopping", "Online shopping (general)", "amazon", "amazon pay", "amazonpay", "flipkart", "meesho",
            "nykaa", "snapdeal", "tata cliq", "jiomart online"),
        // Personal care
        e("personal_care", "Salon / haircut", "naturals", "lakme salon", "green trends", "toni guy", "jawed habib",
            "urban company", "urbanclap"),
        // Education
        e("education", "Online learning subscriptions", "coursera", "udemy", "unacademy", "byju", "upgrad", "linkedin"),
        e("education", "Books", "kindle", "sapna book", "crossword"),
        // Investments (outflow)
        e("investments_out", "Stocks", "zerodha", "upstox", "angel one", "angel broking", "dhan app", "icici securities"),
        e("investments_out", "SIP / mutual funds", "groww", "kuvera", "coin by zerodha", "paytm money", "bse star",
            "mf utilities", "cams", "kfintech", "kfin", "sbi mutual", "hdfc mutual", "icici prudential mf",
            "nippon india mf", "axis mutual", "mirae", "parag parikh", "ppfas", "indmoney"),
        e("investments_out", "Gold", "safegold", "mmtc pamp", "augmont"),
        e("investments_out", "PPF / NPS / EPF voluntary", "nps trust", "protean nps", "nsdl nps"),
        // Insurance
        e("insurance", "Life insurance", "lic", "life insurance corporation", "hdfc life", "icici prudential life",
            "sbi life", "max life", "tata aia"),
        e("health", "Health insurance premium", "star health", "niva bupa", "care health", "hdfc ergo", "acko health"),
        e("transport", "Vehicle insurance", "acko", "digit insurance", "go digit"),
        // EMI & loans
        e("emi", "Personal loan EMI", "bajaj finance", "bajaj finserv", "tata capital", "hdb financial",
            "home credit", "fullerton"),
        e("emi", "Buy-now-pay-later", "simpl", "lazypay", "zestmoney", "slice"),
        // Taxes
        e("taxes", "Income tax", "income tax", "incometax", "itd", "cbdt"),
        e("taxes", "Govt fees / challans", "parivahan", "echallan", "e challan", "passport seva"),
        // Work
        e("work", "Software & tools", "google workspace", "microsoft", "github", "notion", "figma", "atlassian",
            "openai", "anthropic", "zoom"),
        e("work", "Co-working", "wework", "awfis", "91springboard", "cowrks", "smartworks"),
    )

    /** Sorted longest pattern first, so specific names win over generic ones. */
    private val ordered: List<Pair<String, Entry>> =
        entries.flatMap { entry -> entry.patterns.map { it to entry } }.sortedByDescending { it.first.length }

    fun match(normalisedHaystack: String): Entry? =
        ordered.firstOrNull { (pattern, _) -> containsWord(normalisedHaystack, pattern) }?.second

    internal fun containsWord(haystack: String, word: String): Boolean {
        var idx = haystack.indexOf(word)
        while (idx >= 0) {
            val beforeOk = idx == 0 || haystack[idx - 1] == ' '
            val end = idx + word.length
            val afterOk = end == haystack.length || haystack[end] == ' '
            if (beforeOk && afterOk) return true
            idx = haystack.indexOf(word, idx + 1)
        }
        return false
    }
}
