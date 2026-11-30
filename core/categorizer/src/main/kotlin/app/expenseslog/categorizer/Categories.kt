package app.expenseslog.categorizer

enum class CategoryKind { EXPENSE, INCOME, SYSTEM }

data class SubcategoryDef(val key: String, val name: String)

/**
 * A default category. [key] values are stable ids stored in the database; names, order,
 * icon, colour and visibility can be changed by the user in the app.
 */
data class CategoryDef(
    val key: String,
    val name: String,
    val kind: CategoryKind,
    val icon: String,
    val subcategories: List<SubcategoryDef>,
)

/**
 * Kharcha's default categories (approved screens, 2026-10-29): 8 spending categories,
 * a few income ones, and system ones that never count as spending.
 */
object DefaultCategories {

    private fun cat(key: String, name: String, kind: CategoryKind, icon: String, vararg subs: String) =
        CategoryDef(key, name, kind, icon, subs.toList().distinct().map { SubcategoryDef("$key.${slug(it)}", it) })

    fun slug(name: String): String =
        name.lowercase().replace("&", "and").replace(Regex("""[^a-z0-9]+"""), "_").trim('_')

    val expense = listOf(
        cat("food", "Food", CategoryKind.EXPENSE, "food",
            "Breakfast", "Lunch", "Dinner", "Groceries", "Eating out", "Cafes", "Ordering in", "Tea & snacks", "Party"),
        cat("transport", "Transport", CategoryKind.EXPENSE, "transport",
            "Auto", "Cab", "Metro & bus", "Fuel", "Parking & tolls", "Trains & flights"),
        cat("shopping", "Shopping", CategoryKind.EXPENSE, "shopping",
            "Clothes & shoes", "Electronics & gadgets", "Home & kitchen", "Online shopping", "Gifts"),
        cat("bills", "Bills", CategoryKind.EXPENSE, "bills",
            "Electricity", "Phone & internet", "Gas & water", "Rent", "EMI", "Subscriptions"),
        cat("fun", "Fun", CategoryKind.EXPENSE, "fun", "Movies", "Outings", "Events", "Trips"),
        cat("health", "Health", CategoryKind.EXPENSE, "health", "Medicines", "Doctor & tests", "Fitness", "Insurance"),
        cat("home", "Home", CategoryKind.EXPENSE, "home", "Supplies", "House help", "Repairs", "Furniture & appliances"),
        cat("personal", "Personal", CategoryKind.EXPENSE, "personal", "Grooming", "Education", "Family"),
    )

    val income = listOf(
        cat("income", "Money in", CategoryKind.INCOME, "income",
            "Salary", "Refund", "Gift", "Interest", "Sold", "Other"),
    )

    val system = listOf(
        cat("transfers", "Transfer", CategoryKind.SYSTEM, "transfer",
            "Own account", "Card bill payment", "Investments", "Lent or borrowed", "Cash withdrawal"),
        CategoryDef(UNCATEGORIZED, "Uncategorized", CategoryKind.SYSTEM, "uncategorized", emptyList()),
    )

    val all: List<CategoryDef> = expense + income + system

    fun byKey(key: String): CategoryDef? = all.firstOrNull { it.key == key }

    private val subKeys: Set<String> = all.flatMap { c -> c.subcategories.map { it.key } }.toSet()

    /**
     * Subcategory key for a category and subcategory name. Accepts both Kharcha names and
     * the older, longer taxonomy names (used by the merchant dictionary), which are mapped.
     */
    fun sub(categoryKey: String, name: String): String {
        val direct = "$categoryKey.${slug(name)}"
        if (direct in subKeys) return direct
        return Legacy.map["$categoryKey.${slug(name)}"] ?: Legacy.categoryFallback(categoryKey)
    }

    /** Category key that a (possibly legacy) category key now belongs to. */
    fun categoryOf(categoryKey: String): String =
        if (byKey(categoryKey) != null) categoryKey else Legacy.categoryFallback(categoryKey).substringBefore('.')

    const val UNCATEGORIZED = "uncategorized"
}

/** The first taxonomy (v0.1 / v0.2) mapped onto Kharcha's categories. */
object Legacy {
    val map: Map<String, String> = mapOf(
        "food.groceries" to "food.groceries", "food.fruits_and_vegetables" to "food.groceries",
        "food.dairy_and_milk" to "food.groceries", "food.restaurants" to "food.eating_out",
        "food.food_delivery" to "food.ordering_in", "food.date" to "food.eating_out", "food.cafe_and_coffee" to "food.cafes", "income.from_people" to "income.gift", "income.cashback" to "income.refund", "income.side_income" to "income.sold",
        "food.tea_and_snacks" to "food.tea_and_snacks", "food.street_food" to "food.tea_and_snacks",
        "food.office_meals_canteen" to "food.lunch", "food.sweets_and_bakery" to "food.tea_and_snacks",
        "food.alcohol" to "food.eating_out", "food.other" to "food.eating_out",
        "transport.cab" to "transport.cab", "transport.auto" to "transport.auto", "transport.bike_taxi" to "transport.auto",
        "transport.bus" to "transport.metro_and_bus", "transport.metro" to "transport.metro_and_bus",
        "transport.local_train" to "transport.metro_and_bus", "transport.fuel" to "transport.fuel",
        "transport.parking" to "transport.parking_and_tolls", "transport.tolls_fastag" to "transport.parking_and_tolls",
        "transport.vehicle_service_and_repair" to "transport.fuel", "transport.vehicle_insurance" to "health.insurance",
        "transport.bike_car_rental" to "transport.cab", "transport.other" to "transport.cab",
        "bills.electricity" to "bills.electricity", "bills.internet_broadband" to "bills.phone_and_internet",
        "bills.mobile_postpaid" to "bills.phone_and_internet", "bills.mobile_recharge" to "bills.phone_and_internet",
        "bills.water" to "bills.gas_and_water", "bills.gas_lpg_piped_gas" to "bills.gas_and_water",
        "bills.dth_cable" to "bills.subscriptions", "bills.society_maintenance" to "bills.rent",
        "bills.utilities_other" to "bills.gas_and_water", "bills.other" to "bills.subscriptions",
        "health.medicines_pharmacy" to "health.medicines", "health.doctor_consultation" to "health.doctor_and_tests",
        "health.hospital" to "health.doctor_and_tests", "health.lab_tests" to "health.doctor_and_tests",
        "health.dental" to "health.doctor_and_tests", "health.eye_care" to "health.doctor_and_tests",
        "health.health_insurance_premium" to "health.insurance", "health.gym_fitness" to "health.fitness",
        "health.yoga_sports" to "health.fitness", "health.other" to "health.medicines",
        "gift.gifts" to "shopping.gifts", "gift.wedding_shagun" to "shopping.gifts", "gift.festivals" to "shopping.gifts",
        "gift.donations_charity" to "personal.family", "gift.religious_temple" to "personal.family", "gift.other" to "shopping.gifts",
        "family.money_to_parents" to "personal.family", "family.money_to_siblings_relatives" to "personal.family",
        "family.household_help_maid_cook_driver" to "home.house_help", "family.kids" to "personal.family",
        "family.pets" to "personal.family", "family.elder_care" to "personal.family", "family.other" to "personal.family",
        "housing.rent" to "bills.rent", "housing.home_loan_emi" to "bills.emi", "housing.repairs_and_maintenance" to "home.repairs",
        "housing.furniture_and_furnishing" to "home.furniture_and_appliances", "housing.home_appliances" to "home.furniture_and_appliances",
        "housing.cleaning_and_laundry" to "home.supplies", "housing.security_deposit" to "bills.rent", "housing.other" to "home.supplies",
        "shopping.clothing" to "shopping.clothes_and_shoes", "shopping.footwear" to "shopping.clothes_and_shoes",
        "shopping.accessories" to "shopping.clothes_and_shoes", "shopping.electronics_and_gadgets" to "shopping.electronics_and_gadgets",
        "shopping.home_and_kitchen" to "shopping.home_and_kitchen", "shopping.online_shopping_general" to "shopping.online_shopping",
        "shopping.stationery" to "shopping.online_shopping", "shopping.other" to "shopping.online_shopping",
        "entertainment.movies" to "fun.movies", "entertainment.ott_subscriptions" to "bills.subscriptions",
        "entertainment.music_subscriptions" to "bills.subscriptions", "entertainment.events_and_concerts" to "fun.events",
        "entertainment.games" to "fun.outings", "entertainment.outings_hobbies" to "fun.outings", "entertainment.other" to "fun.outings",
        "personal_care.salon_haircut" to "personal.grooming", "personal_care.grooming_and_cosmetics" to "personal.grooming",
        "personal_care.spa_massage" to "personal.grooming", "personal_care.other" to "personal.grooming",
        "education.courses_and_certifications" to "personal.education", "education.books" to "personal.education",
        "education.school_college_fees" to "personal.education", "education.coaching_tuition" to "personal.education",
        "education.online_learning_subscriptions" to "personal.education", "education.other" to "personal.education",
        "travel.flights" to "transport.trains_and_flights", "travel.long_distance_trains" to "transport.trains_and_flights",
        "travel.intercity_bus" to "transport.trains_and_flights", "travel.hotels_stays" to "fun.trips",
        "travel.holiday_packages" to "fun.trips", "travel.visa_and_travel_docs" to "fun.trips",
        "travel.sightseeing" to "fun.trips", "travel.other" to "fun.trips",
        "emi.personal_loan_emi" to "bills.emi", "emi.vehicle_loan_emi" to "bills.emi", "emi.education_loan_emi" to "bills.emi",
        "emi.credit_card_interest_late_fee" to "bills.emi", "emi.buy_now_pay_later" to "bills.emi", "emi.other" to "bills.emi",
        "insurance.life_insurance" to "health.insurance", "insurance.term_insurance" to "health.insurance",
        "insurance.other_insurance" to "health.insurance", "insurance.other" to "health.insurance",
        "investments_out.sip_mutual_funds" to "transfers.investments", "investments_out.stocks" to "transfers.investments",
        "investments_out.fd_rd" to "transfers.investments", "investments_out.ppf_nps_epf_voluntary" to "transfers.investments",
        "investments_out.gold" to "transfers.investments", "investments_out.crypto" to "transfers.investments",
        "investments_out.other" to "transfers.investments",
        "taxes.income_tax" to "bills.emi", "taxes.property_tax" to "bills.rent", "taxes.bank_charges" to "bills.subscriptions",
        "taxes.govt_fees_challans" to "personal.family", "taxes.fines" to "personal.family", "taxes.other" to "personal.family",
        "work.work_expenses_reimbursable" to "personal.education", "work.software_and_tools" to "bills.subscriptions",
        "work.co_working" to "bills.rent", "work.other" to "bills.subscriptions",
        "misc.cash_withdrawal_unaccounted" to "transfers.cash_withdrawal", "misc.other" to "personal.family",
        "salary.salary" to "income.salary", "salary.bonus" to "income.salary", "salary.reimbursement" to "income.salary",
        "business_income.client_payment" to "income.sold", "business_income.side_income" to "income.sold",
        "investment_income.interest" to "income.interest", "investment_income.dividends" to "income.interest",
        "investment_income.maturity_redemption" to "income.interest", "investment_income.capital_gains" to "income.interest",
        "refunds.refund" to "income.refund", "refunds.cashback" to "income.refund",
        "refunds.reward_points_redeemed" to "income.refund",
        "from_people.from_family" to "income.gift", "from_people.from_friends_repayment" to "income.gift",
        "from_people.gifts_received" to "income.gift", "other_income.rent_received" to "income.other",
        "other_income.sold_items" to "income.other", "other_income.other" to "income.other",
        "transfers.self_transfer_between_own_accounts" to "transfers.own_account",
        "transfers.credit_card_bill_payment" to "transfers.card_bill_payment", "transfers.wallet_top_up" to "transfers.own_account",
        "lent_borrowed.lent_to_someone" to "transfers.lent_or_borrowed", "lent_borrowed.repayment_received" to "transfers.lent_or_borrowed",
        "lent_borrowed.borrowed" to "transfers.lent_or_borrowed", "lent_borrowed.repaid" to "transfers.lent_or_borrowed",
    )

    private val catFallback = mapOf(
        "food" to "food.eating_out", "transport" to "transport.cab", "bills" to "bills.subscriptions",
        "health" to "health.medicines", "gift" to "shopping.gifts", "family" to "personal.family", "housing" to "home.supplies",
        "shopping" to "shopping.online_shopping", "entertainment" to "fun.outings", "personal_care" to "personal.grooming",
        "education" to "personal.education", "travel" to "fun.trips", "emi" to "bills.emi", "insurance" to "health.insurance",
        "investments_out" to "transfers.investments", "taxes" to "personal.family", "work" to "bills.subscriptions",
        "misc" to "personal.family", "salary" to "income.salary", "business_income" to "income.sold",
        "investment_income" to "income.interest", "refunds" to "income.refund", "from_people" to "income.gift",
        "other_income" to "income.other", "transfers" to "transfers.own_account", "lent_borrowed" to "transfers.lent_or_borrowed",
        "fun" to "fun.outings", "home" to "home.supplies", "personal" to "personal.family", "income" to "income.other",
    )

    fun categoryFallback(categoryKey: String): String = catFallback[categoryKey] ?: "personal.family"

    /** Any stored subcategory key (old or new) as a Kharcha key, or null for Uncategorized. */
    fun remapSub(subKey: String?): String? = subKey?.let { map[it] ?: it }
}
