package app.expenseslog.data

/**
 * How a spend was paid (approved payment-mode spec, 2026-10-31). Six built-in modes, plus the
 * user's own (payment_modes table). SMS rows are read from the parser's channel; a hand-set
 * mode is stored in [TransactionEntity.paymentMode]. Manual entries default to Cash.
 */
object PaymentModes {
    data class Mode(val key: String, val name: String, val icon: String, val builtIn: Boolean = true)

    const val CASH = "cash"
    const val UPI = "upi"
    const val CARD = "card"
    const val BANK = "bank"
    const val WALLET = "wallet"
    const val AUTO_DEBIT = "autodebit"

    val BUILT_IN = listOf(
        Mode(CASH, "Cash", "banknote"),
        Mode(UPI, "UPI", "qr-code"),
        Mode(CARD, "Card", "credit-card"),
        Mode(BANK, "Bank transfer", "landmark"),
        Mode(WALLET, "Wallet", "wallet"),
        Mode(AUTO_DEBIT, "Auto-debit", "repeat"),
    )

    /** Icons offered for a new mode. */
    val USER_ICONS = listOf("banknote", "qr-code", "credit-card", "landmark", "wallet", "repeat", "gift", "ticket", "coins", "smartphone", "piggy-bank", "store")

    /** User modes, kept in memory for labels (loaded by ExpensesApp, refreshed on change). */
    @Volatile var custom: List<Mode> = emptyList()

    fun all(includeHidden: Boolean = false, hidden: Set<String> = emptySet()): List<Mode> =
        BUILT_IN + custom.filter { includeHidden || it.key !in hidden }

    fun byKey(key: String): Mode = (BUILT_IN + custom).firstOrNull { it.key == key } ?: BUILT_IN.first { it.key == BANK }

    fun keyOf(t: TransactionEntity): String = t.paymentMode ?: when {
        t.source == TxnSource.MANUAL -> CASH
        else -> when (t.channel) {
            "UPI" -> UPI
            "CARD" -> CARD
            "AUTO_DEBIT" -> AUTO_DEBIT
            "WALLET" -> WALLET
            else -> BANK
        }
    }

    fun of(t: TransactionEntity): Mode = byKey(keyOf(t))

    /** SMS debit with no mode words: shown as "Guessed". */
    fun guessed(t: TransactionEntity): Boolean = t.paymentMode == null && t.source == TxnSource.SMS && t.channel in setOf(null, "OTHER")

    /** Card type for instruments: ACCOUNT rows serve UPI, Bank transfer and Auto-debit. */
    fun modeForInstrument(type: String): String = when (type) {
        "CREDIT_CARD", "DEBIT_CARD" -> CARD
        "WALLET" -> WALLET
        else -> BANK
    }

    private val EVIDENCE = listOf(
        UPI to Regex("""UPI Ref|UPI|VPA|@[a-z]{2,}""", RegexOption.IGNORE_CASE),
        CARD to Regex("""Card\s*(?:no\.?\s*)?[Xx*]+\d{3,4}|credit card|debit card|POS|spent on""", RegexOption.IGNORE_CASE),
        BANK to Regex("""NEFT|IMPS|RTGS|NetBanking""", RegexOption.IGNORE_CASE),
        AUTO_DEBIT to Regex("""NACH|ECS|e-?mandate|mandate|standing instruction|auto-?debit""", RegexOption.IGNORE_CASE),
        WALLET to Regex("""Paytm Wallet|Amazon Pay balance|MobiKwik|wallet""", RegexOption.IGNORE_CASE),
    )

    /** The words in the SMS that gave the mode away, as a range in [body], or null. */
    fun evidence(modeKey: String, body: String): IntRange? =
        EVIDENCE.firstOrNull { it.first == modeKey }?.second?.find(body)?.range
}
