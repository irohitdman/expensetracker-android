package app.expenseslog.insights

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** One counted expense (income, transfers and ignored rows are filtered out by the caller). */
data class Spend(
    val date: LocalDate,
    val amountPaise: Long,
    /** Set when the payee is marked as a monthly payment (rent, EMI, bills, subscriptions). */
    val recurringKey: String? = null,
)

/** A payee Rohit marked as "monthly", with the amount expected each cycle. */
data class MonthlyPayment(val key: String, val label: String, val expectedPaise: Long)

data class PendingRecurring(val key: String, val label: String, val expectedPaise: Long)

data class ChartPoint(val dayIndex: Int, val cumulativePaise: Long)

data class HomeSummary(
    val today: LocalDate,
    val spentSoFarPaise: Long,
    val projectedPaise: Long,
    val monthEnd: LocalDate,
    val daysElapsed: Int,
    val daysLeft: Int,
    /** Daily variable (non-recurring) spend rate used for the remaining days. */
    val runRatePaise: Long,
    val pendingRecurring: List<PendingRecurring>,
    /** Null in the first month, when there is not 30 days of history yet. */
    val comparison: Comparison?,
    val dailyAverageThisMonthPaise: Long,
    /** Cumulative spend per day of this month, day 1 .. today. */
    val thisMonthCurve: List<ChartPoint>,
    /** Cumulative spend over the last 30 days (ending yesterday), for the grey comparison line. */
    val last30Curve: List<ChartPoint>,
) {
    val pendingRecurringPaise get() = pendingRecurring.sumOf { it.expectedPaise }
}

data class Comparison(
    val last30TotalPaise: Long,
    /** projected - last 30 days; positive means spending more. */
    val changePaise: Long,
    /** Change as a percentage of the last 30 days, or null when that total is zero. */
    val changePercent: Double?,
    val dailyAverageLast30Paise: Long,
)

/**
 * Home-screen numbers from PROJECT_CONTEXT.md "Projection (first version)":
 *
 *   projected = spent_so_far + expected_recurring_not_yet_paid + daily_run_rate x days_left
 *
 * The run rate is this month's average daily variable spend, blended with the last 30 days'
 * average early in the month: on day d the weight of this month is min(d, 10) / 10.
 * The comparison is against the rolling last 30 days, the 30 days ending yesterday.
 */
object Projection {

    const val BLEND_DAYS = 10

    fun compute(
        today: LocalDate,
        spends: List<Spend>,
        monthlyPayments: List<MonthlyPayment>,
        /** Earliest date we have data for (first SMS in the backfill), to know if history is complete. */
        historyStart: LocalDate?,
    ): HomeSummary {
        val monthStart = today.withDayOfMonth(1)
        val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
        val daysElapsed = today.dayOfMonth
        val daysLeft = today.lengthOfMonth() - daysElapsed

        val thisMonth = spends.filter { !it.date.isBefore(monthStart) && !it.date.isAfter(today) }
        val spentSoFar = thisMonth.sumOf { it.amountPaise }
        val variableThisMonth = thisMonth.filter { it.recurringKey == null }.sumOf { it.amountPaise }
        val thisMonthDailyAvg = variableThisMonth / daysElapsed

        val windowStart = today.minusDays(30)
        val windowEnd = today.minusDays(1)
        val last30 = spends.filter { !it.date.isBefore(windowStart) && !it.date.isAfter(windowEnd) }
        val last30Total = last30.sumOf { it.amountPaise }
        // Need history covering the whole window, and some spending in it, to compare fairly.
        val hasFullWindow = historyStart != null && !historyStart.isAfter(windowStart) && last30Total > 0
        val last30VariableDaily = last30.filter { it.recurringKey == null }.sumOf { it.amountPaise } / 30

        val runRate = if (hasFullWindow) {
            val w = minOf(daysElapsed, BLEND_DAYS)
            (thisMonthDailyAvg * w + last30VariableDaily * (BLEND_DAYS - w)) / BLEND_DAYS
        } else {
            thisMonthDailyAvg
        }

        val paidKeys = thisMonth.mapNotNull { it.recurringKey }.toSet()
        val pending = monthlyPayments
            .filter { it.key !in paidKeys }
            .map { PendingRecurring(it.key, it.label, it.expectedPaise) }

        val projected = spentSoFar + pending.sumOf { it.expectedPaise } + runRate * daysLeft

        val comparison = if (hasFullWindow) {
            val change = projected - last30Total
            Comparison(
                last30TotalPaise = last30Total,
                changePaise = change,
                changePercent = if (last30Total > 0) change * 100.0 / last30Total else null,
                dailyAverageLast30Paise = last30Total / 30,
            )
        } else {
            null
        }

        return HomeSummary(
            today = today,
            spentSoFarPaise = spentSoFar,
            projectedPaise = projected,
            monthEnd = monthEnd,
            daysElapsed = daysElapsed,
            daysLeft = daysLeft,
            runRatePaise = runRate,
            pendingRecurring = pending,
            comparison = comparison,
            dailyAverageThisMonthPaise = spentSoFar / daysElapsed,
            thisMonthCurve = cumulative(thisMonth, monthStart, daysElapsed),
            last30Curve = if (hasFullWindow) cumulative(last30, windowStart, 30) else emptyList(),
        )
    }

    private fun cumulative(spends: List<Spend>, start: LocalDate, days: Int): List<ChartPoint> {
        val perDay = LongArray(days)
        for (s in spends) {
            val i = ChronoUnit.DAYS.between(start, s.date).toInt()
            if (i in 0 until days) perDay[i] += s.amountPaise
        }
        var running = 0L
        return perDay.mapIndexed { i, v -> running += v; ChartPoint(i + 1, running) }
    }
}
