package app.expenseslog.data

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Where one budget stands in a month. */
data class BudgetStatus(
    val budget: BudgetEntity,
    val spentPaise: Long,
) {
    val key get() = budget.category
    val isOverall get() = budget.category == BudgetEntity.OVERALL
    val leftPaise get() = budget.amountPaise - spentPaise
    val over get() = spentPaise > budget.amountPaise
    /** Whole percent used; can pass 100. */
    val percent: Int get() = if (budget.amountPaise <= 0) 0 else (spentPaise * 100 / budget.amountPaise).toInt()
    val nearLimit get() = !over && percent >= 80
}

/** Pure budget maths over the transaction list, shared by the screens and the alerts. */
object Budgets {
    /** Counts toward a budget: approved expenses (same rule as every spending total). */
    private fun counts(t: TransactionEntity) = t.status == TxnStatus.CONFIRMED && t.type == TxnType.EXPENSE

    fun spentByCategory(txns: List<TransactionEntity>, ym: YearMonth, zone: ZoneId = ZoneId.systemDefault()): Map<String, Long> {
        val from = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return txns.filter { counts(it) && it.occurredAt in from until to }
            .groupBy { it.categoryKey }.mapValues { (_, v) -> v.sumOf { it.amountPaise } }
    }

    /** What applies in [ym]: every-month budgets, with that month's own ones on top. */
    fun forMonth(budgets: List<BudgetEntity>, ym: YearMonth): List<BudgetEntity> {
        val own = budgets.filter { it.onlyMonth == ym.toString() }
        val taken = own.map { it.category }.toSet()
        return budgets.filter { it.onlyMonth == null && it.category !in taken } + own
    }

    /** Overall first, then categories in the order given by [categoryOrder]. */
    fun statuses(budgets: List<BudgetEntity>, txns: List<TransactionEntity>, ym: YearMonth, categoryOrder: List<String> = emptyList()): List<BudgetStatus> {
        val byCat = spentByCategory(txns, ym)
        val total = byCat.values.sum()
        return forMonth(budgets, ym).map { BudgetStatus(it, if (it.category == BudgetEntity.OVERALL) total else byCat[it.category] ?: 0L) }
            .sortedBy { if (it.isOverall) -1 else categoryOrder.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    }

    /** Where "today" sits in the month, 0..1: the pace line on every bar. */
    fun pace(ym: YearMonth, today: LocalDate): Float = when {
        YearMonth.from(today).isAfter(ym) -> 1f
        YearMonth.from(today).isBefore(ym) -> 0f
        else -> today.dayOfMonth.toFloat() / ym.lengthOfMonth()
    }

    /** Average monthly spend of a category (or everything) over the 3 full months before [ym]; null without history. */
    fun threeMonthAverage(txns: List<TransactionEntity>, ym: YearMonth, categoryKey: String?, historyStart: LocalDate?): Long? {
        val months = (1..3).map { ym.minusMonths(it.toLong()) }
            .filter { historyStart == null || !it.atEndOfMonth().isBefore(historyStart) }
        if (months.isEmpty()) return null
        val sums = months.map { m -> spentByCategory(txns, m).let { if (categoryKey == null) it.values.sum() else it[categoryKey] ?: 0L } }
        if (sums.all { it == 0L }) return null
        return sums.sum() / months.size
    }

    /**
     * BUG-019 (9.2, 9.2c): the month's forecast from history, not a straight line. With up to 3 full months before
     * [ym], it asks how much of a month you usually have spent by day [upto] and scales today's total by that share,
     * so rent and other first-week payments are not counted again. Without history it is an early estimate:
     * big one-off spends (₹5,000 and up, or a fifth of the month so far) count once and only the rest is projected.
     */
    fun forecast(txns: List<TransactionEntity>, ym: YearMonth, upto: Int, historyStart: LocalDate?, zone: ZoneId = ZoneId.systemDefault()): Forecast {
        val len = ym.lengthOfMonth(); val d = upto.coerceIn(1, len)
        fun dayOf(t: TransactionEntity) = Instant.ofEpochMilli(t.occurredAt).atZone(zone).toLocalDate()
        val mine = txns.filter { counts(it) && YearMonth.from(dayOf(it)) == ym && dayOf(it).dayOfMonth <= d }
        val spent = mine.sumOf { it.amountPaise }
        if (d >= len) return Forecast(spent, spent, false, null, emptyList())
        val start = historyStart?.let { if (it.dayOfMonth == 1) YearMonth.from(it) else YearMonth.from(it).plusMonths(1) }
        val history = (1..3).map { ym.minusMonths(it.toLong()) }.filter { start == null || !it.isBefore(start) }.mapNotNull { m ->
            val rows = txns.filter { counts(it) && YearMonth.from(dayOf(it)) == m }
            val total = rows.sumOf { it.amountPaise }
            if (total <= 0L) null else m to rows.filter { dayOf(it).dayOfMonth <= minOf(d, m.lengthOfMonth()) }.sumOf { it.amountPaise }.toDouble() / total
        }.sortedBy { it.first }
        val share = if (history.isEmpty()) null else history.sumOf { it.second } / history.size
        if (share != null && share >= .05) return Forecast(spent, maxOf(spent, Math.round(spent / share)), false, share.toFloat(), history.map { it.first })
        val big = maxOf(500_000L, spent / 5)
        val oneOff = mine.filter { it.amountPaise >= big }.sumOf { it.amountPaise }
        return Forecast(spent, oneOff + (spent - oneOff) * len / d, true, null, emptyList())
    }

    fun monthOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): YearMonth = YearMonth.from(Instant.ofEpochMilli(millis).atZone(zone))
}

/** What [Budgets.forecast] gives: [share] is the usual part of a month spent by this day; [early] when there is no history. */
data class Forecast(val spent: Long, val projected: Long, val early: Boolean, val share: Float?, val months: List<YearMonth>)
