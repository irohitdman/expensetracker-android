package app.expenseslog.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import app.expenseslog.R
import app.expenseslog.data.BudgetEntity
import app.expenseslog.data.Budgets
import app.expenseslog.data.InstrumentEntity
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnStatus
import app.expenseslog.data.TxnType
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What to export: a date range and three switches (Flow 5 Export screen). */
data class ExportOptions(
    val from: LocalDate,
    val to: LocalDate,
    val moneyIn: Boolean = true,
    val notSpending: Boolean = false,
    val smsText: Boolean = false,
)

/** Flow 5: spreadsheet (CSV) and PDF report. Both are written to a file the user picked. */
object Exporter {

    /** The rows an export covers, oldest first. */
    fun select(txns: List<TransactionEntity>, o: ExportOptions): List<TransactionEntity> = txns.filter { t ->
        val d = Ledger.day(t)
        if (d.isBefore(o.from) || d.isAfter(o.to)) return@filter false
        when {
            t.status == TxnStatus.IGNORED || t.type == TxnType.TRANSFER -> o.notSpending && t.status != TxnStatus.REJECTED && t.status != TxnStatus.SPLIT
            t.status != TxnStatus.CONFIRMED -> false
            t.type == TxnType.INCOME -> o.moneyIn
            else -> true
        }
    }.sortedBy { it.occurredAt }

    private val iso = DateTimeFormatter.ISO_LOCAL_DATE
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /**
     * One row per transaction. UTF-8 with a BOM so Excel opens it cleanly. Amounts are plain
     * numbers in rupees (negative for money out) so they add up in a spreadsheet.
     */
    fun writeCsv(
        rows: List<TransactionEntity>,
        instruments: List<InstrumentEntity>,
        smsText: (Long) -> String?,
        out: OutputStream,
    ) {
        val w = out.bufferedWriter(Charsets.UTF_8)
        w.write("﻿")
        val header = mutableListOf("Date", "Time", "Payee", "Amount (INR)", "Type", "Category", "Subcategory", "Account", "Note")
        val withSms = rows.any { smsText(it.id) != null }
        if (withSms) header += "SMS"
        w.write(header.joinToString(",") { csv(it) }); w.write("\r\n")
        for (t in rows) {
            val at = Dates.dateTime(t.occurredAt)
            val amount = (if (t.isCredit) "" else "-") + "%d.%02d".format(t.amountPaise / 100, t.amountPaise % 100)
            val type = when {
                t.status == TxnStatus.IGNORED -> "Not spending"
                t.type == TxnType.TRANSFER -> "Transfer"
                t.type == TxnType.INCOME -> "Money in"
                else -> "Spend"
            }
            val account = instruments.firstOrNull { it.id == t.instrumentId }?.let { KharchaViewModel.shortBank(it.bank) + " " + it.last4 }
                ?: if (t.channel == "CASH") "Cash" else ""
            val cells = mutableListOf(
                at.format(iso), at.format(hm), Ledger.title(t), amount, type,
                Catalog.categoryName(t.categoryKey), Catalog.subName(t.subcategoryKey) ?: "", account, t.note ?: "",
            )
            if (withSms) cells += t.rawSmsId?.let { smsText(it) } ?: ""
            w.write(cells.joinToString(",") { csv(it) }); w.write("\r\n")
        }
        w.flush()
    }

    /** Stable id written into exports so an import can tell a row is already here. */
    fun kharchaId(t: TransactionEntity) = "k_" + t.id.toString(36) + "_" + t.createdAt.toString(36)

    private fun typeOf(t: TransactionEntity) = when {
        t.status == TxnStatus.IGNORED -> "Not spending"
        t.type == TxnType.TRANSFER -> "Transfer"
        t.type == TxnType.INCOME -> "Money in"
        else -> "Spend"
    }

    /**
     * 12.6 The Kharcha Excel file: Transactions, Summary (spent per category per month), and when
     * [restorable], Categories, Rules, Budgets and a hidden About sheet so Kharcha can read it back.
     */
    fun writeXlsx(
        rows: List<TransactionEntity>,
        instruments: List<InstrumentEntity>,
        smsText: (Long) -> String?,
        restorable: Boolean,
        categories: List<app.expenseslog.data.CategoryEntity>,
        rules: List<app.expenseslog.data.CategoryRuleEntity>,
        budgets: List<BudgetEntity>,
        out: OutputStream,
    ): Int {
        val T = { v: String -> Xlsx.Cell.Text(v) }
        val withSms = rows.any { t -> t.rawSmsId?.let { smsText(it) } != null }
        val header = mutableListOf("Date", "Time", "Payee", "Amount", "Type", "Category", "Subcategory", "Paid with", "Account", "Note", "Source", "Kharcha ID")
        if (withSms) header += "SMS"
        val tx = mutableListOf<List<Xlsx.Cell?>>(header.map(T))
        rows.sortedByDescending { it.occurredAt }.forEach { t ->
            val at = Dates.dateTime(t.occurredAt)
            val acct = instruments.firstOrNull { it.id == t.instrumentId }?.let { it.nickname ?: (KharchaViewModel.shortBank(it.bank) + " ••" + it.last4) } ?: ""
            val cells = mutableListOf<Xlsx.Cell?>(
                Xlsx.Cell.Date(Xlsx.serial(at.toLocalDate())), T(at.format(hm)), T(Ledger.title(t)),
                Xlsx.Cell.Num((if (t.isCredit) 1 else -1) * t.amountPaise / 100.0, money = true), T(typeOf(t)),
                T(Catalog.categoryName(t.categoryKey)), T(Catalog.subName(t.subcategoryKey) ?: ""), T(app.expenseslog.data.PaymentModes.of(t).name),
                T(acct), T(t.note ?: ""), T(if (t.rawSmsId != null) "SMS" else "Added"), T(kharchaId(t)),
            )
            if (withSms) cells += T(t.rawSmsId?.let { smsText(it) } ?: "")
            tx += cells
        }
        val sheets = mutableListOf(Xlsx.Sheet("Transactions", tx, widths = listOf(12, 7, 26, 13, 12, 14, 18, 14, 16, 20, 8, 18)))
        // Summary: categories down, months across, totals.
        val spends = rows.filter { it.status == TxnStatus.CONFIRMED && it.type == TxnType.EXPENSE }
        val months = spends.map { YearMonth.from(Ledger.day(it)) }.distinct().sorted()
        val cats = spends.map { it.categoryKey }.distinct().sortedBy { k -> categories.indexOfFirst { it.key == k }.let { if (it < 0) 999 else it } }
        val sum = mutableListOf<List<Xlsx.Cell?>>((listOf("Category") + months.map { it.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH) + " " + it.year } + "Total").map(T))
        cats.forEach { k ->
            val per = months.map { m -> spends.filter { it.categoryKey == k && YearMonth.from(Ledger.day(it)) == m }.sumOf { it.amountPaise } / 100.0 }
            sum += listOf<Xlsx.Cell?>(T(Catalog.categoryName(k))) + per.map { Xlsx.Cell.Num(it, true) } + Xlsx.Cell.Num(per.sum(), true)
        }
        val totals = months.map { m -> spends.filter { YearMonth.from(Ledger.day(it)) == m }.sumOf { it.amountPaise } / 100.0 }
        sum += listOf<Xlsx.Cell?>(T("Total")) + totals.map { Xlsx.Cell.Num(it, true) } + Xlsx.Cell.Num(totals.sum(), true)
        sheets += Xlsx.Sheet("Summary", sum, widths = listOf(18) + months.map { 12 } + 12)
        if (restorable) {
            sheets += Xlsx.Sheet("Categories", listOf(listOf("Key", "Category", "Subcategory of", "Kind", "Icon", "Colour", "Hidden").map(T)) +
                categories.map { c -> listOf(T(c.key), T(c.name), T(c.parentKey ?: ""), T(c.kind), T(c.icon), T(java.lang.Long.toHexString(c.color)), T(if (c.hidden) "yes" else "")) })
            sheets += Xlsx.Sheet("Rules", listOf(listOf("Match", "Pattern", "Category", "Subcategory").map(T)) +
                rules.map { r -> listOf(T(r.match), T(r.pattern), T(r.categoryKey), T(r.subcategoryKey ?: "")) })
            sheets += Xlsx.Sheet("Budgets", listOf(listOf("For", "Monthly amount", "Warn at 80%", "Only for month").map(T)) +
                budgets.map { b -> listOf(T(b.key), Xlsx.Cell.Num(b.amountPaise / 100.0, true), T(if (b.warnAt80) "yes" else "no"), T(b.onlyMonth ?: "")) })
            sheets += Xlsx.Sheet("About", listOf(listOf(T("kharcha-export"), T("1")), listOf(T("exported"), T(java.time.LocalDateTime.now().toString()))), hidden = true)
        }
        Xlsx.write(sheets, out)
        return sheets.size - if (restorable) 1 else 0
    }

    private fun csv(s: String): String {
        // A leading = + - @ would run as a formula in Excel; prefix it so it stays text.
        val safe = if (s.isNotEmpty() && s[0] in "=+@" ) "'$s" else s
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    // PDF report ---------------------------------------------------------------------------

    private const val W = 595f   // A4 in points
    private const val H = 842f
    private const val M = 44f

    private const val INK = 0xFF161412.toInt()
    private const val TEXT2 = 0xFF635D57.toInt()
    private const val TEXT3 = 0xFF78716A.toInt()
    private const val GROUND = 0xFFF1EFEC.toInt()
    private const val LINE = 0xFFE7E3DE.toInt()
    private const val ACCENT = 0xFFF26419.toInt()
    private const val ACCENT_TEXT = 0xFFB7410E.toInt()
    private const val CREDIT = 0xFF11733A.toInt()
    private const val DANGER = 0xFFC0362C.toInt()

    /**
     * A short report: totals, where it went, budgets (for a single month), how the period
     * compares with the 3 months before, then every transaction.
     */
    fun writePdf(
        context: Context,
        all: List<TransactionEntity>,
        o: ExportOptions,
        budgets: List<BudgetEntity>,
        out: OutputStream,
    ) {
        val font = runCatching { ResourcesCompat.getFont(context, R.font.geist_variable) }.getOrNull() ?: Typeface.SANS_SERIF
        fun paint(size: Float, color: Int = INK, bold: Boolean = false, right: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(font, if (bold) Typeface.BOLD else Typeface.NORMAL)
            textSize = size; this.color = color
            if (right) textAlign = Paint.Align.RIGHT
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        val rows = select(all, o)
        val spends = rows.filter { Ledger.isSpend(it) }
        val spent = spends.sumOf { it.amountPaise }
        val earned = rows.filter { Ledger.isEarn(it) }.sumOf { it.amountPaise }
        val singleMonth = YearMonth.from(o.from) == YearMonth.from(o.to) && o.from.dayOfMonth == 1
        val ym = YearMonth.from(o.from)
        val title = if (singleMonth) Dates.monthYear(o.from) else Dates.dayMonth(o.from) + " " + o.from.year + " – " + Dates.dayMonth(o.to) + " " + o.to.year

        val doc = PdfDocument()
        var pageNo = 0
        lateinit var page: PdfDocument.Page
        lateinit var c: Canvas
        var y = 0f
        fun newPage() {
            if (pageNo > 0) doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), pageNo).create())
            c = page.canvas
            c.drawText("kharcha", M, 50f, paint(15f, ACCENT, bold = true))
            c.drawText(title + "  ·  page $pageNo", W - M, 50f, paint(9f, TEXT3, right = true))
            y = 82f
        }
        fun need(h: Float) { if (y + h > H - 50f) newPage() }

        newPage()
        c.drawText(title, M, y + 22f, paint(26f, bold = true)); y += 32f
        c.drawText((if (singleMonth) "Monthly report" else "Report") + " · made " + Dates.dayMonth(LocalDate.now()) + " " + LocalDate.now().year, M, y + 10f, paint(10f, TEXT3)); y += 28f

        // Totals
        val budgetLine = if (singleMonth) Budgets.statuses(budgets, all, ym).firstOrNull { it.isOverall } else null
        val tiles = listOfNotNull(
            Triple("Spent", Money.whole(spent), INK),
            Triple("Money in", Money.whole(earned), CREDIT),
            budgetLine?.let { Triple("Budget", "${it.percent}% used", if (it.over) DANGER else if (it.percent >= 80) ACCENT_TEXT else INK) },
        )
        val tw = (W - 2 * M - 10f * (tiles.size - 1)) / tiles.size
        tiles.forEachIndexed { i, (label, value, color) ->
            val x = M + i * (tw + 10f)
            fill.color = GROUND; c.drawRoundRect(RectF(x, y, x + tw, y + 52f), 10f, 10f, fill)
            c.drawText(label, x + 12f, y + 18f, paint(9f, TEXT3))
            c.drawText(value, x + 12f, y + 40f, paint(16f, color, bold = true))
        }
        y += 74f

        // Where it went
        val byCat = spends.groupBy { it.categoryKey }.mapValues { (_, v) -> v.sumOf { it.amountPaise } }.toList().sortedByDescending { it.second }
        if (byCat.isNotEmpty()) {
            c.drawText("Where it went", M, y, paint(12f, bold = true)); y += 12f
            var x = M
            byCat.forEach { (k, v) ->
                val w = (W - 2 * M) * v / spent.coerceAtLeast(1)
                fill.color = Catalog.color(k).toInt(); c.drawRect(x, y, x + w, y + 8f, fill); x += w
            }
            y += 22f
            byCat.forEach { (k, v) ->
                need(20f)
                fill.color = Catalog.color(k).toInt(); c.drawCircle(M + 4f, y - 3f, 4f, fill)
                c.drawText(Catalog.categoryName(k), M + 16f, y, paint(10f))
                val b = if (singleMonth) budgets.firstOrNull { it.category == k } else null
                if (b != null) {
                    val pct = (v * 100 / b.amountPaise.coerceAtLeast(1)).toInt()
                    c.drawText("budget " + Money.whole(b.amountPaise) + " · $pct%", W - M - 140f, y, paint(9f, if (pct > 100) DANGER else if (pct >= 80) ACCENT_TEXT else TEXT3, right = true))
                }
                c.drawText("${(v * 100 / spent.coerceAtLeast(1))}%", W - M - 70f, y, paint(9f, TEXT3, right = true))
                c.drawText(Money.whole(v), W - M, y, paint(10f, bold = true, right = true))
                fill.color = LINE; c.drawRect(M, y + 6f, W - M, y + 6.5f, fill)
                y += 18f
            }
            y += 14f
        }

        // Compared with the 3 months before (single month only)
        if (singleMonth) {
            val prev = (1..3).map { ym.minusMonths(it.toLong()) }.map { m -> Budgets.spentByCategory(all, m) }
            val avg = prev.sumOf { it.values.sum() } / 3
            if (avg > 0) {
                need(50f)
                c.drawText("Compared with the 3 months before", M, y, paint(12f, bold = true)); y += 18f
                val diff = spent - avg
                val pct = kotlin.math.abs(diff * 100 / avg)
                val jump = byCat.map { (k, v) -> k to v - prev.sumOf { it[k] ?: 0L } / 3 }.maxByOrNull { it.second }
                val line = "Spent " + Money.whole(kotlin.math.abs(diff)) + " ($pct%) " + (if (diff >= 0) "more" else "less") + " than your 3-month average of " + Money.whole(avg) + "." +
                    (if (jump != null && jump.second > 0) " " + Catalog.categoryName(jump.first) + " went up the most (+" + Money.whole(jump.second) + ")." else "")
                y = wrap(c, line, M, y, W - 2 * M, paint(10f, TEXT2), 14f) + 14f
            }
        }

        // Every transaction
        need(40f)
        c.drawText("All transactions · ${rows.size}", M, y, paint(12f, bold = true)); y += 18f
        val small = paint(8.5f); val smallMuted = paint(8.5f, TEXT3)
        var lastDay: LocalDate? = null
        for (t in rows.sortedByDescending { it.occurredAt }) {
            need(14f)
            val d = Ledger.day(t)
            c.drawText(if (d != lastDay) Dates.dayMonth(d) else "", M, y, smallMuted)
            lastDay = d
            c.drawText(ellipsize(Ledger.title(t), small, 210f), M + 52f, y, small)
            c.drawText(ellipsize(Ledger.meta(t, withTime = false), smallMuted, 150f), M + 280f, y, smallMuted)
            c.drawText(Money.signed(t.amountPaise, t.isCredit), W - M, y,
                paint(8.5f, if (t.isCredit) CREDIT else if (t.status == TxnStatus.IGNORED) TEXT3 else INK, bold = true, right = true))
            fill.color = LINE; c.drawRect(M, y + 4f, W - M, y + 4.4f, fill)
            y += 14f
        }
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }

    private fun ellipsize(s: String, p: Paint, max: Float): String {
        if (p.measureText(s) <= max) return s
        var end = s.length
        while (end > 0 && p.measureText(s, 0, end) + p.measureText("…") > max) end--
        return s.take(end) + "…"
    }

    private fun wrap(c: Canvas, text: String, x: Float, y0: Float, width: Float, p: Paint, lh: Float): Float {
        var y = y0
        var line = ""
        for (word in text.split(' ')) {
            val next = if (line.isEmpty()) word else "$line $word"
            if (p.measureText(next) > width) { c.drawText(line, x, y, p); y += lh; line = word } else line = next
        }
        if (line.isNotEmpty()) { c.drawText(line, x, y, p); y += lh }
        return y
    }
}
