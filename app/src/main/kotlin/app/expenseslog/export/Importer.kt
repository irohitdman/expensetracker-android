package app.expenseslog.export

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import app.expenseslog.categorizer.CategorizationInput
import app.expenseslog.categorizer.Categorizer
import app.expenseslog.categorizer.CategoryRule
import app.expenseslog.categorizer.RuleMatch
import app.expenseslog.categorizer.RuleSource
import app.expenseslog.data.AppDatabase
import app.expenseslog.data.BudgetEntity
import app.expenseslog.data.CategoryEntity
import app.expenseslog.data.CategoryRuleEntity
import app.expenseslog.data.LedgerRepository
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnSource
import app.expenseslog.data.TxnStatus
import app.expenseslog.data.TxnType
import app.expenseslog.sms.Channel
import app.expenseslog.sms.Direction
import app.expenseslog.ui.Catalog
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Import (row 13): a Kharcha Excel file comes back by Kharcha ID; any other spreadsheet or CSV
 * goes through smart import (13.9): find the table, name each column, read amounts and dates,
 * match categories, skip what's already here. Nothing is saved until [apply], and the last
 * import can be undone (rows are tagged categorySource = IMPORT).
 */
object Importer {
    const val IMPORT_SOURCE = "IMPORT"

    class FileData(val name: String, val sheets: Map<String, List<List<String>>>)

    fun read(context: Context, uri: Uri): FileData {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: "file"
        val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        val zip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val sheets = if (zip) Xlsx.read(bytes.inputStream()) else mapOf("CSV" to csv(String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")))
        return FileData(name, sheets)
    }

    fun isKharcha(f: FileData) = f.sheets["About"]?.firstOrNull()?.firstOrNull() == "kharcha-export"

    private fun csv(text: String): List<List<String>> {
        val sep = listOf(',', ';', '\t').maxBy { c -> text.lineSequence().take(5).sumOf { l -> l.count { it == c } } }
        val rows = ArrayList<List<String>>(); var row = ArrayList<String>(); val cell = StringBuilder(); var q = false; var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                q && ch == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                ch == '"' -> q = !q
                !q && ch == sep -> { row.add(cell.toString()); cell.setLength(0) }
                !q && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.setLength(0); rows.add(row); row = ArrayList()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    // ---- Smart import -------------------------------------------------------------------

    enum class Col { DATE, AMOUNT, DEBIT, CREDIT, TYPE, PAYEE, CATEGORY, SUBCATEGORY, NOTE, ACCOUNT, TIME }

    private val headerWords: Map<Col, List<String>> = mapOf(
        Col.DATE to listOf("date", "txn date", "transaction date", "value date", "posted", "तारीख", "दिनांक"),
        Col.TIME to listOf("time"),
        Col.DEBIT to listOf("withdrawal", "debit", "dr amount", "paid out", "money out", "spent", "expense amount"),
        Col.CREDIT to listOf("deposit", "credit", "cr amount", "paid in", "money in", "received", "income amount"),
        Col.AMOUNT to listOf("amount", "amt", "value", "राशि", "inr", "rs"),
        Col.TYPE to listOf("type", "dr/cr", "cr/dr", "transaction type", "income/expense"),
        Col.PAYEE to listOf("payee", "merchant", "narration", "description", "details", "particulars", "remarks", "name", "title", "to/from", "विवरण"),
        Col.SUBCATEGORY to listOf("subcategory", "sub category", "sub-category"),
        Col.CATEGORY to listOf("category", "tag", "label", "श्रेणी"),
        Col.NOTE to listOf("note", "memo", "comment"),
        Col.ACCOUNT to listOf("account", "paid with", "payment mode", "mode", "wallet", "card"),
    )

    class Table(val sheet: String, val headerRow: Int, val cols: Map<Col, Int>, val rows: List<List<String>>)

    /** The sheet and header row with the most recognised column names (looks at the first 30 rows). */
    fun findTable(f: FileData): Table? {
        var best: Table? = null; var bestScore = 0
        for ((name, rows) in f.sheets) {
            if (name == "About") continue
            for (r in 0 until minOf(30, rows.size)) {
                val cols = mapColumns(rows[r])
                val score = cols.size + (if (Col.DATE in cols) 2 else 0) + (if (Col.AMOUNT in cols || Col.DEBIT in cols) 2 else 0)
                if (Col.DATE in cols && (Col.AMOUNT in cols || Col.DEBIT in cols || Col.CREDIT in cols) && score > bestScore) {
                    bestScore = score; best = Table(name, r, cols, rows.drop(r + 1))
                }
            }
        }
        return best
    }

    private fun mapColumns(header: List<String>): Map<Col, Int> {
        val m = LinkedHashMap<Col, Int>()
        val norm = header.map { it.trim().lowercase(Locale.ENGLISH) }
        // Specific names first so "Debit Amount" isn't taken as Amount.
        for (col in listOf(Col.SUBCATEGORY, Col.DEBIT, Col.CREDIT, Col.DATE, Col.TIME, Col.TYPE, Col.CATEGORY, Col.PAYEE, Col.NOTE, Col.ACCOUNT, Col.AMOUNT)) {
            val i = norm.indices.firstOrNull { idx -> idx !in m.values && headerWords[col]!!.any { w -> norm[idx] == w || norm[idx].startsWith("$w ") || norm[idx].endsWith(" $w") || norm[idx].contains(w) && w.length > 4 } }
            if (i != null) m[col] = i
        }
        if (Col.DATE in m && Col.TIME in m && m[Col.DATE] == m[Col.TIME]) m.remove(Col.TIME)
        return m
    }

    /** "(1,940.00)" → -1940, "Dr 212" → -212, "₹1,00,000" → 100000. Null when not a number. */
    fun parseAmount(raw: String): Long? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        var neg = false
        if (s.startsWith("(") && s.endsWith(")")) { neg = true; s = s.removeSurrounding("(", ")") }
        val lower = s.lowercase(Locale.ENGLISH)
        if (lower.endsWith("dr") || lower.startsWith("dr")) neg = true
        s = s.replace(Regex("(?i)\\b(dr|cr|inr|rs\\.?)\\b"), "").replace("₹", "").replace(",", "").replace(" ", "").trim()
        if (s.startsWith("-")) { neg = !neg; s = s.drop(1) }
        if (s.startsWith("+")) s = s.drop(1)
        val v = s.toBigDecimalOrNull() ?: return null
        val paise = v.movePointRight(2).toLong()
        return if (neg) -paise else paise
    }

    private val datePatterns = listOf("dd-MM-yyyy", "dd/MM/yyyy", "yyyy-MM-dd", "MM/dd/yyyy", "dd.MM.yyyy", "d MMM yyyy", "dd MMM yyyy", "dd-MMM-yyyy", "dd-MMM-yy", "d/M/yy", "d/M/yyyy", "dd/MM/yy", "MMM d, yyyy", "yyyy/MM/dd")
        .map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    /** Tries each pattern and keeps the one where every sampled value is a real date (Excel serials too). */
    fun dateReader(values: List<String>): (String) -> LocalDate? {
        val sample = values.filter { it.isNotBlank() }.take(200)
        if (sample.isNotEmpty() && sample.all { v -> v.trim().toDoubleOrNull()?.let { it in 20000.0..80000.0 } == true }) {
            return { v -> v.trim().toDoubleOrNull()?.let { Xlsx.fromSerial(it) } }
        }
        val fmt = datePatterns.maxByOrNull { f -> sample.count { v -> runCatching { LocalDate.parse(v.trim().take(v.trim().indexOf(' ').takeIf { it >= 8 } ?: v.trim().length), f) }.isSuccess || runCatching { LocalDate.parse(v.trim(), f) }.isSuccess } }
            ?: return { null }
        return { v ->
            val t = v.trim()
            runCatching { LocalDate.parse(t, fmt) }.getOrNull()
                ?: runCatching { LocalDate.parse(t.substringBefore(' ').substringBefore('T'), fmt) }.getOrNull()
        }
    }

    enum class MoneyIn { SIGNED, COLUMNS, TYPE, INCOME_CATEGORY, ALL_SPENDS }

    class Row(val date: LocalDate, val time: LocalTime?, val payee: String, val paise: Long, val credit: Boolean, val theirCategory: String?, val theirSub: String?, val note: String?, val account: String?)

    class Reading(val table: Table, val rows: List<Row>, val skipped: Int, val moneyIn: MoneyIn, val askMoneyIn: Boolean)

    fun readRows(t: Table, moneyInOverride: MoneyIn? = null): Reading {
        val c = t.cols
        fun cell(r: List<String>, col: Col) = c[col]?.let { r.getOrNull(it) }?.trim().orEmpty()
        val dateOf = dateReader(t.rows.map { cell(it, Col.DATE) })
        val anyNegative = t.rows.any { (parseAmount(cell(it, Col.AMOUNT)) ?: 0) < 0 }
        val detected = when {
            Col.DEBIT in c || Col.CREDIT in c -> MoneyIn.COLUMNS
            Col.TYPE in c -> MoneyIn.TYPE
            anyNegative -> MoneyIn.SIGNED
            else -> MoneyIn.INCOME_CATEGORY
        }
        val mode = moneyInOverride ?: detected
        val out = ArrayList<Row>(); var skipped = 0
        for (r in t.rows) {
            val d = dateOf(cell(r, Col.DATE))
            val payee = cell(r, Col.PAYEE)
            val (paise, credit) = when (mode) {
                MoneyIn.COLUMNS -> {
                    val dr = parseAmount(cell(r, Col.DEBIT))?.let { kotlin.math.abs(it) } ?: 0
                    val cr = parseAmount(cell(r, Col.CREDIT))?.let { kotlin.math.abs(it) } ?: 0
                    val a = parseAmount(cell(r, Col.AMOUNT))
                    when { dr > 0 -> dr to false; cr > 0 -> cr to true; a != null -> kotlin.math.abs(a) to (a > 0 && Col.DEBIT !in c); else -> 0L to false }
                }
                MoneyIn.TYPE -> {
                    val a = parseAmount(cell(r, Col.AMOUNT)) ?: 0
                    val ty = cell(r, Col.TYPE).lowercase(Locale.ENGLISH)
                    kotlin.math.abs(a) to (ty.contains("income") || ty.contains("credit") || ty == "cr" || ty.contains("money in") || ty.contains("deposit"))
                }
                MoneyIn.SIGNED -> (parseAmount(cell(r, Col.AMOUNT)) ?: 0).let { kotlin.math.abs(it) to (it > 0) }
                MoneyIn.INCOME_CATEGORY -> {
                    val cat = cell(r, Col.CATEGORY).lowercase(Locale.ENGLISH)
                    kotlin.math.abs(parseAmount(cell(r, Col.AMOUNT)) ?: 0) to (cat.contains("salary") || cat.contains("income"))
                }
                MoneyIn.ALL_SPENDS -> kotlin.math.abs(parseAmount(cell(r, Col.AMOUNT)) ?: 0) to false
            }
            // Totals, balances and blank lines are left out.
            val lp = payee.lowercase(Locale.ENGLISH)
            if (d == null || paise <= 0 || lp.contains("opening balance") || lp.contains("closing balance") || lp == "total") { skipped++; continue }
            // Time: a Time column, or the fraction of an Excel date-time serial (46325.75 = 6 PM).
            val time = runCatching { LocalTime.parse(cell(r, Col.TIME).take(5)) }.getOrNull()
                ?: cell(r, Col.DATE).toDoubleOrNull()?.let { v -> (v - Math.floor(v)).takeIf { it > 0.0001 }?.let { LocalTime.ofSecondOfDay(((it * 86400).toLong()).coerceIn(0, 86399)) } }
            // Apps like Money Manager keep the payee in Note and leave Description empty.
            val note = cell(r, Col.NOTE)
            val who = payee.ifBlank { note }
            out += Row(d, time, who.ifBlank { cleanName(cell(r, Col.CATEGORY)).ifBlank { "Imported" } }, paise, credit,
                cell(r, Col.CATEGORY).ifBlank { null }, cell(r, Col.SUBCATEGORY).ifBlank { null }, note.takeIf { it.isNotBlank() && payee.isNotBlank() }, cell(r, Col.ACCOUNT).ifBlank { null })
        }
        return Reading(t, out, skipped, mode, askMoneyIn = detected == MoneyIn.INCOME_CATEGORY)
    }

    /** How sure Kharcha is about one of their category names. */
    enum class Sure { NEEDS_YOU, CHECK, SURE }
    class CatMatch(val theirs: String, val rows: Int, var categoryKey: String?, var subKey: String?, val sure: Sure, val topPayees: List<Pair<String, Int>>, var newSub: String? = null)

    fun matchCategories(rows: List<Row>, categories: List<CategoryEntity>, rules: List<CategoryRuleEntity>): List<CatMatch> {
        val cz = categorizer(rules)
        val parents = categories.filter { it.parentKey == null && it.kind != "SYSTEM" }
        val subs = categories.filter { it.parentKey != null }
        return rows.filter { it.theirCategory != null }.groupBy { it.theirCategory!! }.map { (theirs, list) ->
            val t = cleanName(theirs).lowercase(Locale.ENGLISH)
            val parts = t.split(Regex("\\s*[-›>/:]\\s*")).filter { it.isNotBlank() }
            val sub = subs.firstOrNull { it.name.equals(theirs.trim(), true) || (parts.size > 1 && it.name.equals(parts.last(), true)) }
            val parent = parents.firstOrNull { it.name.equals(parts.firstOrNull() ?: t, true) }
                ?: synonym(t)?.let { k -> parents.firstOrNull { it.key == k } }
            val top = list.groupBy { it.payee }.map { it.key to it.value.size }.sortedByDescending { it.second }.take(3)
            when {
                sub != null -> CatMatch(theirs, list.size, sub.parentKey, sub.key, Sure.SURE, top)
                parent != null && parts.size > 1 -> CatMatch(theirs, list.size, parent.key, null, Sure.CHECK, top, newSub = parts.drop(1).joinToString(" ").replaceFirstChar { it.uppercase() })
                parent != null -> CatMatch(theirs, list.size, parent.key, null, Sure.SURE, top)
                t.contains("salary") || t.contains("income") -> CatMatch(theirs, list.size, "income", null, Sure.SURE, top)
                t.contains("transfer") || t.contains("card bill") || t.contains("self") -> CatMatch(theirs, list.size, "transfers", null, Sure.SURE, top)
                else -> {
                    // Guess from the payees, like an SMS spend.
                    val votes = list.map { r -> cz.categorize(CategorizationInput(if (r.credit) Direction.CREDIT else Direction.DEBIT, r.paise, r.payee, null, Channel.OTHER)) }
                        .filter { it.categoryKey != "uncategorized" }.groupBy { it.categoryKey to it.subcategoryKey }.maxByOrNull { it.value.size }
                    if (votes != null && votes.value.size * 2 >= list.size) CatMatch(theirs, list.size, votes.key.first, votes.key.second, Sure.CHECK, top)
                    else CatMatch(theirs, list.size, null, null, Sure.NEEDS_YOU, top)
                }
            }
        }.sortedWith(compareBy<CatMatch> { it.sure.ordinal }.thenByDescending { it.rows })
    }

    private fun categorizer(rules: List<CategoryRuleEntity>) = Categorizer(rules.map { CategoryRule(RuleMatch.valueOf(it.match), it.pattern, it.categoryKey, it.subcategoryKey, RuleSource.USER) })

    class Plan(val toAdd: List<TransactionEntity>, val duplicates: Int, val transfers: Int, val leftOut: Int, val newSubs: List<Pair<String, String>>, val newCategories: List<String>, val rulesLearned: List<CategoryRuleEntity>)

    /** Turns rows into transactions, skipping ones already in Kharcha (same amount, same day, similar payee). */
    fun plan(reading: Reading, matches: List<CatMatch>, existing: List<TransactionEntity>, rules: List<CategoryRuleEntity>, zone: ZoneId = ZoneId.systemDefault()): Plan {
        val cz = categorizer(rules)
        val byKey = matches.associateBy { it.theirs }
        val seen = existing.filter { it.status != TxnStatus.REJECTED }.groupBy { LocalDate.ofInstant(java.time.Instant.ofEpochMilli(it.occurredAt), zone) to it.amountPaise }
        var dups = 0; var transfers = 0
        val now = System.currentTimeMillis()
        val add = ArrayList<TransactionEntity>()
        for (r in reading.rows) {
            val near = seen[r.date to r.paise].orEmpty()
            val np = Categorizer.normalise(r.payee)
            if (near.any { e -> e.isCredit == r.credit && (np.isEmpty() || Categorizer.normalise(e.counterparty).let { it.isEmpty() || it.contains(np.take(5)) || np.contains(it.take(5)) }) }) { dups++; continue }
            val m = r.theirCategory?.let { byKey[it] }
            var cat = m?.categoryKey
            var sub = m?.subKey ?: r.theirSub?.let { ts -> Catalog.subs(cat ?: "").firstOrNull { it.name.equals(cleanName(ts), true) }?.key }
                ?: m?.newSub?.let { "sub_" + it.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]+"), "_") + "_" + (m.categoryKey ?: "") }
            if (cat == null) {
                val c = cz.categorize(CategorizationInput(if (r.credit) Direction.CREDIT else Direction.DEBIT, r.paise, r.payee, null, Channel.OTHER))
                cat = c.categoryKey; sub = c.subcategoryKey
            }
            if (r.credit && cat != "transfers" && Catalog.income().none { it.key == cat }) { cat = "income"; sub = null }
            val type = LedgerRepository.typeFor(r.credit, cat)
            if (type == TxnType.TRANSFER) transfers++
            val at = LocalDateTime.of(r.date, r.time ?: LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
            add += TransactionEntity(
                amountPaise = r.paise, isCredit = r.credit, type = type, occurredAt = at, instrumentId = null,
                counterparty = r.payee, vpa = null, payeeKey = LedgerRepository.payeeKey(null, r.payee),
                categoryKey = cat, subcategoryKey = sub, categorySource = IMPORT_SOURCE, source = TxnSource.MANUAL,
                rawSmsId = null, reference = null, channel = "IMPORT", note = r.note, status = TxnStatus.CONFIRMED,
                createdAt = now, paymentMode = guessMode(r.account),
            )
        }
        // Rules: payees that show up 3+ times with one category sort future SMS spends too.
        val learned = add.filter { it.payeeKey != null && it.categoryKey != "uncategorized" && !it.isCredit }.groupBy { it.payeeKey!! }
            .filter { (k, v) -> v.size >= 3 && v.map { it.categoryKey to it.subcategoryKey }.distinct().size == 1 && rules.none { it.pattern == k } }
            .map { (k, v) -> CategoryRuleEntity(match = "NAME", pattern = k, categoryKey = v[0].categoryKey, subcategoryKey = v[0].subcategoryKey) }.take(20)
        val newSubs = matches.filter { it.newSub != null && it.categoryKey != null && it.subKey == null }.map { it.categoryKey!! to it.newSub!! }
        return Plan(add, dups, transfers, reading.skipped, newSubs, emptyList(), learned)
    }

    private fun guessMode(account: String?): String? {
        val a = account?.lowercase(Locale.ENGLISH) ?: return null
        return when {
            a.contains("cash") -> PaymentModes.CASH
            a.contains("upi") || a.contains("gpay") || a.contains("phonepe") -> PaymentModes.UPI
            a.contains("card") -> PaymentModes.CARD
            a.contains("wallet") || a.contains("paytm") -> PaymentModes.WALLET
            a.contains("bank") || a.contains("neft") || a.contains("imps") -> PaymentModes.BANK
            else -> null
        }
    }

    /** Saves a plan in one transaction, so nothing is half-saved. Reports progress as rows are added. */
    suspend fun apply(db: AppDatabase, plan: Plan, onProgress: (Int) -> Unit) {
        db.withTransaction {
            val cats = db.categories().all()
            plan.newSubs.forEach { (parent, name) ->
                val key = "sub_" + name.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]+"), "_") + "_" + parent
                if (cats.none { it.key == key }) {
                    val p = cats.firstOrNull { it.key == parent }
                    db.categories().upsert(CategoryEntity(key, parent, name, p?.kind ?: "EXPENSE", p?.icon ?: "tag", p?.color ?: 0xFF5A544E, cats.count { it.parentKey == parent }))
                }
            }
            plan.toAdd.forEachIndexed { i, t -> db.transactions().insert(t); if (i % 25 == 0) onProgress(i) }
            plan.rulesLearned.forEach { db.rules().upsert(it) }
        }
        onProgress(plan.toAdd.size)
    }

    // ---- Kharcha's own file ----------------------------------------------------------------

    class KharchaFile(val rows: List<List<String>>, val header: List<String>, val categories: List<List<String>>, val rules: List<List<String>>, val budgets: List<List<String>>,
                      val newRows: List<List<String>>, val edited: List<Pair<TransactionEntity, List<String>>>, val already: Int)

    fun kharchaFile(f: FileData, existing: List<TransactionEntity>): KharchaFile {
        val tx = f.sheets["Transactions"].orEmpty()
        val header = tx.firstOrNull().orEmpty()
        val rows = tx.drop(1).filter { r -> r.any { it.isNotBlank() } }
        val idCol = header.indexOf("Beans ID").takeIf { it >= 0 } ?: header.indexOf("Kharcha ID") // files exported before the rename use the old header
        val byId = existing.associateBy { Exporter.kharchaId(it) }
        val catCol = header.indexOf("Category"); val subCol = header.indexOf("Subcategory"); val noteCol = header.indexOf("Note")
        val newRows = ArrayList<List<String>>(); val edited = ArrayList<Pair<TransactionEntity, List<String>>>(); var already = 0
        for (r in rows) {
            val e = byId[r.getOrNull(idCol)]
            if (e == null) { newRows += r; continue }
            val changed = (r.getOrNull(catCol) ?: "") != Catalog.categoryName(e.categoryKey) || (r.getOrNull(subCol) ?: "") != (Catalog.subName(e.subcategoryKey) ?: "") || (r.getOrNull(noteCol) ?: "") != (e.note ?: "")
            if (changed) edited += e to r else already++
        }
        return KharchaFile(rows, header, f.sheets["Categories"].orEmpty().drop(1), f.sheets["Rules"].orEmpty().drop(1), f.sheets["Budgets"].orEmpty().drop(1), newRows, edited, already)
    }

    /** "Add what's missing" adds new rows and the edits; [replace] clears this phone's spends first (for a new phone). */
    suspend fun applyKharcha(db: AppDatabase, k: KharchaFile, replace: Boolean, onProgress: (Int) -> Unit): Int {
        val h = k.header
        fun col(r: List<String>, name: String) = h.indexOf(name).let { if (it < 0) "" else r.getOrNull(it).orEmpty() }
        val cats = (db.categories().all())
        fun catKey(name: String) = cats.firstOrNull { it.parentKey == null && it.name.equals(name, true) }?.key
        fun subKey(parent: String?, name: String) = cats.firstOrNull { it.parentKey == parent && it.name.equals(name, true) }?.key
        var n = 0
        db.withTransaction {
            if (replace) db.openHelper.writableDatabase.execSQL("DELETE FROM transactions")
            // Categories, rules and budgets from a restorable file; existing ones are kept.
            k.categories.forEach { r -> if (r.size >= 6 && r[0].isNotBlank() && cats.none { it.key == r[0] }) runCatching {
                db.categories().upsert(CategoryEntity(r[0], r[2].ifBlank { null }, r[1], r[3], r[4], r[5].toLong(16), cats.size, r.getOrNull(6) == "yes"))
            } }
            k.rules.forEach { r -> if (r.size >= 3) runCatching { db.rules().upsert(CategoryRuleEntity(match = r[0], pattern = r[1], categoryKey = r[2], subcategoryKey = r.getOrNull(3)?.ifBlank { null })) } }
            k.budgets.forEach { r -> if (r.size >= 2) r[1].toDoubleOrNull()?.let { amt -> runCatching { db.budgets().upsert(BudgetEntity(r[0], (amt * 100).toLong(), r.getOrNull(2) != "no", true, r.getOrNull(3)?.ifBlank { null })) } } }
            val toAdd = if (replace) k.rows else k.newRows
            val all = db.categories().all()
            toAdd.forEachIndexed { i, r ->
                val date = col(r, "Date").toDoubleOrNull()?.let { Xlsx.fromSerial(it) } ?: runCatching { LocalDate.parse(col(r, "Date"), DateTimeFormatter.ofPattern("dd-MM-yyyy")) }.getOrNull() ?: return@forEachIndexed
                val time = runCatching { LocalTime.parse(col(r, "Time")) }.getOrNull() ?: LocalTime.NOON
                val amount = col(r, "Amount").toDoubleOrNull() ?: return@forEachIndexed
                val type = col(r, "Type")
                val credit = amount > 0
                val cat = all.firstOrNull { it.parentKey == null && it.name.equals(col(r, "Category"), true) }?.key ?: if (credit) "income" else "uncategorized"
                val sub = all.firstOrNull { it.parentKey == cat && it.name.equals(col(r, "Subcategory"), true) }?.key
                val mode = PaymentModes.all().firstOrNull { it.name.equals(col(r, "Paid with"), true) }?.key
                db.transactions().insert(TransactionEntity(
                    amountPaise = kotlin.math.abs(Math.round(amount * 100)), isCredit = credit,
                    type = if (type == "Transfer") TxnType.TRANSFER else LedgerRepository.typeFor(credit, cat),
                    occurredAt = LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), instrumentId = null,
                    counterparty = col(r, "Payee"), vpa = null, payeeKey = LedgerRepository.payeeKey(null, col(r, "Payee")),
                    categoryKey = cat, subcategoryKey = sub, categorySource = IMPORT_SOURCE, source = TxnSource.MANUAL, rawSmsId = null,
                    reference = null, channel = "IMPORT", note = col(r, "Note").ifBlank { null },
                    status = if (type == "Not spending") TxnStatus.IGNORED else TxnStatus.CONFIRMED, paymentMode = mode,
                ))
                n++; if (i % 25 == 0) onProgress(i)
            }
            if (!replace) k.edited.forEach { (e, r) ->
                val cat = catKey(col(r, "Category")) ?: e.categoryKey
                db.transactions().update(e.copy(categoryKey = cat, subcategoryKey = subKey(cat, col(r, "Subcategory")) ?: if (cat == e.categoryKey) e.subcategoryKey else null,
                    note = col(r, "Note").ifBlank { null }, categorySource = "USER"))
            }
        }
        return n
    }

    /** Settings › Import › Undo: removes the rows the last import added (30 days). */
    /** How many spends [undo] would remove. */
    fun undoable(db: AppDatabase, since: Long, until: Long): Int =
        if (until <= 0) 0 else db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM transactions WHERE categorySource = '$IMPORT_SOURCE' AND createdAt BETWEEN $since AND $until").use { if (it.moveToFirst()) it.getInt(0) else 0 }

    suspend fun undo(db: AppDatabase, since: Long, until: Long) {
        db.openHelper.writableDatabase.execSQL("DELETE FROM transactions WHERE categorySource = '$IMPORT_SOURCE' AND createdAt BETWEEN $since AND $until")
    }
}

/** "🍜 Food", ",🛏️ Stay" → "Food", "Stay": drops emoji and stray punctuation other apps put in names. */
internal fun cleanName(s: String) = s.replace(Regex("[^\\p{L}\\p{N}&+/()' -]"), "").replace(Regex("\\s+"), " ").trim()

/** Common category names from other apps, mapped to Kharcha's. */
private fun synonym(t: String): String? = when {
    Regex("household|home|rent|stay|house").containsMatchIn(t) -> "home"
    Regex("apparel|fashion|cloth|shopping|grocer|gadget|electronic").containsMatchIn(t) -> "shopping"
    Regex("movie|entertain|fun|leisure|experience|hobby|social").containsMatchIn(t) -> "fun"
    Regex("transport|travel|commute|fuel|petrol|cab").containsMatchIn(t) -> "transport"
    Regex("food|eat|dining|restaurant|snack").containsMatchIn(t) -> "food"
    Regex("bill|utilit|recharge|internet|phone").containsMatchIn(t) -> "bills"
    Regex("health|medic|fitness|gym|doctor").containsMatchIn(t) -> "health"
    Regex("gift|personal|self care|beauty|education|learning|stationary|stationery|family").containsMatchIn(t) -> "personal"
    else -> null
}
