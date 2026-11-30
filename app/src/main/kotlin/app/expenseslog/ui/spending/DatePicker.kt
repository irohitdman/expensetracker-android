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
private fun comma(d: LocalDate) = wd(d) + ", " + d.dayOfMonth + " " + shortMonth(d)
private fun plural(n: Int, w: String) = "$n $w" + if (n == 1) "" else "s"
private fun days(a: LocalDate, b: LocalDate) = ChronoUnit.DAYS.between(a, b).toInt() + 1

@Composable
internal fun DatePickerSheet(from0: LocalDate, to0: LocalDate, today: LocalDate, onClose: () -> Unit, onShow: (LocalDate, LocalDate) -> Unit) {
    var from by remember { mutableStateOf(from0) }; var to by remember { mutableStateOf(to0) }
    var editTo by remember { mutableStateOf(true) }
    var ym by remember { mutableStateOf(YearMonth.from(to0)) }
    fun set(a: LocalDate, b: LocalDate) { from = a; to = b; ym = YearMonth.from(b) }
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            T("Pick dates", 20, 600)
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.line2).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Icon(L.Close, "Close", tint = C.ink, modifier = Modifier.size(18.dp)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val lm = YearMonth.from(today).minusMonths(1)
            listOf("Last 7 days" to (today.minusDays(6) to today), "Last 30 days" to (today.minusDays(29) to today), "This month" to (today.withDayOfMonth(1) to today), "Last month" to (lm.atDay(1) to lm.atEndOfMonth())).forEach { (l, r) ->
                Box(Modifier.height(36.dp).clip(CircleShape).background(C.white).border(1.dp, C.ring, CircleShape).clickable { set(r.first, r.second) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { T(l, 14, 500, maxLines = 1) }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.line2).padding(5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RangeBox("From", comma(from), !editTo, Modifier.weight(1f)) { editTo = false; ym = YearMonth.from(from) }
            Icon(L.ArrowForward, null, tint = Color(0xFFA39B94), modifier = Modifier.size(16.dp))
            RangeBox("To", comma(to), editTo, Modifier.weight(1f)) { editTo = true; ym = YearMonth.from(to) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            val canNext = ym.isBefore(YearMonth.from(today))
            Box(Modifier.size(40.dp).clip(CircleShape).background(C.line2).clickable { ym = ym.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(L.KeyboardArrowLeft, "Previous month", tint = C.ink, modifier = Modifier.size(18.dp)) }
            T(ym.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH) + " " + ym.year, 16, 600)
            Box(Modifier.size(40.dp).clip(CircleShape).background(C.line2).clickable(enabled = canNext) { ym = ym.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(L.KeyboardArrowRight, "Next month", tint = if (canNext) C.ink else Color(0xFFBDB5AD), modifier = Modifier.size(18.dp)) }
        }
        Column {
            Row(Modifier.fillMaxWidth()) { "MTWTFSS".forEach { T("$it", 12, 500, C.t3, align = TextAlign.Center, modifier = Modifier.weight(1f)) } }
            val cells = List(ym.atDay(1).dayOfWeek.value - 1) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
            cells.chunked(7).forEach { week -> Row(Modifier.fillMaxWidth()) {
                (0..6).forEach { i ->
                    val d = week.getOrNull(i)
                    if (d == null) Spacer(Modifier.weight(1f).height(46.dp)) else {
                        val fut = d.isAfter(today); val endp = d == from || d == to; val inR = !d.isBefore(from) && !d.isAfter(to)
                        Box(Modifier.weight(1f).height(46.dp).background(if (inR && from != to) C.soft else Color.Transparent).clickable(enabled = !fut) {
                            if (editTo) { if (d.isBefore(from)) { from = d; editTo = true } else to = d } else { from = d; if (d.isAfter(to)) to = d; editTo = true }
                        }, contentAlignment = Alignment.Center) {
                            val todayRing = d == today && !endp
                            Box(Modifier.size(40.dp).clip(CircleShape).background(if (endp) C.ink else Color.Transparent).then(if (todayRing) Modifier.border(1.5.dp, C.ink, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                                T("${d.dayOfMonth}", 15, 500, if (endp) C.white else if (fut) Color(0xFFBDB5AD) else C.ink, num = true)
                            }
                        }
                    }
                }
            } }
        }
        T(plural(days(from, to), "day") + " picked. Tap a day to change the end, or From to change the start.", 13, 400, C.t2, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Box(Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(C.ink).clickable { onShow(from, to) }, contentAlignment = Alignment.Center) { T("Show " + (if (from.month == to.month && from.year == to.year) "${from.dayOfMonth}" else dm(from)) + " – " + dm(to), 16, 600, C.white) }
    } } }
}

@Composable
private fun RangeBox(k: String, v: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = RoundedCornerShape(14.dp)
    Column(modifier.heightIn(min = 52.dp).then(if (on) Modifier.border(2.dp, C.ink, s) else Modifier).clip(s).background(if (on) C.white else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
        T(k, 12, 400, C.t2); T(v, 16, 600, maxLines = 1)
    }
}

/** 8.8: one category over a day (or a period): share ring, breakup by type, the week's bars, its spends. */
