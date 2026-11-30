package app.expenseslog.sms

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Runs every case in the `.sms` files in `src/test/resources/fixtures` and, when present, Rohit's real
 * masked samples in `.sms` files in `samples` at the project root. All mismatches are reported together.
 */
class SmsParserFixtureTest {

    private fun allFixtures(): List<SmsFixture> {
        val bundled = File(javaClass.classLoader.getResource("fixtures")!!.toURI())
            .listFiles { f -> f.extension == "sms" }!!.sortedBy { it.name }
        val samples = File("../../samples").listFiles { f -> f.extension == "sms" }?.sortedBy { it.name }.orEmpty()
        return (bundled + samples).flatMap(SmsFixtures::parseFile)
    }

    @Test
    fun `all fixtures parse as expected`() {
        val fixtures = allFixtures()
        assertTrue("no fixtures found", fixtures.isNotEmpty())
        val failures = fixtures.flatMap { check(it) }
        assertTrue(
            "${failures.size} mismatch(es) across ${fixtures.size} fixtures:\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }

    private fun check(f: SmsFixture): List<String> {
        val result = SmsParser.parse(f.sender, f.body, f.received)
        val actual = describe(result)
        return f.expect.mapNotNull { (key, want) ->
            val got = actual[key]
            if (got == want) null else "  [${f.file} / ${f.name}] $key: expected '$want' but was '$got'  (result=$result)"
        }
    }

    private fun describe(r: SmsParseResult): Map<String, String?> = when (r) {
        is SmsParseResult.Ignored -> mapOf("kind" to "IGNORED", "reason" to r.reason.name)
        is SmsParseResult.Unparsed -> mapOf("kind" to "UNPARSED", "reason" to r.reason)
        is SmsParseResult.Transaction -> with(r.txn) {
            mapOf(
                "kind" to "TRANSACTION",
                "amount" to rupees(amountPaise),
                "direction" to direction.name,
                "last4" to last4,
                "counterparty" to counterparty,
                "vpa" to vpa,
                "ref" to reference,
                "channel" to channel.name,
                "instrument" to instrumentType.name,
                "balance" to balancePaise?.let(::rupees),
                "limit" to availableLimitPaise?.let(::rupees),
                "date" to occurredAt.format(minuteFormat),
                "refund" to isRefund.toString(),
                "ccbill" to isCardBillPayment.toString(),
            )
        }
    }

    private val minuteFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    private fun rupees(paise: Long) = "%d.%02d".format(paise / 100, paise % 100)

    @Test
    fun `received time is used when the SMS has no date`() {
        val received = LocalDateTime.of(2026, 10, 27, 9, 30)
        val r = SmsParser.parse("VM-HDFCBK", "Rs 100 debited from A/c XX1234 to VPA abc@ybl. UPI Ref 430100002222", received)
        val txn = (r as SmsParseResult.Transaction).txn
        assertTrue(txn.occurredAt == received && txn.occurredAtFromReceivedTime)
    }

    @Test
    fun `amounts with Indian grouping parse to paise`() {
        assertTrue(Amounts.toPaise("1,23,456.78") == 12345678L)
        assertTrue(Amounts.toPaise("120.5") == 12050L)
        assertTrue(Amounts.toPaise("500") == 50000L)
    }

    @Test
    fun `sender ids are matched on the 6 character header`() {
        assertTrue(Senders.headerId("AD-HDFCBK-S") == "HDFCBK")
        assertTrue(Senders.headerId("HDFCBK") == "HDFCBK")
        assertTrue(Senders.headerId("+919812345678") == null)
        assertTrue(Senders.headerId("57575701") == null)
    }
}
