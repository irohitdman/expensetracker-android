package app.expenseslog.ui.l2

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.kit.KSheet
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val shortDay = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

/** Sheet title, sub line and the round close button. */
@Composable
fun L2SheetHead(title: String, sub: String?, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, 22, 600, L2.ink, ls = -0.02f); if (sub != null) T(sub, 13, 400, L2.t2, lh = 1.4f)
        }
        L2RoundButton(L2I.close, "Close", L2.grey, onClick = onClose)
    }
}

/**
 * 6.2b2 When was it?: Today and Yesterday as quick picks, then the month; the picked day in ink,
 * today ringed in orange, days still to come greyed. The button names the day.
 */
@Composable
fun DaySheet(initial: LocalDate, title: String = "When was it?", sub: String = "Pick the day. You can add a time next.", onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    var day by remember { mutableStateOf(initial) }
    var ym by remember { mutableStateOf(YearMonth.from(initial)) }
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        L2SheetHead(title, sub, onClose)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickChip("Today", day == today) { day = today; ym = YearMonth.from(today) }
            QuickChip("Yesterday", day == today.minusDays(1)) { day = today.minusDays(1); ym = YearMonth.from(day) }
            if (day != today && day != today.minusDays(1)) QuickChip(day.format(shortDay), true) {}
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { ym = ym.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(L2I.back, "Previous month", tint = L2.ink, modifier = Modifier.size(18.dp)) }
            T(ym.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + ym.year, 16, 600, L2.ink, align = TextAlign.Center, modifier = Modifier.weight(1f))
            val canNext = ym.isBefore(YearMonth.from(today))
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = canNext) { ym = ym.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(L2I.chev, "Next month", tint = if (canNext) L2.ink else L2.dotOff, modifier = Modifier.size(18.dp)) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row { listOf("M", "T", "W", "T", "F", "S", "S").forEach { T(it, 12, 400, L2.t3, align = TextAlign.Center, modifier = Modifier.weight(1f)) } }
            val lead = ym.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
            val cells = List(lead) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
            // BUG-021: always six rows so the sheet keeps its height from month to month.
            (cells + List(42 - cells.size) { null }).chunked(7).forEach { week ->
                Row {
                    week.forEach { d ->
                        Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                            if (d != null) {
                                val fut = d.isAfter(today); val on = d == day
                                Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) L2.ink else Color.Transparent)
                                    .then(if (d == today && !on) Modifier.border(1.5.dp, L2.orange, CircleShape) else Modifier)
                                    .clickable(enabled = !fut) { day = d }, contentAlignment = Alignment.Center) {
                                    T("${d.dayOfMonth}", 15, if (on) 600 else 500, when { on -> Color.White; fut -> L2.dotOff; else -> L2.ink })
                                }
                            }
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        L2Button("Use " + if (day == today) "today" else day.format(shortDay)) { onPick(day) }
    } } }
}

@Composable
private fun QuickChip(text: String, on: Boolean, onClick: () -> Unit) =
    Box(Modifier.height(36.dp).clip(CircleShape).background(if (on) L2.ink else L2.grey).clickable(onClick = onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { T(text, 14, 500, if (on) Color.White else L2.ink) }

/** 6.2c2 Time of the spend: the one time wheel (hour, minute, AM/PM on a grey band); the button names the time. */
@Composable
fun TimeSheet(initial: LocalTime, sub: String?, onClose: () -> Unit, onPick: (LocalTime) -> Unit) {
    var m by remember { mutableStateOf(initial.hour * 60 + initial.minute - initial.minute % 15) }
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        L2SheetHead("Time of the spend", sub, onClose)
        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(L2.grey))
            Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val h12 = (m / 60).let { if (it % 12 == 0) 12 else it % 12 }
                fun to24(h: Int, pm: Boolean) = (h % 12) + if (pm) 12 else 0
                app.expenseslog.ui.settings.Wheel((1..12).map { "$it" }, h12 - 1, Modifier.weight(1f)) { i -> m = to24(i + 1, m >= 720) * 60 + m % 60 }
                T(":", 22, 600, L2.ink)
                app.expenseslog.ui.settings.Wheel(listOf("00", "15", "30", "45"), (m % 60) / 15, Modifier.weight(1f)) { i -> m = m / 60 * 60 + i * 15 }
                app.expenseslog.ui.settings.Wheel(listOf("AM", "PM"), if (m >= 720) 1 else 0, Modifier.weight(1f)) { i -> m = to24((m / 60).let { if (it % 12 == 0) 12 else it % 12 }, i == 1) * 60 + m % 60 }
            }
        }
        L2Button("Set " + app.expenseslog.ui.settings.timeLabel(m)) { onPick(LocalTime.of(m / 60, m % 60)) }
    } } }
}
