package app.expenseslog.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Money {
    /** Indian digit grouping: 1,23,456. */
    fun group(rupees: Long): String {
        val s = abs(rupees).toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "$rest,$last3"
    }

    /** "₹1,23,456" or "₹250.50"; paise shown only when non-zero unless [alwaysPaise]. */
    /** "−₹250" for money out, "+₹450" for money in. */
    fun signed(paise: Long, isCredit: Boolean): String = (if (isCredit) "+" else "−") + format(paise)

    fun format(paise: Long, alwaysPaise: Boolean = false): String {
        val sign = if (paise < 0) "-" else ""
        val p = abs(paise)
        val main = "₹" + group(p / 100)
        val frac = p % 100
        return sign + if (frac == 0L && !alwaysPaise) main else main + ".%02d".format(frac)
    }

    /** Rounded to the nearest rupee, for sentences and estimates: "₹4,559". */
    fun whole(paise: Long): String = format(Math.round(paise / 100.0) * 100)

    /** Whole-rupee part and ".50"-style paise part, for the hero number. */
    fun split(paise: Long): Pair<String, String> {
        val p = abs(paise)
        return "₹" + group(p / 100) to ".%02d".format(p % 100)
    }

    /** Short axis labels: ₹950, ₹12k, ₹1.2L, ₹3.4Cr. */
    fun short(paise: Long): String {
        val r = paise / 100.0
        return when {
            r >= 1_00_00_000 -> "₹%.1fCr".format(r / 1_00_00_000).replace(".0Cr", "Cr")
            r >= 1_00_000 -> "₹%.1fL".format(r / 1_00_000).replace(".0L", "L")
            r >= 1_000 -> "₹%.0fk".format(r / 1_000)
            else -> "₹%.0f".format(r)
        }
    }

    /**
     * 1.0.1 (Rohit): amounts for tight spaces, in Indian units. Under ₹1,000 exact; then K with one decimal
     * (₹40.5K), L with two (₹1.08L, ₹13L) and Cr with two (₹2.4Cr). Trailing zeros go; ₹99,990 reads ₹1L, not ₹100K.
     */
    fun compact(paise: Long): String {
        val sign = if (paise < 0) "-" else ""
        val r = abs(paise) / 100.0
        fun num(v: Double, places: Int): String =
            java.math.BigDecimal(v).setScale(places, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        val units = listOf(Triple(1_00_00_000.0, 2, "Cr"), Triple(1_00_000.0, 2, "L"), Triple(1_000.0, 1, "K"))
        if (r < 1_000) return sign + "₹" + group(Math.round(r))
        // Pick the unit after rounding, so a value that rounds up to the next unit is written in it.
        for ((i, u) in units.withIndex()) {
            val (div, places, word) = u
            val shown = java.math.BigDecimal(r / div).setScale(places, java.math.RoundingMode.HALF_UP).toDouble()
            if (shown >= 1.0) {
                val up = units.getOrNull(i - 1)
                if (up != null && shown * div >= up.first) return sign + "₹" + num(shown * div / up.first, up.second) + up.third
                return sign + "₹" + num(shown, places) + word
            }
        }
        return sign + "₹" + group(Math.round(r))
    }

    /** Exact whole rupees while they fit in [maxChars] (with ₹ and commas), else [compact]. */
    fun fit(paise: Long, maxChars: Int): String = whole(paise).let { if (it.length <= maxChars) it else compact(paise) }

    /** Parse what was typed on the keypad ("250", "99.5") into paise. */
    fun parse(input: String): Long? {
        if (input.isBlank()) return null
        val parts = input.split('.')
        val rupees = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
        val paise = parts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLongOrNull() ?: 0
        return rupees * 100 + paise
    }
}

object Dates {
    val zone: ZoneId get() = ZoneId.systemDefault()
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val weekdayDayMonthShort = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val time = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val full = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val monthShort = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

    fun date(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    fun dateTime(millis: Long): LocalDateTime = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
    fun millis(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
    fun millis(dt: LocalDateTime): Long = dt.atZone(zone).toInstant().toEpochMilli()

    /** Day-group header: Today, Yesterday, Mon (this week), 24 Oct. */
    fun dayHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String = when {
        date == today -> "Today"
        date == today.minusDays(1) -> "Yesterday"
        date.isAfter(today.minusDays(7)) -> date.format(weekday)
        else -> date.format(dayMonth)
    }

    /** "Today", "Yesterday · Wed 28 Oct", "Tue 27 Oct". */
    fun dayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday · " + date.format(weekdayDayMonthShort)
        else -> date.format(weekdayDayMonthShort)
    }

    /** "Today, 29 Oct · 1:42 PM" or "Wed 28 Oct · 1:42 PM". */
    fun whenLabel(millis: Long, today: LocalDate = LocalDate.now()): String {
        val d = date(millis)
        val day = if (d == today) "Today, " + d.format(dayMonth) else if (d == today.minusDays(1)) "Yesterday, " + d.format(dayMonth) else d.format(weekdayDayMonthShort)
        return day + " · " + time(millis)
    }

    fun weekdayShort(date: LocalDate): String = date.format(weekday)

    fun dayMonth(date: LocalDate): String = date.format(dayMonth)
    fun weekdayDayMonth(date: LocalDate): String = date.format(weekdayDayMonth)
    fun time(millis: Long): String = dateTime(millis).format(time).uppercase()
    fun full(millis: Long): String = dateTime(millis).format(full)
    fun monthYear(date: LocalDate): String = date.format(monthYear)
    fun monthShort(date: LocalDate): String = date.format(monthShort)
}

/**
 * Categories as the user has them (names, colours, order, hidden), loaded from the database.
 * Backed by Compose state so screens update when a category is renamed or hidden.
 */
object Catalog {
    var all by androidx.compose.runtime.mutableStateOf<List<app.expenseslog.data.CategoryEntity>>(emptyList())

    private val byKey get() = all.associateBy { it.key }

    fun get(key: String?): app.expenseslog.data.CategoryEntity? = key?.let { byKey[it] }

    fun categoryName(key: String): String = byKey[key]?.name ?: DefaultCategories.byKey(key)?.name ?: "Uncategorized"
    fun subName(key: String?): String? = key?.let { byKey[it]?.name }
    fun categoryOfSub(subKey: String): String = subKey.substringBefore('.')

    /** "Food › Eating out", or just the category. */
    fun label(categoryKey: String, subKey: String?): String {
        val sub = subName(subKey)
        val cat = categoryName(categoryKey)
        return if (sub == null) cat else "$cat › $sub"
    }

    fun color(categoryKey: String): Long = byKey[categoryKey]?.color ?: app.expenseslog.data.CategoryColors.forKey(categoryKey)
    fun icon(categoryKey: String): String = byKey[categoryKey]?.icon ?: DefaultCategories.byKey(categoryKey)?.icon ?: "uncategorized"

    private fun roots(kind: String, includeHidden: Boolean) =
        all.filter { it.parentKey == null && it.kind == kind && (includeHidden || !it.hidden) }.sortedBy { it.position }

    fun expense(includeHidden: Boolean = false) = roots("EXPENSE", includeHidden)
    fun income(includeHidden: Boolean = false) = roots("INCOME", includeHidden)
    fun system(includeHidden: Boolean = false) = roots("SYSTEM", includeHidden)

    fun subs(categoryKey: String, includeHidden: Boolean = false) =
        all.filter { it.parentKey == categoryKey && (includeHidden || !it.hidden) }.sortedBy { it.position }
}

private typealias DefaultCategories = app.expenseslog.categorizer.DefaultCategories
