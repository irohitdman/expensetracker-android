package app.expenseslog.sms

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Turns one bank / UPI / card SMS into a [SmsParseResult].
 *
 * The flow follows PROJECT_CONTEXT.md section 4: filter by sender and keywords, throw away
 * OTPs and anything that is not a completed transaction, then extract fields. Bank-specific
 * counterparty patterns run before the generic ones. Anything that looks like money moved
 * but cannot be read comes back as [SmsParseResult.Unparsed] so it is never dropped silently.
 *
 * Pure Kotlin with no Android dependencies, so it is covered by plain JVM fixture tests.
 */
object SmsParser {

    fun parse(sender: String, body: String, receivedAt: LocalDateTime): SmsParseResult {
        val header = Senders.headerId(sender)
            ?: return SmsParseResult.Ignored(IgnoreReason.NOT_FINANCIAL_SENDER)
        val bank = Senders.bankFor(header) ?: Senders.walletFor(header)
        val isKnownSender = bank != null

        val text = normalise(body)
        val lower = text.lowercase()

        val debitVerb = Patterns.debitVerb.find(lower)
        val creditVerb = Patterns.creditVerb.find(lower)
        val hasCompletedVerb = debitVerb != null || creditVerb != null

        if (Patterns.otp.containsMatchIn(lower) && !hasCompletedVerb) {
            return SmsParseResult.Ignored(IgnoreReason.OTP)
        }
        if (Patterns.failed.containsMatchIn(lower)) {
            return SmsParseResult.Ignored(IgnoreReason.FAILED_OR_DECLINED)
        }
        if (Patterns.futureDebit.containsMatchIn(lower)) {
            return SmsParseResult.Ignored(IgnoreReason.REMINDER_OR_MANDATE)
        }
        if (!hasCompletedVerb) {
            val reason = when {
                Patterns.promo.containsMatchIn(lower) -> IgnoreReason.PROMOTIONAL
                Patterns.reminderWeak.containsMatchIn(lower) -> IgnoreReason.REMINDER_OR_MANDATE
                Patterns.balanceOnly.containsMatchIn(lower) -> IgnoreReason.BALANCE_OR_STATEMENT
                else -> null
            }
            if (reason != null) return SmsParseResult.Ignored(reason)
        }

        val amounts = Amounts.find(text)
        val txnAmount = amounts.firstOrNull { it.kind == Amounts.Kind.TRANSACTION }?.paise
            ?: Amounts.fallbackTransactionAmount(lower)

        if (!hasCompletedVerb) {
            // Money words without a verb we understand: worth a human look if a bank sent it.
            return if (isKnownSender && txnAmount != null && Patterns.accountish.containsMatchIn(lower)) {
                SmsParseResult.Unparsed("No debit/credit word found", bank, txnAmount)
            } else {
                SmsParseResult.Ignored(IgnoreReason.NOT_A_TRANSACTION)
            }
        }
        if (txnAmount == null || txnAmount <= 0) {
            return if (isKnownSender) {
                SmsParseResult.Unparsed("Could not read the amount", bank, null)
            } else {
                SmsParseResult.Ignored(IgnoreReason.NOT_A_TRANSACTION)
            }
        }

        val direction = when {
            debitVerb == null -> Direction.CREDIT
            creditVerb == null -> Direction.DEBIT
            debitVerb.range.first <= creditVerb.range.first -> Direction.DEBIT
            else -> Direction.CREDIT
        }

        val last4 = Fields.last4(text)
        val vpa = Fields.vpa(text)
        val reference = Fields.reference(text)

        if (!isKnownSender) {
            // Unknown alphabetic senders get through only with strong transaction signals.
            if (last4 == null && vpa == null && reference == null) {
                return SmsParseResult.Ignored(IgnoreReason.NOT_A_TRANSACTION)
            }
        }
        if (Patterns.strongPromo.containsMatchIn(lower) && last4 == null && reference == null) {
            return SmsParseResult.Ignored(IgnoreReason.PROMOTIONAL)
        }

        val balance = amounts.firstOrNull { it.kind == Amounts.Kind.BALANCE }?.paise
        val limit = amounts.firstOrNull { it.kind == Amounts.Kind.LIMIT }?.paise
        val instrumentType = Fields.instrumentType(lower, header, balance != null, limit != null)
        val channel = Fields.channel(lower, vpa != null, instrumentType)

        val counterpartyFromText = Counterparty.extract(text, direction, header, channel)
        val counterparty = counterpartyFromText ?: vpa?.let { Counterparty.nameFromVpa(it) }
            ?: if (channel == Channel.ATM) "ATM cash withdrawal" else null

        val isRefund = direction == Direction.CREDIT && Patterns.refund.containsMatchIn(lower)
        val isCardBillPayment = when (direction) {
            Direction.CREDIT -> instrumentType == InstrumentType.CREDIT_CARD &&
                Patterns.cardPaymentReceived.containsMatchIn(lower)
            Direction.DEBIT -> instrumentType != InstrumentType.CREDIT_CARD &&
                Patterns.cardBillPaymentOut.containsMatchIn(lower + " " + (vpa ?: ""))
        }

        val (occurredAt, fromReceived) = Dates.resolve(text, receivedAt)

        return SmsParseResult.Transaction(
            ParsedTransaction(
                amountPaise = txnAmount,
                direction = direction,
                channel = channel,
                instrumentType = instrumentType,
                last4 = last4,
                bank = bank,
                counterparty = counterparty,
                vpa = vpa,
                occurredAt = occurredAt,
                occurredAtFromReceivedTime = fromReceived,
                reference = reference,
                balancePaise = balance,
                availableLimitPaise = limit,
                isRefund = isRefund,
                isCardBillPayment = isCardBillPayment,
            )
        )
    }

    /** Collapse whitespace and newlines; many banks now send multi-line alerts. */
    internal fun normalise(body: String): String =
        body.replace(' ', ' ').replace(Regex("""\s*\n\s*"""), " \n ").replace(Regex("""[ \t]+"""), " ").trim()
}

internal object Patterns {
    private const val I = "(?i)"

    val debitVerb = Regex("""\b(debited|has a debit|spent|sent|paid|withdrawn|withdrawal|deducted|charged|purchased?|used at|used for|transferred)\b""")
    val creditVerb = Regex("""\b(credited|received|deposited|refunded|refund|reversed|reversal)\b""")

    val otp = Regex("""\b(otp|one[ -]time password|verification code|auth(?:entication)? code)\b""")
    val failed = Regex("""\b(failed|declined|unsuccessful|was not successful|could not be (?:processed|completed)|rejected|insufficient (?:funds|balance))\b""")

    /** Future money movement or a request, never a transaction. */
    val futureDebit = Regex(
        """will be (?:debited|charged|deducted|auto-?debited)|to be debited|is scheduled (?:to|for)|scheduled for debit|has requested|is requesting|collect request|request(?:ed)? (?:of|for) (?:rs|inr|₹)"""
    )

    /** Only counts when there is no completed-transaction verb. */
    val reminderWeak = Regex("""\bdue\b|mandate|autopay|statement|bill (?:is )?generated|e-?nach|registered""")
    val balanceOnly = Regex("""\b(bal|balance|avl|available)\b""")
    val promo = Regex("""pre-?approved|eligible|\boffer|apply now|\bavail\b|limited period|congrat|\bwin\b|lucky|up ?to|discount|% off|click|t&c|instant loan|loan of|credit limit""")
    val strongPromo = Regex("""\bt&c|apply now|click here|download (?:the )?app|use code|valid till|offer valid""")

    val accountish = Regex("""a/c|acct|account|\bcard\b|\bupi\b|wallet""")
    val refund = Regex("""refund|reversal|reversed|cashback""")
    val cardPaymentReceived = Regex("""payment|paid""")
    val cardBillPaymentOut = Regex("""\bcred(?:\.club|club)?\b|credit ?card|\bcc (?:bill|payment)|card ?bill|cardpay""")
}

internal object Amounts {
    enum class Kind { TRANSACTION, BALANCE, LIMIT }
    data class Found(val paise: Long, val kind: Kind)

    private val currencyAmount = Regex("""(?i)(?<![a-z])(?:rs\.?|inr|₹)\s*:?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
    private val balanceContext = Regex("""(?i)\b(bal|balance|avbl|avl\.? bal|available bal\w*|clr bal)\b""")
    private val limitContext = Regex("""(?i)\b(lmt|limit|avl\.? lmt|available limit|credit limit)\b""")
    private val fallback = Regex("""(?:debited|credited|withdrawn)\s+(?:by|for|with|of)\s+(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")

    fun find(text: String): List<Found> {
        val out = mutableListOf<Found>()
        var lastEnd = 0
        for (m in currencyAmount.findAll(text)) {
            val paise = toPaise(m.groupValues[1]) ?: continue
            val from = maxOf(lastEnd, m.range.first - 30)
            val before = text.substring(from, m.range.first)
            val kind = when {
                limitContext.containsMatchIn(before) -> Kind.LIMIT
                balanceContext.containsMatchIn(before) -> Kind.BALANCE
                else -> Kind.TRANSACTION
            }
            out += Found(paise, kind)
            lastEnd = m.range.last + 1
        }
        return out
    }

    fun fallbackTransactionAmount(lower: String): Long? =
        fallback.find(lower)?.groupValues?.get(1)?.let(::toPaise)

    fun toPaise(raw: String): Long? {
        val cleaned = raw.replace(",", "").trimEnd('.')
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('.')
        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = when {
            parts.size < 2 -> 0L
            parts[1].length == 1 -> parts[1].toLong() * 10
            else -> parts[1].take(2).toLong()
        }
        return rupees * 100 + paise
    }
}

internal object Fields {
    private val last4Keyword = Regex(
        """(?i)\b(?:a/c|acct|account|ac|card)\.?\s*(?:no\.?|number|num)?\s*(?:ending\s*(?:with|in)?)?\s*[:\-]?\s*[x*#.]*\s?(\d{3,6})\b"""
    )
    private val last4Masked = Regex("""(?i)(?<![a-z0-9])[x*]{2,}(\d{3,6})\b""")
    private val vpaRegex = Regex("""(?i)\b([a-z0-9][a-z0-9.\-_]{1,}@[a-z][a-z0-9]{1,})(?!\.[a-z])\b""")
    private val refAxis = Regex("""(?i)upi/p2[am]/(\d{6,})""")
    private val refKeyword = Regex(
        """(?i)(?:upi\s*ref(?:erence)?(?:\s*no\.?)?|ref(?:erence)?\s*(?:no\.?|number|id)?|refno|rrn|utr(?:\s*no\.?)?|txn\s*(?:id|no\.?|ref)|transaction\s*(?:id|ref(?:erence)?)(?:\s*no\.?)?|\bupi(?:\s*txn)?)\s*[:.#\-]*\s*(?:is\s*)?([a-z0-9]*\d[a-z0-9]{5,})"""
    )
    private val ref12 = Regex("""(?<!\d)(\d{12})(?!\d)""")

    fun last4(text: String): String? {
        val raw = last4Keyword.find(text)?.groupValues?.get(1) ?: last4Masked.find(text)?.groupValues?.get(1)
        return raw?.takeLast(4)
    }

    fun vpa(text: String): String? = vpaRegex.find(text)?.groupValues?.get(1)?.lowercase()

    fun reference(text: String): String? =
        (refAxis.find(text) ?: refKeyword.find(text) ?: ref12.find(text))?.groupValues?.get(1)?.uppercase()

    fun instrumentType(lower: String, header: String, hasBalance: Boolean, hasLimit: Boolean): InstrumentType {
        val wallet = Senders.walletFor(header) != null
        return when {
            "upi lite" in lower -> InstrumentType.UPI_LITE
            Regex("""\bcredit ?card\b""").containsMatchIn(lower) -> InstrumentType.CREDIT_CARD
            Regex("""\bdebit ?card\b""").containsMatchIn(lower) -> InstrumentType.DEBIT_CARD
            Regex("""\bcard\b""").containsMatchIn(lower) ->
                if (hasLimit || !hasBalance) InstrumentType.CREDIT_CARD else InstrumentType.DEBIT_CARD
            wallet || "wallet" in lower -> InstrumentType.WALLET
            Regex("""a/c|acct|account|\bac\b""").containsMatchIn(lower) -> InstrumentType.ACCOUNT
            else -> InstrumentType.UNKNOWN
        }
    }

    fun channel(lower: String, hasVpa: Boolean, instrument: InstrumentType): Channel = when {
        Regex("""\batm\b|withdrawn|cash withdrawal""").containsMatchIn(lower) -> Channel.ATM
        Regex("""\b(neft|imps|rtgs)\b""").containsMatchIn(lower) -> Channel.BANK_TRANSFER
        Regex("""\b(nach|ach|auto ?debit|autopay|e-?mandate|standing instruction)\b""").containsMatchIn(lower) -> Channel.AUTO_DEBIT
        hasVpa || Regex("""\bupi\b|\bvpa\b""").containsMatchIn(lower) -> Channel.UPI
        instrument == InstrumentType.CREDIT_CARD || instrument == InstrumentType.DEBIT_CARD -> Channel.CARD
        instrument == InstrumentType.WALLET -> Channel.WALLET
        else -> Channel.OTHER
    }
}

internal object Counterparty {
    private const val END =
        """(?=\s+on\s|\s+on$|\s+ref|\s*\(|\.\s|\.$|\s+upi\b|\s*;|\s+avl|\s+avbl|\s+via\b|\s+using\b|\s*,|\s*\n|\s+not you|\s+if not|\s+info|\s+bal\b|\s+from\s|\s+(?:has|is|was)\b|$)"""

    private val axis = Regex("""(?i)upi/p2[am]/\d+/([^/\n]+)""")
    private val iciciCredited = Regex("""(?i);\s*([^;\n]+?)\s+credited""")
    private val sbiTrf = Regex("""(?i)\btrf to\s+(.+?)$END""")
    private val at = Regex("""(?i)\bat\s+(.+?)$END""")
    private val cardOn = Regex("""(?i)\bon\s+([a-z][a-z0-9 &'.*\-]{2,}?)$END""")
    private val to = Regex("""(?i)\bto\s+(?:vpa\s+)?(.+?)$END""")
    private val from = Regex("""(?i)\bfrom\s+(?:vpa\s+)?(.+?)$END""")
    private val by = Regex("""(?i)\bby\s+(?:upi\s+)?(?:from\s+)?(.+?)$END""")

    private val rejectWords = Regex(
        """(?i)a/c|acct|account|\byour\b|\bcard\b|\bbank\b|x{2,}\d|\*\d|^(?:rs|inr|₹|\d)|^(?:upi|vpa|you|u|the|ur|self|date|neft|imps|rtgs)$"""
    )
    /** A date like "Oct 26" or "October-2026", not a merchant that starts like a month ("DECATHLON"). */
    private val months = Regex("""(?i)^(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*[\s\-,]*\d""")

    fun extract(text: String, direction: Direction, header: String, channel: Channel): String? {
        val candidates = buildList {
            add(axis)
            if (direction == Direction.DEBIT) {
                add(iciciCredited)
                add(sbiTrf)
                add(at)
                if (channel == Channel.CARD) add(cardOn)
                add(to)
            } else {
                add(from)
                add(by)
                add(at)
            }
        }
        for (regex in candidates) {
            for (m in regex.findAll(text)) {
                val cleaned = clean(m.groupValues[1]) ?: continue
                return cleaned
            }
        }
        return null
    }

    private fun clean(raw: String): String? {
        var s = raw.trim().trimEnd('.', ',', '-', ':', ' ')
        s = s.removePrefix("VPA ").removePrefix("vpa ").trim()
        if (s.contains('@')) s = nameFromVpa(s) ?: return null
        if (s.length < 2 || s.length > 50) return null
        if (rejectWords.containsMatchIn(s)) return null
        if (months.containsMatchIn(s)) return null
        return s
    }

    private val merchantQr = Regex("""^(paytmqr|q\d|bharatpe|upiqr|qr\d|mab\d|gpay-|\d)""")

    /** `zomato@hdfcbank` -> "zomato". Phone-number and QR handles carry no name. */
    fun nameFromVpa(vpa: String): String? {
        val handle = vpa.substringBefore('@').lowercase()
        if (merchantQr.containsMatchIn(handle)) return null
        val words = handle.replace(Regex("""[._\-]+"""), " ").replace(Regex("""\d+"""), " ").trim()
        if (words.length < 2) return null
        return words.split(Regex("""\s+""")).joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }
}

internal object Dates {
    private val monthNames = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val numeric = Regex("""(?<!\d)(\d{1,2})[-/.](\d{1,2})[-/.](\d{4}|\d{2})(?!\d)""")
    private val iso = Regex("""(?<!\d)(\d{4})-(\d{2})-(\d{2})(?!\d)""")
    private val named = Regex("""(?i)(?<!\d)(\d{1,2})[-\s]?(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*[-\s,]*(\d{4}|\d{2})(?!\d)""")
    private val time = Regex("""(?i)(?<!\d)(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(am|pm)?""")

    fun resolve(text: String, receivedAt: LocalDateTime): Pair<LocalDateTime, Boolean> {
        val date = findDate(text)?.takeIf { plausible(it, receivedAt.toLocalDate()) }
            ?: return receivedAt to true
        val t = findTime(text)
        return when {
            t != null -> LocalDateTime.of(date, t) to false
            date == receivedAt.toLocalDate() -> receivedAt to true
            else -> date.atTime(12, 0) to true
        }
    }

    private fun plausible(date: LocalDate, received: LocalDate): Boolean =
        !date.isAfter(received.plusDays(1)) && !date.isBefore(received.minusDays(400))

    private fun year(raw: String): Int = raw.toInt().let { if (raw.length == 2) 2000 + it else it }

    private fun findDate(text: String): LocalDate? {
        iso.find(text)?.let { m ->
            runCatching { return LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }
        }
        named.find(text)?.let { m ->
            val month = monthNames.indexOf(m.groupValues[2].lowercase().take(3)) + 1
            runCatching { return LocalDate.of(year(m.groupValues[3]), month, m.groupValues[1].toInt()) }
        }
        numeric.find(text)?.let { m ->
            runCatching { return LocalDate.of(year(m.groupValues[3]), m.groupValues[2].toInt(), m.groupValues[1].toInt()) }
        }
        return null
    }

    private fun findTime(text: String): LocalTime? {
        val m = time.find(text) ?: return null
        var h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        val sec = m.groupValues[3].toIntOrNull() ?: 0
        when (m.groupValues[4].lowercase()) {
            "pm" -> if (h < 12) h += 12
            "am" -> if (h == 12) h = 0
        }
        return runCatching { LocalTime.of(h, min, sec) }.getOrNull()
    }
}
