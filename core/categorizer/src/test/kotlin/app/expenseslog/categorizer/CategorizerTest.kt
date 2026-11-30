package app.expenseslog.categorizer

import app.expenseslog.sms.Channel
import app.expenseslog.sms.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorizerTest {

    private val categorizer = Categorizer()

    private fun debit(name: String?, vpa: String? = null, amount: Long = 250_00, channel: Channel = Channel.UPI) =
        CategorizationInput(Direction.DEBIT, amount, name, vpa, channel)

    @Test
    fun `dictionary maps common merchants`() {
        assertEquals("food.ordering_in", categorizer.categorize(debit("zomato", "zomato@hdfcbank")).subcategoryKey)
        assertEquals("food.ordering_in", categorizer.categorize(debit("SWIGGY")).subcategoryKey)
        assertEquals("food.groceries", categorizer.categorize(debit("SWIGGY INSTAMART")).subcategoryKey)
        assertEquals("food.groceries", categorizer.categorize(debit("BLINKIT")).subcategoryKey)
        assertEquals("transport.cab", categorizer.categorize(debit("UBER INDIA")).subcategoryKey)
        assertEquals("transport.auto", categorizer.categorize(debit("RAPIDO")).subcategoryKey)
        assertEquals("transport.trains_and_flights", categorizer.categorize(debit("IRCTC")).subcategoryKey)
        assertEquals("bills.subscriptions", categorizer.categorize(debit("NETFLIX COM")).subcategoryKey)
        assertEquals("bills.electricity", categorizer.categorize(debit("BESCOM")).subcategoryKey)
    }

    @Test
    fun `amazon is shopping but asks for the subcategory`() {
        val c = categorizer.categorize(debit("AMAZON PAY", channel = Channel.CARD))
        assertEquals("shopping", c.categoryKey)
        assertEquals(null, c.subcategoryKey)
        assertTrue(c.needsReview)
        assertTrue(c.suggestions.isNotEmpty())
    }

    @Test
    fun `keyword heuristics catch local shops`() {
        assertEquals("health.medicines", categorizer.categorize(debit("SRI SAI MEDICALS")).subcategoryKey)
        assertEquals("transport.fuel", categorizer.categorize(debit("GANESH PETROLEUM")).subcategoryKey)
        assertEquals("personal.grooming", categorizer.categorize(debit("LOOKS UNISEX SALON")).subcategoryKey)
    }

    @Test
    fun `small payment to a person is uncategorized with auto and tea suggestions`() {
        val c = categorizer.categorize(debit("RAMESH KUMAR", amount = 40_00))
        assertTrue(c.isUncategorized)
        assertTrue(c.needsReview)
        assertEquals("transport.auto", c.suggestions.first())
        assertTrue("food.tea_and_snacks" in c.suggestions)
    }

    @Test
    fun `user rule beats the dictionary`() {
        val rules = listOf(CategoryRule(RuleMatch.NAME, "Swiggy", "work", "personal.education"))
        val c = Categorizer(rules).categorize(debit("SWIGGY"))
        assertEquals("personal.education", c.subcategoryKey)
        assertEquals(CategorySource.USER_RULE, c.source)
    }

    @Test
    fun `user rule on a person remembers them`() {
        val rules = listOf(CategoryRule(RuleMatch.NAME, "RAMESH KUMAR", "transport", "transport.auto"))
        val c = Categorizer(rules).categorize(debit("Ramesh  Kumar"))
        assertEquals("transport.auto", c.subcategoryKey)
        assertFalse(c.needsReview)
    }

    @Test
    fun `system rules for card bills, ATM, refunds`() {
        assertEquals("transfers.card_bill_payment",
            categorizer.categorize(debit("cred club", "cred.club@axisb").copy(isCardBillPayment = true)).subcategoryKey)
        assertEquals("transfers.cash_withdrawal",
            categorizer.categorize(debit("ATM cash withdrawal", channel = Channel.ATM)).subcategoryKey)
        val refund = CategorizationInput(Direction.CREDIT, 499_00, "AMAZON", null, Channel.OTHER, isRefund = true)
        assertEquals("income.refund", categorizer.categorize(refund).subcategoryKey)
    }

    @Test
    fun `salary and interest credits`() {
        val salary = CategorizationInput(Direction.CREDIT, 85_000_00, null, null, Channel.BANK_TRANSFER,
            text = "INR 85,000.00 credited NEFT/ACME/SALARY OCT 2026")
        assertEquals("income.salary", categorizer.categorize(salary).subcategoryKey)
        val employer = CategorizationInput(Direction.CREDIT, 85_000_00, "ACME TECHNOLOGIES PVT LTD", null, Channel.BANK_TRANSFER)
        val e = categorizer.categorize(employer)
        assertEquals("income.salary", e.subcategoryKey)
        assertTrue(e.needsReview)
        val interest = CategorizationInput(Direction.CREDIT, 312_00, null, null, Channel.OTHER, text = "Int.Pd Rs 312 credited to a/c")
        assertEquals("income.interest", categorizer.categorize(interest).subcategoryKey)
    }

    @Test
    fun `every subcategory key used by rules exists in the seed`() {
        val known = DefaultCategories.all.flatMap { c -> c.subcategories.map { it.key } }.toSet()
        val used = MerchantDictionary.entries.map { DefaultCategories.sub(it.categoryKey, it.subName) } + Legacy.map.values
        val missing = used.filterNot { it in known }
        assertTrue("unknown subcategories: $missing", missing.isEmpty())
    }
}
