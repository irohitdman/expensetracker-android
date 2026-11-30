package app.expenseslog.insights

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ProjectionTest {

    private val today = LocalDate.of(2026, 10, 20) // 31-day month: 20 elapsed, 11 left

    private fun daily(from: LocalDate, to: LocalDate, paise: Long): List<Spend> =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { Spend(it, paise) }.toList()

    @Test
    fun `first month uses the run rate only and shows no comparison`() {
        val spends = daily(LocalDate.of(2026, 10, 1), today, 500_00)
        val s = Projection.compute(today, spends, emptyList(), historyStart = LocalDate.of(2026, 10, 1))
        assertEquals(20 * 500_00L, s.spentSoFarPaise)
        assertEquals(500_00L, s.runRatePaise)
        assertEquals(31 * 500_00L, s.projectedPaise)
        assertNull(s.comparison)
    }

    @Test
    fun `steady spending projects flat against the last 30 days`() {
        val spends = daily(LocalDate.of(2026, 8, 1), today, 1_000_00)
        val s = Projection.compute(today, spends, emptyList(), historyStart = LocalDate.of(2026, 8, 1))
        assertEquals(31 * 1_000_00L, s.projectedPaise)
        val c = s.comparison!!
        assertEquals(30 * 1_000_00L, c.last30TotalPaise)
        assertEquals(1_000_00L, c.changePaise) // a 31-day month vs a 30-day window
    }

    @Test
    fun `monthly payment not yet seen is added once`() {
        val spends = daily(LocalDate.of(2026, 10, 1), today, 500_00) +
            Spend(LocalDate.of(2026, 9, 5), 20_000_00, "rent")
        val rent = MonthlyPayment("rent", "Rent", 20_000_00)
        val s = Projection.compute(today, spends, listOf(rent), historyStart = LocalDate.of(2026, 10, 1))
        assertEquals(31 * 500_00L + 20_000_00L, s.projectedPaise)
        assertEquals(1, s.pendingRecurring.size)

        val paid = spends + Spend(LocalDate.of(2026, 10, 5), 20_000_00, "rent")
        val s2 = Projection.compute(today, paid, listOf(rent), historyStart = LocalDate.of(2026, 10, 1))
        assertEquals(0, s2.pendingRecurring.size)
        // Rent is in spent so far, but not in the daily run rate.
        assertEquals(31 * 500_00L + 20_000_00L, s2.projectedPaise)
    }

    @Test
    fun `early in the month the run rate leans on the last 30 days`() {
        val day3 = LocalDate.of(2026, 11, 3)
        val history = daily(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 31), 1_000_00)
        val thisMonth = daily(LocalDate.of(2026, 11, 1), day3, 3_000_00)
        val s = Projection.compute(day3, history + thisMonth, emptyList(), historyStart = LocalDate.of(2026, 9, 1))
        // last 30 days (4 Oct .. 2 Nov) = 28 x 1000 + 2 x 3000 = 34,000 -> 1,133/day
        // this month 3,000/day, weight 3/10
        val last30Daily = (28 * 1_000_00L + 2 * 3_000_00L) / 30
        assertEquals((3_000_00L * 3 + last30Daily * 7) / 10, s.runRatePaise)
    }

    @Test
    fun `cumulative curve ends at spent so far`() {
        val spends = daily(LocalDate.of(2026, 10, 1), today, 100_00)
        val s = Projection.compute(today, spends, emptyList(), historyStart = null)
        assertEquals(20, s.thisMonthCurve.size)
        assertEquals(s.spentSoFarPaise, s.thisMonthCurve.last().cumulativePaise)
    }
}
