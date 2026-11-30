package app.expenseslog.sms

/**
 * Indian DLT sender headers look like `VM-HDFCBK`, `AD-SBIUPI-S` or `JD-ICICIT-T`.
 * The 2-letter prefix depends on the operator and circle, and newer headers carry a
 * `-S/-T/-P/-G` suffix, so we match on the 6-character id in the middle.
 */
object Senders {

    private val headerRegex = Regex("""^(?:[A-Z]{2}-)?([A-Z0-9]{6})(?:-[A-Z])?$""")

    /** Returns the 6-character header id, or null for phone numbers and odd senders. */
    fun headerId(sender: String): String? {
        val s = sender.trim().uppercase()
        val match = headerRegex.matchEntire(s) ?: return null
        val id = match.groupValues[1]
        // A run of digits is a phone number or a short code, not a DLT header.
        return if (id.all { it.isDigit() }) null else id
    }

    /** Header id -> bank or issuer name. Add new ids here when a sample shows one. */
    private val knownHeaders: Map<String, String> = buildMap {
        listOf("HDFCBK", "HDFCBN", "HDFCCC").forEach { put(it, "HDFC Bank") }
        listOf("SBIINB", "SBIUPI", "SBIPSG", "ATMSBI", "CBSSBI", "SBICRD", "SBIBNK", "SBMSMS").forEach { put(it, "SBI") }
        listOf("ICICIB", "ICICIT", "ICICIO").forEach { put(it, "ICICI Bank") }
        listOf("AXISBK", "AXISMR", "AXISCC").forEach { put(it, "Axis Bank") }
        listOf("KOTAKB", "KOTAKM", "KMBANK").forEach { put(it, "Kotak Bank") }
        listOf("YESBNK", "YESBKK").forEach { put(it, "Yes Bank") }
        listOf("IDFCFB", "IDFCBK").forEach { put(it, "IDFC First Bank") }
        listOf("INDUSB", "INDUSL").forEach { put(it, "IndusInd Bank") }
        listOf("PNBSMS", "PUNBNK").forEach { put(it, "PNB") }
        listOf("BOBTXN", "BOBSMS", "BOBCRD").forEach { put(it, "Bank of Baroda") }
        listOf("CANBNK", "CANBKS").forEach { put(it, "Canara Bank") }
        listOf("UNIONB", "UBISMS").forEach { put(it, "Union Bank") }
        put("PAYTMB", "Paytm Payments Bank")
        put("AIRBNK", "Airtel Payments Bank")
        put("SCBANK", "Standard Chartered")
        put("HSBCIN", "HSBC")
        put("AUBANK", "AU Small Finance Bank")
        put("FEDBNK", "Federal Bank")
        put("IDBIBK", "IDBI Bank")
        put("RBLBNK", "RBL Bank")
        put("CITIBK", "Citi")
        put("AMEXIN", "American Express")
        put("ONECRD", "OneCard")
        put("SLCEIT", "Slice")
        put("JUPITR", "Jupiter")
        put("FIMONY", "Fi")
        put("IOBCHN", "Indian Overseas Bank")
        put("BOIIND", "Bank of India")
        put("CENTBK", "Central Bank of India")
    }

    fun bankFor(headerId: String?): String? = headerId?.let { knownHeaders[it] }

    /**
     * Senders that are not banks but can still send real transaction alerts, such as
     * wallets. Anything else with an alphabetic header still gets parsed, but only when
     * the text strongly looks like a completed transaction.
     */
    private val walletHeaders = mapOf(
        "PAYTMW" to "Paytm Wallet",
        "AMZPAY" to "Amazon Pay",
        "MOBIKW" to "MobiKwik",
        "PHONPE" to "PhonePe",
    )

    fun walletFor(headerId: String?): String? = headerId?.let { walletHeaders[it] }
}
