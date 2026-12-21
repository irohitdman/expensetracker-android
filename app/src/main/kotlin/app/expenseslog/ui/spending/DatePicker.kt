package app.expenseslog.ui.spending

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.l2.L2SheetHead
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.*
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

/** 8.2 Pick dates: the custom-range sheet behind the calendar on Spending. */
private fun shortMonth(d: LocalDate) = d.month.getDisplayName(JTextStyle.SHORT, Locale.ENGLISH)
private fun wd(d: LocalDate) = d.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.ENGLISH)
private fun lbl(d: LocalDate) = wd(d) + " " + d.dayOfMonth + " " + shortMonth(d)
private fun dm(d: LocalDate) = "" + d.dayOfMonth + " " + shortMonth(d)
private fun fullMonth(d: LocalDate) = d.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH)
/** BUG-023: the year shows whenever the day is not in this year. */
private fun comma(d: LocalDate, today: LocalDate) = wd(d) + ", " + d.dayOfMonth + " " + shortMonth(d) + if (d.year != today.year) " " + d.year else ""
private fun plural(n: Int, w: String) = "$n $w" + if (n == 1) "" else "s"
private fun days(a: LocalDate, b: LocalDate) = ChronoUnit.DAYS.between(a, b).toInt() + 1

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun DatePickerSheet(from0: LocalDate, to0: LocalDate, today: LocalDate, earliest: LocalDate?, onClose: () -> Unit, onShow: (LocalDate, LocalDate) -> Unit) {
    var from by remember { mutableStateOf(from0) }; var to by remember { mutableStateOf(minOf(to0, today)) }
    var editTo by remember { mutableStateOf(true) }
    var ym by remember { mutableStateOf(YearMonth.from(to)) }
    var months by remember { mutableStateOf(false) }   // 8.2c month and year
    fun set(a: LocalDate, b: LocalDate) { from = a; to = b; ym = YearMonth.from(if (editTo) b else a); months = false }
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        L2SheetHead("Pick dates", null, onClose)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val lm = YearMonth.from(today).minusMonths(1)
            listOf("Last 7 days" to (today.minusDays(6) to today), "Last 30 days" to (today.minusDays(29) to today), "This month" to (today.withDayOfMonth(1) to today), "Last month" to (lm.atDay(1) to lm.atEndOfMonth())).forEach { (l, r) ->
                val on = from == r.first && to == r.second
                Box(Modifier.height(34.dp).clip(CircleShape).background(if (on) L2.ink else L2.grey).clickable { set(r.first, r.second) }.padding(horizontal = 12.dp).semantics { selected = on }, contentAlignment = Alignment.Center) {
                    T(l, 13, 500, if (on) Color.White else L2.ink, maxLines = 1) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RangeBox("From", comma(from, today), !editTo, Modifier.weight(1f)) { editTo = false; ym = YearMonth.from(from) }
            RangeBox("To", comma(to, today), editTo, Modifier.weight(1f)) { editTo = true; ym = YearMonth.from(to) }
        }
        if (months) MonthYear(ym, today, earliest, { ym = it }) { ym = it; months = false }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                val canNext = ym.isBefore(YearMonth.from(today))
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { ym = ym.minusMonths(1) }.semantics { contentDescription = "Previous month" }, contentAlignment = Alignment.Center) { Icon(L2I.back, null, tint = L2.ink, modifier = Modifier.size(18.dp)) }
                MonthTitle(ym, false) { months = true }
                Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = canNext) { ym = ym.plusMonths(1) }.semantics { contentDescription = "Next month" }, contentAlignment = Alignment.Center) { Icon(L2I.chev, null, tint = if (canNext) L2.ink else L2.t4, modifier = Modifier.size(18.dp)) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth()) { "MTWTFSS".forEach { T("$it", 12, 500, L2.t3, align = TextAlign.Center, modifier = Modifier.weight(1f)) } }
                // BUG-021: always six rows, so the sheet never jumps between months; the spill-over days are greyed.
                val lead = ym.atDay(1).dayOfWeek.value - 1
                val cells: List<LocalDate?> = List(lead) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
                val all = cells + (1..(42 - cells.size)).map { ym.plusMonths(1).atDay(it) }
                all.chunked(7).forEach { week -> Row(Modifier.fillMaxWidth()) {
                    week.forEachIndexed { i, d ->
                        if (d == null) Spacer(Modifier.weight(1f).height(42.dp)) else {
                            val spill = YearMonth.from(d) != ym
                            val fut = d.isAfter(today); val endp = !spill && (d == from || d == to); val inR = !spill && !d.isBefore(from) && !d.isAfter(to) && from != to
                            val band = when { !inR -> RoundedCornerShape(0.dp); d == from -> RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50); d == to -> RoundedCornerShape(topEndPercent = 50, bottomEndPercent = 50); else -> RoundedCornerShape(0.dp) }
                            Box(Modifier.weight(1f).height(42.dp).clip(band).background(if (inR) L2.grey else Color.Transparent)
                                .clickable(enabled = !fut && !spill) {
                                    if (editTo) { if (d.isBefore(from)) { from = d; editTo = true } else to = d } else { from = d; if (d.isAfter(to)) to = d; editTo = true }
                                }, contentAlignment = Alignment.Center) {
                                val todayRing = d == today && !endp && !spill
                                Box(Modifier.size(40.dp).clip(CircleShape).background(if (endp) L2.ink else Color.Transparent).then(if (todayRing) Modifier.border(1.5.dp, L2.orange, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                                    T("${d.dayOfMonth}", 15, if (endp) 600 else 500, when { endp -> Color.White; fut || spill -> Color(0xFFC4C9D1); else -> L2.ink }, num = true)
                                }
                            }
                        }
                    }
                } }
            }
        }
        T(if (months) "Pick a month to see its days" else plural(days(from, to), "day"), 13, 400, L2.t3, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val same = from.month == to.month && from.year == to.year
        val label = if (from == to) dm(from) else (if (same) "${from.dayOfMonth}" else dm(from)) + " – " + dm(to)
        Box(Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(L2.ink).clickable { onShow(from, to) }, contentAlignment = Alignment.Center) {
            T("Show " + label + if (to.year != today.year) " " + to.year else "", 16, 600, Color.White) }
    } } }
}

@Composable
private fun MonthTitle(ym: YearMonth, open: Boolean, onClick: () -> Unit) {
    Row(Modifier.height(36.dp).clip(CircleShape).background(L2.grey).clickable(onClick = onClick).padding(horizontal = 12.dp).semantics { contentDescription = "Pick month and year" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        T(ym.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH) + " " + ym.year, 16, 600, L2.ink)
        Icon(L2I.chevDown, null, tint = L2.ink, modifier = Modifier.size(14.dp).rotate(if (open) 180f else 0f))
    }
}

/** 8.2c BUG-024: the month title opens a year switch and the twelve months; years start at the first spend, months to come are greyed. */
@Composable
private fun MonthYear(ym: YearMonth, today: LocalDate, earliest: LocalDate?, onYear: (YearMonth) -> Unit, onMonth: (YearMonth) -> Unit) {
    val first = (earliest ?: today).year.coerceAtMost(today.year)
    val years = (first..today.year).toList().takeLast(4)
    Column(Modifier.heightIn(min = 302.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) { MonthTitle(ym, true) { onMonth(ym) } }
        if (years.size > 1) Row(Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xFFEEF0F3)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            years.forEach { y ->
                val on = y == ym.year
                Box(Modifier.weight(1f).height(36.dp).then(if (on) Modifier.shadow(1.dp, CircleShape) else Modifier).clip(CircleShape).background(if (on) Color.White else Color.Transparent)
                    .clickable { val m = YearMonth.of(y, ym.monthValue); onYear(if (m.isAfter(YearMonth.from(today))) YearMonth.from(today) else m) }.semantics { selected = on },
                    contentAlignment = Alignment.Center) { T("$y", 14, if (on) 600 else 500, if (on) L2.ink else L2.t2) }
            }
        }
        (1..12).chunked(4).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { mo ->
                val m = YearMonth.of(ym.year, mo); val fut = m.isAfter(YearMonth.from(today)); val on = m == ym
                Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(when { on -> L2.ink; fut -> Color(0xFFF7F8FA); else -> L2.grey }).clickable(enabled = !fut) { onMonth(m) }.semantics { selected = on },
                    contentAlignment = Alignment.Center) {
                    T(java.time.Month.of(mo).getDisplayName(JTextStyle.SHORT, Locale.ENGLISH), 15, if (on) 600 else 500, when { on -> Color.White; fut -> Color(0xFFC4C9D1); else -> L2.ink })
                }
            }
        } }
        val from = earliest?.let { it.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH) + " " + it.year }
        T((if (from != null) "Kharcha has your spends from $from, so the years start there. " else "") + "Months still to come are greyed out.", 13, 400, L2.t3, align = TextAlign.Center, lh = 1.4f, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun RangeBox(k: String, v: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = RoundedCornerShape(16.dp)
    Column(modifier.clip(s).background(L2.grey).then(if (on) Modifier.border(2.dp, L2.ink, s) else Modifier).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp).semantics { selected = on },
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        T(k, 12, 400, L2.t2)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Icon(L2I.cal, null, tint = L2.ink, modifier = Modifier.size(14.dp)); T(v, 15, 600, L2.ink, maxLines = 1) }
    }
}

/** 8.8: one category over a day (or a period): share ring, breakup by type, the week's bars, its spends. */
