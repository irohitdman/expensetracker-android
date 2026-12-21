package app.expenseslog.ui.budgets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.data.BudgetEntity
import app.expenseslog.data.BudgetStatus
import app.expenseslog.data.Budgets
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.*
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.theme.Geist
import app.expenseslog.ui.theme.K
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JText
import java.util.Locale

/** Home's + Budget (F6): Budgets opens with its set-a-budget sheet up. */
object BudgetRequest { var setOverall = false }

private val T635 = Color(0xFF5A6271)
private fun full(ym: YearMonth) = ym.month.getDisplayName(JText.FULL, Locale.ENGLISH)
private fun short(ym: YearMonth) = ym.month.getDisplayName(JText.SHORT, Locale.ENGLISH)
private fun barColor(s: BudgetStatus): Color = when { s.over -> app.expenseslog.ui.l2.L2.over.dot; s.percent >= 90 || fast(s) -> app.expenseslog.ui.l2.L2.near.dot; else -> app.expenseslog.ui.l2.L2.track.dot }
/** Spending faster than the month (L2: "A bit fast"), from the pace of the month so far. */
private var paceNow = 1f
private fun fast(s: BudgetStatus) = !s.over && s.percent / 100f > paceNow + .05f

@Composable
private fun Bar(fraction: Float, color: Color, pace: Float?, height: Int) {
    BoxWithConstraints(Modifier.fillMaxWidth().height((height + 6).dp), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(height.dp).clip(CircleShape).background(Color(0x1414171C)))
        // A3: budget bars grow from the left when the screen opens (1.1 s, kh-fill), and glide to a new value.
        val calm = app.expenseslog.ui.l2.animationsOff(androidx.compose.ui.platform.LocalContext.current)
        val grow = remember { androidx.compose.animation.core.Animatable(if (calm) fraction else 0f) }
        LaunchedEffect(fraction) { grow.animateTo(fraction, androidx.compose.animation.core.tween(1100, 150, androidx.compose.animation.core.CubicBezierEasing(.16f, 1f, .3f, 1f))) }
        if (grow.value > 0f) Box(Modifier.fillMaxWidth(grow.value.coerceIn(0f, 1f)).height(height.dp).clip(CircleShape).background(color))
        // L2 rule (30 Nov, 9.1): no pace ticks on budget bars, anywhere. The bar is a plain fill.
    }
}

/** 9.1 Budgets tab, with ‹ › through past months, this month and next month. */
@Composable
fun BudgetsScreen(vm: KharchaViewModel, txns: List<TransactionEntity>, budgets: List<BudgetEntity>, today: LocalDate, historyStart: LocalDate?) = CanvasSized {
    val now = YearMonth.from(today)
    var shownText by rememberSaveable { mutableStateOf(now.toString()) }
    val ym = YearMonth.parse(shownText)
    val first = remember(txns, historyStart) { (historyStart?.let { YearMonth.from(it) } ?: txns.minOfOrNull { YearMonth.from(Ledger.day(it)) } ?: now).coerceAtMost(now) }
    val canPrev = ym.isAfter(first); val canNext = ym.isBefore(now.plusMonths(1))
    val past = ym.isBefore(now); val next = ym.isAfter(now)
    val order = Catalog.expense().map { it.key }
    val statuses = remember(budgets, txns, ym, order) { Budgets.statuses(budgets, txns, ym, order) }
    val overall = statuses.firstOrNull { it.isOverall }
    val byCat = statuses.filter { !it.isOverall && it.key in order }
    val spent = remember(txns, ym) { Budgets.spentByCategory(txns, ym) }
    val without = if (past || next) emptyList() else Catalog.expense().filter { c -> byCat.none { it.key == c.key } }
    val nowStat = remember(budgets, txns, now, order) { Budgets.statuses(budgets, txns, now, order) }
    var editing by remember { mutableStateOf(if (BudgetRequest.setOverall) BudgetEntity.OVERALL else null as String?) }
    LaunchedEffect(Unit) { BudgetRequest.setOverall = false }
    var forecast by remember { mutableStateOf(false) }
    val fc = remember(txns, ym, today, historyStart) { if (ym == now) Budgets.forecast(txns, ym, today.dayOfMonth, historyStart) else null }
    val len = ym.lengthOfMonth()
    val left = if (ym == now) len - today.dayOfMonth + 1 else 0

    fun carry(everyMonth: Boolean) { nowStat.forEach { s ->
        if (everyMonth) { vm.setBudget(s.budget.copy(key = s.key, onlyMonth = null)); if (s.budget.key != s.key) vm.removeBudget(s.budget.key) }
        else vm.setBudget(s.budget.copy(key = BudgetEntity.monthKey(s.key, ym.toString()), onlyMonth = ym.toString()))
    } }
    fun setSame(on: Boolean) {
        if (on) statuses.forEach { s -> vm.setBudget(s.budget.copy(key = s.key, onlyMonth = null)); if (s.budget.key != s.key) vm.removeBudget(s.budget.key) }
        else {
            // Keep what earlier months were measured against before the every-month rows go.
            var m = ym; while (!m.isBefore(first)) { val mm = m.toString(); statuses.forEach { s -> vm.setBudget(s.budget.copy(key = BudgetEntity.monthKey(s.key, mm), onlyMonth = mm)) }; m = m.minusMonths(1) }
            statuses.filter { it.budget.onlyMonth == null }.forEach { vm.removeBudget(it.budget.key) }
        }
    }

    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().verticalScroll(rememberScrollState()).padding(top = 22.dp, bottom = 120.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        paceNow = Budgets.pace(ym, today)
        T("Budgets", 30, 600, ls = -0.03f, modifier = Modifier.padding(horizontal = 22.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Arrow(L.KeyboardArrowLeft, "Previous month", canPrev) { shownText = ym.minusMonths(1).toString() }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                T(full(ym) + " ${ym.year}", 17, 600)
                T(when { next -> "Starts 1 ${short(ym)}"; past -> "Ended"; else -> "Today is ${today.dayOfMonth} ${short(ym)} · $left day" + (if (left == 1) "" else "s") + " to go" }, 12, 400, T635)
            }
            Arrow(L.KeyboardArrowRight, "Next month", canNext) { shownText = ym.plusMonths(1).toString() }
        }
        when {
            overall != null -> OverallCard(overall, fc, ym, today, txns, nowStat, past, next, { if (!past) editing = BudgetEntity.OVERALL }, { forecast = true }, ::setSame)
            next && nowStat.isNotEmpty() -> CarryCard(ym, now, nowStat, { carry(false) }, { carry(true) }) { editing = BudgetEntity.OVERALL }
            past -> Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().ccard(24, true).padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T("No budget was set for ${full(ym)}", 16, 600); T(Money.whole(spent.values.sum()) + " spent", 14, 400, T635)
            }
            else -> Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().ccard(24, true).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconDisc(L.TrackChanges, C.soft, C.rust, 44, 22, 14)
                    Column { T("Set a monthly budget", 17, 600); T(Money.whole(spent.values.sum()) + " spent so far this month", 13, 400, C.t3) }
                }
                CButton("Set a budget", height = 48) { editing = BudgetEntity.OVERALL }
            }
        }
        val carrying = next && overall == null && nowStat.isNotEmpty()
        if (byCat.isNotEmpty() && !carrying) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { T("By category", 20, 600, ls = -0.02f); T("${byCat.size} of ${order.size} set", 13, 400, C.t3) }
            Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth()) {
                byCat.forEachIndexed { i, s -> CatRow(s, ym, Budgets.pace(ym, today).takeIf { ym == now }, past, next, i < byCat.lastIndex) { editing = s.key } }
            }
        }
        if (without.isNotEmpty()) {
            T(if (byCat.isEmpty()) "Budgets by category" else "No budget yet", 13, 600, T635, modifier = Modifier.padding(horizontal = 24.dp))
            Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth()) {
                without.forEachIndexed { i, c -> Column(Modifier.fillMaxWidth().clickable { editing = c.key }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CatIcon(c.key, 40.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T(c.name, 16, 500); T(Money.whole(spent[c.key] ?: 0L) + " spent this month", 13, 400, C.t3) }
                        Box(Modifier.height(32.dp).clip(CircleShape).background(app.expenseslog.ui.l2.L2.grey).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T("+ Set", 13, 600, C.ink) }
                    }
                    if (i < without.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                } }
            }
        }
        val foot = when {
            past && overall != null -> "A finished month can’t be changed."
            past -> null
            next && overall != null -> "${full(ym)} starts at zero on the 1st. Tap a category to change its limit for ${full(ym)}."
            else -> null
        }
        if (foot != null) T(foot, 13, 400, C.t3, lh = 1.4f, modifier = Modifier.padding(horizontal = 24.dp))
    }
    if (forecast && overall != null && fc != null) ForecastSheet(overall, fc, txns, ym, today) { forecast = false }
    editing?.let { key ->
        val hintYm = if (next) now else ym
        val ctx = statuses.firstOrNull { it.key == key }
        SetBudgetSheet(key, ym, ctx?.budget, budgetHint(txns, hintYm, key, historyStart),
            if (key == BudgetEntity.OVERALL) spent.values.sum() else spent[key] ?: 0L,
            onSave = { b -> val old = ctx?.budget; vm.setBudget(b); if (old != null && old.key != b.key && old.onlyMonth != null) vm.removeBudget(old.key); editing = null },
            onRemove = { ctx?.budget?.let { vm.removeBudget(it.key) }; editing = null }, onClose = { editing = null })
    }
}

@Composable
private fun Arrow(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = on, onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, label, tint = if (on) C.ink else C.disabled, modifier = Modifier.size(22.dp)) }

@Composable
private fun OverallCard(s: BudgetStatus, fc: app.expenseslog.data.Forecast?, ym: YearMonth, today: LocalDate, txns: List<TransactionEntity>, nowStat: List<BudgetStatus>, past: Boolean, next: Boolean, onEdit: () -> Unit, onForecast: () -> Unit, onSame: (Boolean) -> Unit) {
    val len = ym.lengthOfMonth(); val now = !past && !next
    val days = if (now) len - today.dayOfMonth + 1 else 0
    val projected = fc?.projected ?: s.spentPaise
    val same = s.budget.onlyMonth == null
    val chip = when {
        past && s.over -> ChipData("Over budget", C.upBg, C.upFg)
        past -> ChipData("Under budget", C.downBg, C.downFg)
        next -> if (!same) ChipData("From ${full(ym.minusMonths(1))}", C.neutralBg, C.neutralFg) else null
        s.over -> ChipData("Over budget", C.upBg, C.upFg)
        s.percent >= 80 -> ChipData("Near the limit", C.soft, C.rust)
        else -> ChipData("On track", C.downBg, C.downFg)
    }
    val X = app.expenseslog.ui.l2.L2
    val st = when { past && s.over -> X.over; past -> X.track; next -> X.neutral; s.over -> X.over; s.percent >= 90 -> X.near; else -> X.track }
    val chipText = when { past && s.over -> "Over budget"; past -> "Under budget"; next -> null; s.over -> "Over budget"; s.percent >= 90 -> "Near budget"; else -> "On track" }
    Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(st.bg).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // P5: the chip sits on the label line; the amount takes the full card width and shrinks if it must.
        Column(Modifier.fillMaxWidth().clickable(enabled = !past, onClick = onEdit), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    T("Spent of " + Money.whole(s.budget.amountPaise), 15, 500, st.t2, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    // 21 Dec: an edit pencil right after the budget, on this month and next (not on past months).
                    if (!past) Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White).semantics { contentDescription = "Change the monthly budget" }, contentAlignment = Alignment.Center) {
                        Icon(app.expenseslog.ui.kit.L.Pencil, null, tint = X.t2, modifier = Modifier.size(13.dp))
                    }
                }
                if (chipText != null) Row(Modifier.height(28.dp).clip(CircleShape).background(Color.White).padding(start = 10.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(st.dot)); T(chipText, 13, 600, st.fg, maxLines = 1)
                }
            }
            Row(verticalAlignment = Alignment.Top) { T("₹", 26, 500, st.t2, modifier = Modifier.padding(top = 7.dp, end = 4.dp)); T(Money.group(Math.round(s.spentPaise / 100.0)), 52, 600, X.ink, ls = -0.045f, num = true, lh = 1f, minSize = 32) }
        }
        val dleft = if (now) len - today.dayOfMonth else 0
        androidx.compose.material3.Text(buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(color = X.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) { append(if (s.over) Money.whole(-s.leftPaise) + " over" else Money.whole(s.leftPaise) + " left") }
            append(when { past -> " · ${full(ym)} ended"; next -> " · starts 1 ${short(ym)}"; dleft == 0 -> " · last day"; else -> " · $dleft day" + (if (dleft == 1) "" else "s") + " to go" })
        }, color = st.t2, style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = 14.sp, fontFeatureSettings = app.expenseslog.ui.theme.TNUM))
        Column {
            Bar(s.percent / 100f, st.dot, null, 10)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) { T("1 " + short(ym), 12, 400, st.t2); T("$len " + short(ym), 12, 400, st.t2) }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                past -> {
                    GreyTile(if (s.over) Money.whole(-s.leftPaise) + " over" else Money.whole(s.leftPaise) + " under", "Month ended", "${s.percent}% of the budget used", if (s.over) X.over.fg else X.ink, Modifier.weight(1f))
                    GreyTile(Money.whole(s.spentPaise / len), "Average a day", "over $len days", X.ink, Modifier.weight(1f))
                }
                next -> {
                    GreyTile(Money.whole(s.budget.amountPaise), "To spend", "about " + Money.whole(s.budget.amountPaise / len) + " a day", X.ink, Modifier.weight(1f))
                    val prev = nowStat.firstOrNull { it.isOverall }?.spentPaise ?: Budgets.spentByCategory(txns, ym.minusMonths(1)).values.sum()
                    GreyTile(Money.whole(prev) + " so far", "Last month", full(ym.minusMonths(1)), X.ink, Modifier.weight(1f))
                }
                else -> {
                    val d = projected - s.budget.amountPaise
                    GreyTile(Money.whole(projected), "Projected month ›", (if (fc?.early == true) "Early estimate, " else "") + Money.whole(kotlin.math.abs(d)) + (if (d > 0) " over" else " under") + " at this pace", if (d > 0) X.over.fg else X.ink, Modifier.weight(1f).clickable(onClick = onForecast))
                    GreyTile(if (s.over) "₹0" else Money.whole(s.leftPaise / days.coerceAtLeast(1)), "Per day left", if (days <= 1) "for today" else "for the $days days left", X.ink, Modifier.weight(1f))
                }
            }
        }
    }
    if (!past) Row(Modifier.padding(horizontal = 22.dp).fillMaxWidth().clickable { onSame(!same) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T("Same budget every month", 15, 600, X.ink)
            T("The budget and category limits carry over each month.", 13, 400, X.t2, lh = 1.4f)
        }
        CSwitch(same, onSame)
    }
}

@Composable
private fun GreyTile(value: String, k: String, sub: String, color: Color, modifier: Modifier) =
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        T(k, 13, 400, app.expenseslog.ui.l2.L2.t2); T(value, 18, 600, color, num = true, maxLines = 1); T(sub, 12, 400, app.expenseslog.ui.l2.L2.t2, lh = 1.35f)
    }

/** 9.1b BUG-013: next month with Same budget every month off. One card, no category limits under it. */
@Composable
private fun CarryCard(ym: YearMonth, now: YearMonth, s: List<BudgetStatus>, onUse: () -> Unit, onEvery: () -> Unit, onNew: () -> Unit) {
    val o = s.firstOrNull { it.isOverall }
    val X = app.expenseslog.ui.l2.L2
    val dayName = ym.atDay(1).dayOfWeek.getDisplayName(JText.SHORT, Locale.ENGLISH)
    Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(X.grey).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.l2.L2I.cal, null, tint = X.ink, modifier = Modifier.size(20.dp)) }
        T("No budget for ${full(ym)} yet", 22, 600, X.ink, ls = -0.02f)
        T("Same budget every month is off, so ${full(ym)} starts empty. It begins on $dayName 1 ${short(ym)}.", 15, 400, X.t2, lh = 1.5f, modifier = Modifier.offset(y = (-6).dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).clickable(onClick = onNew).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            T("${full(now)}’s budget", 13, 400, X.t3)
            if (o != null) T(Money.whole(o.budget.amountPaise) + " a month", 20, 600, X.ink, num = true)
            val cats = s.filter { !it.isOverall }
            if (cats.isNotEmpty()) T(cats.joinToString(" · ") { Catalog.categoryName(it.key) + " " + Money.whole(it.budget.amountPaise) }, 13, 400, X.t2, lh = 1.5f)
          }
          Box(Modifier.size(32.dp).clip(CircleShape).background(X.grey).semantics { contentDescription = "Change the budget" }, contentAlignment = Alignment.Center) {
              Icon(app.expenseslog.ui.kit.L.Pencil, null, tint = X.t2, modifier = Modifier.size(14.dp))
          }
        }
        Row(Modifier.fillMaxWidth().clickable(onClick = onEvery).padding(2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T("Every month", 15, 600, X.ink); T("Turns Same budget every month back on", 13, 400, X.t2) }
            CSwitch(false) { onEvery() }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            app.expenseslog.ui.l2.L2Button(if (o != null) "Use ${Money.whole(o.budget.amountPaise)} for ${full(ym)}" else "Use ${full(now)}’s budget", onClick = onUse)
            Box(Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).clickable(onClick = onNew), contentAlignment = Alignment.Center) { T("Set a new budget", 16, 600, X.ink) }
        }
    }
}

@Composable
private fun CatRow(s: BudgetStatus, ym: YearMonth, pace: Float?, past: Boolean, next: Boolean, divider: Boolean, onClick: () -> Unit) {
    val X = app.expenseslog.ui.l2.L2
    val state = when { next -> null; s.over -> "Over" to X.over; s.percent >= 90 || (pace != null && fast(s)) -> "A bit fast" to X.near; else -> "On track" to X.track }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(app.expenseslog.ui.kit.catSoft(s.key)), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.kit.iconVector(Catalog.icon(s.key)), null, tint = app.expenseslog.ui.kit.catInk(s.key), modifier = Modifier.size(18.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    T(Catalog.categoryName(s.key), 16, 600, X.ink)
                    T(when { next -> Money.whole(s.budget.amountPaise); s.over -> Money.whole(-s.leftPaise) + " over"; past -> Money.whole(s.leftPaise) + " under"; else -> Money.whole(s.leftPaise) + " left" }, 15, 600,
                        when { s.over -> X.over.fg; state?.second == X.near -> X.near.fg; else -> X.ink }, num = true)
                }
                Bar(if (next) 0f else s.percent / 100f, barColor(s), null, 6)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    T(if (next) "Limit for ${full(ym)}" else Money.whole(s.spentPaise) + " of " + Money.whole(s.budget.amountPaise), 13, 400, X.t3, num = true, modifier = Modifier.weight(1f))
                    if (state != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(state.second.dot)); T(state.first, 12, 500, state.second.fg)
                    }
                }
            }
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(X.line))
    }
}

/** 9.3 / 9.4: one sheet for the month and for a category. The amount opens a keypad with the value already in place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetBudgetSheet(key: String, ym: YearMonth, existing: BudgetEntity?, hint: String?, spentNowPaise: Long, onSave: (BudgetEntity) -> Unit, onRemove: () -> Unit, onClose: () -> Unit) {
    val overall = key == BudgetEntity.OVERALL
    val month = full(ym)
    val stepBtn = if (overall) 1_000L else 500L
    val tick = if (overall) 500L else 100L
    val max = if (overall) 1_000_000L else 200_000L
    var rupees by remember { mutableStateOf(existing?.amountPaise?.div(100) ?: if (overall) 45_000L else 5_000L) }
    var repeat by remember { mutableStateOf(existing?.onlyMonth == null) }
    var warn by remember { mutableStateOf(existing?.warnAt80 ?: true) }
    var pct by remember { mutableStateOf(existing?.warnPercent ?: 80) }
    var typing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    fun set(v: Long) { rupees = v.coerceIn(0, max) }
    val shown = if (typing) draft.toLongOrNull() ?: 0 else rupees
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (overall) IconDisc(L.Wallet, C.soft, C.rust, 40, 20) else CatIcon(key, 40.dp)
            Column {
                T(if (overall) "Monthly budget" else Catalog.categoryName(key) + " budget", 20, 600, ls = -0.02f)
                T(if (overall) "For everything you spend in $month" else if (repeat) "For $month and every month after" else "For $month only", 14, 400, T635)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Round(L.Minus, "₹$stepBtn less") { set(rupees - stepBtn) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Row(Modifier.clip(RoundedCornerShape(16.dp)).background(if (typing) C.soft else Color.Transparent).clickable { typing = true; draft = rupees.toString() }.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.Bottom) {
                    T("₹", 26, 500, T635, modifier = Modifier.padding(bottom = 6.dp, end = 4.dp))
                    T(Money.group(shown), 48, 600, ls = -0.03f, num = true)
                    if (typing) Box(Modifier.padding(start = 2.dp, bottom = 8.dp).width(2.dp).height(38.dp).background(C.orange))
                }
            }
            Round(L.Add, "₹$stepBtn more") { set(rupees + stepBtn) }
        }
        Ruler(rupees, tick, max) { set(it) }
        val left = shown * 100 - spentNowPaise
        T("About " + Money.whole(shown * 100 / ym.lengthOfMonth()) + " a day · " + if (left >= 0) Money.whole(left) + " left for $month" else Money.whole(-left) + " over in $month", 14, 400, if (left >= 0) T635 else C.upFg, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (hint != null) Text(boldAmounts(hint), Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.line2).padding(horizontal = 14.dp, vertical = 12.dp), style = TextStyle(fontFamily = Geist, fontSize = 13.sp, lineHeight = 18.sp, color = T635))
        if (typing) {
            val w = LocalConfiguration.current.screenWidthDp.dp
            Column(Modifier.requiredWidth(w).background(Color(0xFFE5DED7)).padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    T(if (overall) "Type the monthly budget" else "Type the ${Catalog.categoryName(key)} limit", 14, 400, T635)
                    Box(Modifier.height(36.dp).clip(CircleShape).background(C.ink).clickable { draft.toLongOrNull()?.let { set(it) }; typing = false }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { T("Done", 14, 600, C.white) }
                }
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("del", "0", "ok")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { k ->
                        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp)).background(if (k.length > 1) Color.Transparent else C.white).clickable {
                            when (k) { "del" -> draft = draft.dropLast(1); "ok" -> { draft.toLongOrNull()?.let { set(it) }; typing = false }; else -> if (draft.length < 7) draft = (if (draft == "0") "" else draft) + k }
                        }, contentAlignment = Alignment.Center) {
                            when (k) { "del" -> Icon(L.Backspace, "Delete", tint = C.ink, modifier = Modifier.size(22.dp)); "ok" -> Icon(L.Check, "Set amount", tint = C.ink, modifier = Modifier.size(22.dp)); else -> T(k, 22, 500) }
                        }
                    } }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF7F5F2)).padding(horizontal = 16.dp)) {
                OptionRow(L.Repeat, "Same budget every month", if (repeat) "On. It starts again on the 1st until you change it" else "Off. Next month you choose: use this one or set a new one", repeat) { repeat = it }
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                OptionRow(L.NotificationsNone, "Warn me at $pct%", "When " + (if (overall) "spending" else Catalog.categoryName(key)) + " reaches " + Money.whole(rupees * pct), warn) { warn = it }
                if (warn) Row(Modifier.padding(start = 52.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(70, 80, 90).forEach { v ->
                    val on = v == pct
                    Box(Modifier.height(36.dp).clip(CircleShape).background(if (on) C.ink else C.white).clickable { pct = v }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { T("$v%", 14, 600, if (on) C.white else C.ink) }
                } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existing != null) Box(Modifier.weight(1f).height(54.dp).clip(CircleShape).background(C.line2).clickable(onClick = onRemove), contentAlignment = Alignment.Center) { T("Remove", 16, 600) }
                Box(Modifier.weight(1f).height(54.dp).clip(CircleShape).background(if (rupees > 0) C.ink else C.disabled).clickable(enabled = rupees > 0) {
                    onSave(BudgetEntity(if (repeat) key else BudgetEntity.monthKey(key, ym.toString()), rupees * 100, warn, existing?.alertOver ?: true, if (repeat) null else ym.toString(), pct))
                }, contentAlignment = Alignment.Center) { T("Save budget", 16, 600, C.white) }
            }
        }
    } } }
}

private fun boldAmounts(s: String) = buildAnnotatedString {
    var at = 0
    Regex("""₹[\d,]+""").findAll(s).forEach { m -> append(s.substring(at, m.range.first)); withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = C.ink)) { append(m.value) }; at = m.range.last + 1 }
    append(s.substring(at))
}

@Composable
private fun Round(icon: ImageVector, label: String, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).clip(CircleShape).background(C.line2).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, label, tint = C.ink, modifier = Modifier.size(20.dp)) }

/** Ticks every [tick] rupees (a tall one every 5), fading to the edges; drag to move, the orange line is the value. */
@Composable
private fun Ruler(value: Long, tick: Long, max: Long, onChange: (Long) -> Unit) {
    val gapPx = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() }
    var drag by remember { mutableStateOf(0f) }
    val cur by androidx.compose.runtime.rememberUpdatedState(value)
    Canvas(
        Modifier.fillMaxWidth().height(48.dp).draggable(
            orientation = Orientation.Horizontal,
            onDragStopped = { drag = 0f },
            state = rememberDraggableState { dx ->
                drag -= dx
                val steps = (drag / gapPx).toInt()
                if (steps != 0) { drag -= steps * gapPx; onChange((cur / tick + steps) * tick) }
            },
        )
    ) {
        val mid = size.width / 2
        val base = value / tick
        for (i in -18..18) {
            val idx = base + i
            if (idx < 0 || idx * tick > max) continue
            val major = idx % 5 == 0L
            val fade = maxOf(0.15f, 1f - kotlin.math.abs(i) / 19f)
            val h = (if (major) 30 else 14).dp.toPx()
            val x = mid + i * gapPx
            drawLine(C.ink.copy(alpha = fade * if (major) 0.9f else 0.55f), androidx.compose.ui.geometry.Offset(x, size.height / 2 - h / 2),
                androidx.compose.ui.geometry.Offset(x, size.height / 2 + h / 2), strokeWidth = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        drawLine(C.ink, androidx.compose.ui.geometry.Offset(mid, 4.dp.toPx()), androidx.compose.ui.geometry.Offset(mid, size.height - 4.dp.toPx()),
            strokeWidth = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}


@Composable
private fun OptionRow(icon: ImageVector, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconDisc(icon, C.line2, C.rust, 40, 20, 12)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T(title, 15, 600); T(sub, 13, 400, T635) }
        CSwitch(checked, onChange)
    }
}

/** "You spent ₹39,800 in September and ₹44,100 in August." for the month; a 3-month average for a category. */
fun budgetHint(txns: List<TransactionEntity>, ym: YearMonth, key: String, historyStart: LocalDate?): String? {
    if (key == BudgetEntity.OVERALL) {
        val months = listOf(ym.minusMonths(1), ym.minusMonths(2)).filter { historyStart == null || !it.atEndOfMonth().isBefore(historyStart) }
        val sums = months.map { it to Budgets.spentByCategory(txns, it).values.sum() }.filter { it.second > 0 }
        if (sums.isEmpty()) return null
        return "You spent " + sums.joinToString(" and ") { (m, v) -> Money.whole(v) + " in " + m.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) } + "."
    }
    val avg = Budgets.threeMonthAverage(txns, ym, key, historyStart) ?: return null
    return "You spent " + Money.whole(avg) + " a month on " + Catalog.categoryName(key) + " over the last 3 months."
}

/** 9.2 Budget forecast, with the row 14 opening animation (about 1.5 s). */
@Composable
private fun ForecastSheet(s: BudgetStatus, fc: app.expenseslog.data.Forecast, txns: List<TransactionEntity>, ym: YearMonth, today: LocalDate, onClose: () -> Unit) {
    var how by remember { mutableStateOf(false) }
    val days = ym.lengthOfMonth()
    val upto = if (YearMonth.from(today) == ym) today.dayOfMonth else days
    val byDay = remember(txns, ym) { txns.filter { Ledger.isSpend(it) && YearMonth.from(Ledger.day(it)) == ym }.groupBy { Ledger.day(it).dayOfMonth }.mapValues { (_, v) -> v.sumOf { it.amountPaise } } }
    val cum = (1..upto).runningFold(0L) { acc, d -> acc + (byDay[d] ?: 0L) }.drop(1)
    val spent = cum.lastOrNull() ?: 0L
    val projected = fc.projected
    val budget = s.budget.amountPaise
    val prev = ym.minusMonths(1)
    val prevByNow = txns.filter { Ledger.isSpend(it) && YearMonth.from(Ledger.day(it)) == prev && Ledger.day(it).dayOfMonth <= upto }.sumOf { it.amountPaise }
    val daysLeft = (days - upto).coerceAtLeast(0)
    val ctx = LocalContext.current
    val off = remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val clock = remember { Animatable(if (off) 1600f else 0f) }
    LaunchedEffect(Unit) { if (!off) clock.animateTo(1600f, tween(1600, easing = LinearEasing)) }
    val scope = rememberCoroutineScope()
    fun ease(start: Int, dur: Int): Float { val x = ((clock.value - start) / dur).coerceIn(0f, 1f); val y = 1f - x; return 1f - y * y * y }
    fun Modifier.rise(i: Int) = graphicsLayer { val p = ease(300 + 70 * i, 460); alpha = p; translationY = (1f - p) * 18.dp.toPx() }
    fun n(v: Long, p: Float) = (v * p).toLong()
    KSheet(onClose) { CanvasSized { Column(Modifier.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { scope.launch { clock.snapTo(1600f) } }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 9.2: the title names the day; (i) opens How the forecast works (9.2c).
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            T(full(ym) + " forecast · $upto of $days days", 17, 600, maxLines = 1, minSize = 13, modifier = Modifier.weight(1f, fill = false))
            Box(Modifier.size(36.dp).clip(CircleShape).clickable { how = true }.semantics { contentDescription = "How the forecast works" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(20.dp).border(1.5.dp, C.t3, CircleShape), contentAlignment = Alignment.Center) { T("i", 12, 700, C.t3) } }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(44.dp).clip(CircleShape).background(app.expenseslog.ui.l2.L2.grey).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.l2.L2I.close, "Close", tint = C.ink, modifier = Modifier.size(18.dp)) }
        }
        val c1 = ease(300, 1100)
        Column(Modifier.fillMaxWidth().rise(0), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            T(Money.whole(n(projected, c1)), 46, 600, ls = -0.03f, num = true, minSize = 26)
            if (fc.early) Box(Modifier.height(26.dp).clip(CircleShape).background(app.expenseslog.ui.l2.L2.grey).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { T("Early estimate", 12, 600, C.ink) }
            val vs = if (prevByNow > 0) spent - prevByNow else null
            T("At this pace ${full(ym)} ends about " + Money.whole(n(kotlin.math.abs(budget - projected), c1)) + (if (projected <= budget) " under" else " over") + " your " + Money.whole(budget) + " budget." +
                (if (vs != null && vs != 0L) " That’s " + Money.whole(kotlin.math.abs(vs)) + (if (vs < 0) " less" else " more") + " than ${full(prev)} by this day." else ""), 14, 400, C.ink, align = TextAlign.Center, lh = 1.4f, modifier = Modifier.padding(horizontal = 16.dp))
            T(forecastBasis(fc, upto), 13, 400, T635, align = TextAlign.Center, lh = 1.4f, modifier = Modifier.padding(horizontal = 16.dp))
        }
        val top = maxOf(budget, projected, 1L) * 1.08f
        Canvas(Modifier.fillMaxWidth().height(150.dp).rise(1)) {
            val w = size.width; val h = size.height
            fun x(d: Int) = (d - 1).toFloat() / (days - 1).coerceAtLeast(1) * w
            fun y(v: Long) = h - v / top * h
            val by = y(budget)
            drawLine(Color(0xFFC5CAD3), Offset(0f, by), Offset(w, by), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            if (cum.isNotEmpty()) {
                val line = Path().apply { cum.forEachIndexed { i, v -> if (i == 0) moveTo(x(1), y(v)) else lineTo(x(i + 1), y(v)) } }
                val fill = Path().apply { addPath(line); lineTo(x(cum.size), h); lineTo(x(1), h); close() }
                val draw = ((clock.value - 550f) / 900f).coerceIn(0f, 1f)
                drawPath(fill, C.ink.copy(alpha = .06f * ease(1100, 400)))
                clipRect(right = x(cum.size) * draw + 4.dp.toPx()) { drawPath(line, C.ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
                val f = ease(1400, 200)
                drawLine(C.ink.copy(alpha = .7f * f), Offset(x(cum.size), y(spent)), Offset(w, y(projected)), 2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())))
                drawCircle(Color.White.copy(alpha = f), 5.dp.toPx() * f, Offset(x(cum.size), y(spent)))
                drawCircle(C.orange.copy(alpha = f), 3.5.dp.toPx() * f, Offset(x(cum.size), y(spent)))
            }
        }
        Row(Modifier.fillMaxWidth().rise(2), horizontalArrangement = Arrangement.SpaceBetween) { T("1 " + short(ym), 11, 500, C.t3); T("15", 11, 500, C.t3); T("$days " + short(ym), 11, 500, C.t3) }
        Row(Modifier.fillMaxWidth().rise(3), horizontalArrangement = Arrangement.SpaceBetween) { Legend(C.ink, "Spent"); Legend(C.ink.copy(alpha = .7f), "Forecast · " + Money.whole(projected)); Legend(Color(0xFFC5CAD3), "Budget · " + Money.whole(budget)) }
        val c2 = ease(580, 1000)
        Column(Modifier.rise(4), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { FTile("Spent so far", n(spent, c2), Modifier.weight(1f)); FTile("Daily average", n(if (upto > 0) spent / upto else 0, c2), Modifier.weight(1f)) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { FTile("Left to spend", n((budget - spent).coerceAtLeast(0), c2), Modifier.weight(1f)); FTile("Per day left", n(if (daysLeft > 0) ((budget - spent) / daysLeft).coerceAtLeast(0) else 0, c2), Modifier.weight(1f)) }
        }
    } } }
    if (how) ForecastHowSheet(fc, ym, upto) { how = false }
}

@Composable
private fun Legend(c: Color, label: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.width(16.dp).height(2.5.dp).background(c)); T(label, 12, 400, T635, num = true, minSize = 9) }

@Composable
private fun FTile(k: String, v: Long, modifier: Modifier) =
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFFF7F5F2)).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { T(k, 13, 400, T635); T(Money.whole(v), 22, 600, num = true) }

private fun ordinal(n: Int) = "$n" + if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
private fun monthList(ms: List<YearMonth>): String { val n = ms.map { full(it) }; return if (n.size <= 1) n.joinToString() else n.dropLast(1).joinToString(", ") + " and " + n.last() }

/** The one line under the forecast that says what it is based on. */
private fun forecastBasis(fc: app.expenseslog.data.Forecast, upto: Int): String = when {
    fc.early -> "Early estimate: there’s no full month of history yet, so big one-off spends count once and only everyday spending is projected."
    fc.months.size == 1 -> "Based on how much of ${full(fc.months[0])} you had spent by the ${ordinal(upto)}."
    else -> "Based on how much of the month you usually spend by the ${ordinal(upto)}, from ${full(fc.months.first())} to ${full(fc.months.last())}."
}

/** 9.2c How the forecast works: the usual share by this day, what it means for this month, and the early-months rule. */
@Composable
private fun ForecastHowSheet(fc: app.expenseslog.data.Forecast, ym: YearMonth, upto: Int, onClose: () -> Unit) {
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        app.expenseslog.ui.l2.L2SheetHead("How the forecast works", null, onClose)
        if (fc.share != null && fc.months.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(app.expenseslog.ui.l2.L2.grey).padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            T("By the ${ordinal(upto)} you usually have spent", 14, 400, app.expenseslog.ui.l2.L2.t2)
            T("${Math.round(fc.share * 100)}% of your month", 28, 600, C.ink, ls = -0.02f, num = true)
            T("from " + monthList(fc.months), 13, 400, app.expenseslog.ui.l2.L2.t2)
        }
        if (fc.share != null) BoldTail("You’ve spent ${Money.whole(fc.spent)} so far. If ${full(ym)} goes like your usual months, it ends near ", Money.whole(fc.projected), ".")
        BoldTail("In your first months there’s no history yet. Then rent, EMIs and other big one-off spends are counted once, only your everyday spending is projected, and the forecast is marked ", "Early estimate", ". It gets accurate after about 3 months.")
        app.expenseslog.ui.l2.L2Button("Got it", onClick = onClose)
    } } }
}

@Composable
private fun BoldTail(a: String, b: String, c: String) = androidx.compose.material3.Text(buildAnnotatedString {
    append(a); withStyle(androidx.compose.ui.text.SpanStyle(color = C.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) { append(b) }; append(c)
}, color = app.expenseslog.ui.l2.L2.t2, style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = 15.sp, lineHeight = 22.sp, fontFeatureSettings = app.expenseslog.ui.theme.TNUM))
