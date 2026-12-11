package app.expenseslog.ui.home

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.data.BudgetEntity
import app.expenseslog.data.Budgets
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnStatus
import app.expenseslog.data.TxnType
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.l2.L2RoundButton
import app.expenseslog.ui.l2.searchShared
import app.expenseslog.ui.l2.animationsOff
import app.expenseslog.ui.theme.Geist
import app.expenseslog.ui.theme.TNUM
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

private val longDate = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private val dayHead = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH)
private fun monthName(ym: YearMonth) = ym.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH)

/**
 * Home in the L2 language (flow 4): month header with search and the bell, one tinted card for the month
 * (green on track or without a budget, amber from 90% of it, red over it) with day bars, the
 * budget bar (F6), then Today and every earlier day of the month, ending on the stack
 * of month receipts (4.11). Spends to check are the bell's badge. 4.6 is the SMS first day, 4.9 the manual one, 4.10 the loading shimmer.
 */
@Composable
fun HomeScreen(
    txns: List<TransactionEntity>, pending: List<TransactionEntity>, today: LocalDate, ready: Boolean, manual: Boolean, budgets: List<BudgetEntity>,
    onOpenTxn: (Long) -> Unit, onSearch: () -> Unit, onToCheck: () -> Unit, onAdd: () -> Unit, onMonth: (YearMonth) -> Unit, onBudgets: () -> Unit, onSetBudget: () -> Unit, importDone: Boolean,
) = CanvasSized {
    val ym = YearMonth.from(today)
    val listed = remember(txns) { txns.filter { Ledger.isListed(it) } }
    val noHistory = listed.isEmpty()
    val toCheck = if (manual) emptyList() else pending
    val intro = rememberIntroClock(ready)

    Box(Modifier.fillMaxSize().background(Color.White).introSkip(intro)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)) {
            // P6: every block rises in order from the top, 70 ms apart, moving up 18 dp as it fades in.
            Box(Modifier.introRise(intro, 0)) { Header(monthName(ym), today.format(longDate), toCheck.size, onSearch, onToCheck) }
            when {
                !ready -> Loading()
                else -> MonthHome(txns, listed, toCheck, today, ym, manual, budgets, intro, noHistory && !manual && importDone, onOpenTxn, onAdd, onMonth, onBudgets, onSetBudget)
            }
            if (!ready || listed.isEmpty() || !endsOnStack(listed, ym)) Spacer(Modifier.navigationBarsPadding().height(118.dp))
        }
    }
}

// ------------------------------------------------------------------ header

@Composable
private fun Header(title: String, date: String, count: Int, onSearch: () -> Unit, onBell: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { T(title, 30, 600, L2.ink, ls = -0.03f, lh = 1.1f); T(date, 14, 400, L2.t3) }
        Box(Modifier.searchShared()) { L2RoundButton(L2I.search, "Search your spends", onClick = onSearch) }
        Box(Modifier.size(44.dp)) {
            L2RoundButton(L2I.bell, if (count > 0) "Notifications, $count spends to check" else "Notifications, nothing new", onClick = onBell)
            if (count > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = (-2).dp, y = 4.dp).shadow(0.dp, CircleShape).clip(CircleShape).background(Color.White).padding(2.dp)) {
                Box(Modifier.defaultMinSize(18.dp, 18.dp).clip(CircleShape).background(L2.orange).padding(horizontal = if (count > 9) 5.dp else 0.dp), contentAlignment = Alignment.Center) { T("$count", 11, 700, Color.White) }
            }
        }
    }
}

// ------------------------------------------------------------------ the month

@Composable
private fun MonthHome(
    txns: List<TransactionEntity>, listed: List<TransactionEntity>, toCheck: List<TransactionEntity>, today: LocalDate, ym: YearMonth, manual: Boolean,
    budgets: List<BudgetEntity>, intro: IntroClock, nothingFound: Boolean, onOpenTxn: (Long) -> Unit, onAdd: () -> Unit, onMonth: (YearMonth) -> Unit, onBudgets: () -> Unit, onSetBudget: () -> Unit,
) {
    val first = ym.atDay(1)
    val monthSpent = remember(txns, today) { Ledger.spentBetween(txns, first, today) }
    val overall = remember(budgets, txns, ym) { Budgets.statuses(budgets, txns, ym).firstOrNull { it.isOverall } }
    val todayRows = remember(listed, today) { listed.filter { Ledger.day(it) == today }.sortedByDescending { it.occurredAt } }
    val todaySpent = todayRows.filter { Ledger.isSpend(it) }.sumOf { it.amountPaise }
    val daily = remember(txns, ym) { (1..ym.lengthOfMonth()).map { d -> val day = ym.atDay(d); if (day.isAfter(today)) -1L else Ledger.spentOn(txns, day) } }
    val daysLeft = ym.lengthOfMonth() - today.dayOfMonth
    val firstDayHere = remember(listed) { listed.minOfOrNull { Ledger.day(it) } }
    val dayOne = monthSpent == 0L && (firstDayHere == null || firstDayHere == today)

    val budgetPaise = overall?.budget?.amountPaise
    val over = overall != null && monthSpent > budgetPaise!!
    val near = overall != null && !over && monthSpent * 100 >= budgetPaise!! * 90
    val st = when { nothingFound -> L2.neutral; over -> L2.over; near -> L2.near; else -> L2.track }
    val line = when (st) { L2.neutral -> L2.line2; L2.over -> Color(0x297A3A33); L2.near -> Color(0x296B5418); else -> Color(0x240E6A33) }
    val chip = when { overall == null -> null; over -> "Over budget"; near -> "Near budget"; else -> "On track" }
    val prev = ym.minusMonths(1)
    val hasPrev = remember(listed) { listed.any { YearMonth.from(Ledger.day(it)) == prev } }

    // ---- the card (F6): the total and its state, the budget bar, then the days. Nothing else.
    Column(Modifier.introRise(intro, 1).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(st.bg).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // P5: the pill sits on the label line, so the amount gets the card's full width.
            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Spent so far", 15, 500, st.t2, modifier = Modifier.weight(1f))
                if (chip != null) StatePill(chip, st, onBudgets)
            }
            BigRupees(scaled(monthSpent, intro.month), st.t2, Money.whole(monthSpent))
        }
        if (nothingFound) Bold("Day 1.", " No bank SMS found from the last 6 months.", st.t2)
        else if (overall != null) {
            val left = budgetPaise!! - monthSpent
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val part = if (over) 1f else if (budgetPaise > 0) (monthSpent.toDouble() / budgetPaise).toFloat() else 0f
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(0x1A14171C))) {
                    val f = (part * intro.bar).coerceIn(0f, 1f)
                    if (f > 0f) Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(CircleShape).background(when { over -> Color(0xFFDC3B2F); near -> Color(0xFFC48A00); else -> Color(0xFF5E9C74) }))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val shown = Money.whole(scaled(kotlin.math.abs(left), intro.month))
                    androidx.compose.material3.Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = L2.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)) { append(shown + if (over) " over" else " left") }
                        append((if (over) " " else " of ") + Money.whole(budgetPaise))
                    }, Modifier.weight(1f).alignByBaseline(), color = st.t2, maxLines = 1, style = androidx.compose.ui.text.TextStyle(fontFamily = Geist, fontSize = 13.sp, fontFeatureSettings = TNUM))
                    T(when (daysLeft) { 0 -> "Last day"; 1 -> "1 day to go"; else -> "$daysLeft days to go" }, 13, 400, st.t2, maxLines = 1, modifier = Modifier.alignByBaseline())
                }
            }
        } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Bold(if (dayOne) "Day 1. " else "", "Add a budget to see how much is left each month.", st.t2, Modifier.weight(1f))
            Row(Modifier.height(44.dp).clip(CircleShape).background(Color.White).clickable(onClick = onSetBudget).semantics { contentDescription = "Add a budget" }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(L2I.plus, null, tint = L2.ink, modifier = Modifier.size(16.dp)); T("Budget", 15, 600, L2.ink)
            }
        }
        DayBars(daily, today.dayOfMonth - 1, st, line, intro, first, ym) { onMonth(ym) }
    }

    // ---- Today
    Column(Modifier.introRise(intro, 4)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                T("Today", 20, 600, L2.ink, ls = -0.02f, modifier = Modifier.weight(1f)); T(Money.whole(scaled(todaySpent, intro.rows)), 20, 600, L2.ink, ls = -0.02f, num = true)
            }
            val n = todayRows.count { Ledger.isSpend(it) }
            T(if (todayRows.isEmpty()) "Nothing yet" else if (n == 0) "No spends" else "$n " + if (n == 1) "spend" else "spends", 13, 400, L2.t2)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
        if (todayRows.isEmpty()) {
            Spacer(Modifier.height(22.dp))
            when {
                today.dayOfMonth == 1 && hasPrev -> {
                    val pb = Budgets.statuses(budgets, txns, prev).firstOrNull { it.isOverall }
                    val prevSpent = Ledger.spentBetween(txns, prev.atDay(1), prev.atEndOfMonth())
                    EmptyCard(L2I.cal, "A fresh month", "${monthName(ym)} starts at zero. ${monthName(prev)} ended at ${Money.whole(prevSpent)}" + (if (pb != null) ", ${pb.percent}% of its ${Money.whole(pb.budget.amountPaise)} budget." else "."),
                        "See ${monthName(prev)} in Spending", null) { onMonth(prev) }
                }
                listed.isEmpty() && !manual -> { EmptyCard(L2I.msg, "Your first spend will land here", "Pay by UPI or card as usual. When your bank sends the SMS, Kharcha asks you to approve it.", "Add a cash spend", L2I.plus, onAdd); GhostRows() }
                manual && dayOne -> { EmptyCard(L2I.plus, "Add your first spend", "Chai, an auto, groceries: type the amount and pick a category. About five seconds.", "Add a spend", L2I.plus, onAdd); GhostRows() }
                manual -> EmptyCard(L2I.plus, "Nothing added today", "Spent on chai, an auto or groceries? It takes about five seconds.", "Add a spend", L2I.plus, onAdd)
                else -> EmptyCard(L2I.cash, "No spends today", "No bank SMS for a payment since midnight. Paid cash somewhere?", "Add a cash spend", L2I.plus, onAdd)
            }
        } else todayRows.forEachIndexed { i, t -> TxRow(t, i > 0, intro.rows) { onOpenTxn(t.id) } }
    }

    // ---- earlier days this month
    val earlier = remember(listed, today) { listed.filter { val d = Ledger.day(it); d.isBefore(today) && !d.isBefore(first) }.groupBy { Ledger.day(it) }.toSortedMap(compareByDescending { it }) }
    var block = 5
    earlier.forEach { (d, rows) ->
        val myBlock = block++
        Column(Modifier.introRise(intro, myBlock)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                T(if (d == today.minusDays(1)) "Yesterday" else d.format(dayHead), 15, 600, L2.ink, modifier = Modifier.weight(1f))
                val s = rows.filter { Ledger.isSpend(it) }.sumOf { it.amountPaise }
                T(if (s > 0) Money.whole(s) + " spent" else "Nothing spent", 13, 400, L2.t3)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
            rows.sortedByDescending { it.occurredAt }.forEachIndexed { i, t -> TxRow(t, i > 0) { onOpenTxn(t.id) } }
        }
    }

    // ---- 4.11 end of Home: the months before, filed underneath
    val before = remember(listed, ym) { (1..3).map { ym.minusMonths(it.toLong()) }.filter { m -> listed.any { YearMonth.from(Ledger.day(it)) == m } } }
    if (before.isNotEmpty()) Box(Modifier.introRise(intro, block)) { MonthStack(first, before, txns, budgets) { onMonth(before.first()) } }
}

/** Counting-up amounts in Double, so big totals (₹9,99,99,999) land exactly; Float loses the last digits. */
private fun scaled(paise: Long, f: Float): Long = if (f >= 1f) paise else (paise * f.toDouble()).toLong()

private fun endsOnStack(listed: List<TransactionEntity>, ym: YearMonth) = (1..3).any { m -> listed.any { YearMonth.from(Ledger.day(it)) == ym.minusMonths(m.toLong()) } }

/** Lets the receipt stack run edge to edge past the page's 22dp side padding. */
private fun Modifier.bleed(side: androidx.compose.ui.unit.Dp) = layout { m, c ->
    val extra = (side * 2).roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
}

@Composable
private fun Bold(bold: String, rest: String, color: Color, modifier: Modifier = Modifier, size: Int = 14) =
    androidx.compose.material3.Text(buildAnnotatedString { withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.SemiBold)) { append(bold) }; append(rest) },
        modifier, color = color, style = androidx.compose.ui.text.TextStyle(fontFamily = Geist, fontSize = size.sp, lineHeight = (size * 1.45f).sp, fontFeatureSettings = TNUM))

/** ₹ 26/500 in the card's grey, then the amount at 52/600 (E12). */
@Composable
private fun BigRupees(paise: Long, rupeeColor: Color, label: String) {
    Row(Modifier.semantics { contentDescription = label }, verticalAlignment = Alignment.Top) {
        T("₹", 26, 500, rupeeColor, modifier = Modifier.padding(top = 7.dp, end = 4.dp))
        T(Money.group(Math.round(paise / 100.0)), 52, 600, L2.ink, ls = -0.045f, num = true, lh = 1.0f)
    }
}

/** F6: the budget state as a white pill with a chevron; opens Budgets. */
@Composable
private fun StatePill(text: String, st: L2.State, onClick: () -> Unit) =
    Row(Modifier.height(32.dp).clip(CircleShape).background(Color.White).clickable(onClick = onClick).semantics { contentDescription = "$text. Opens Budgets." }.padding(start = 10.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(st.dot)); T(text, 13, 600, st.fg, maxLines = 1)
        Icon(L2I.chev, null, tint = st.fg, modifier = Modifier.size(14.dp))
    }

/**
 * One bar a day: past days grey, today orange, days still to come as white stubs, with the daily average
 * so far dashed across. Bars rise left to right on open (kh-rise). Opens Spending.
 */
@Composable
private fun DayBars(daily: List<Long>, todayIdx: Int, st: L2.State, line: Color, intro: IntroClock, first: LocalDate, ym: YearMonth, onClick: () -> Unit) {
    val past = daily.take(todayIdx + 1).map { it.coerceAtLeast(0) }
    val mx = (daily.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val avg = if (past.isNotEmpty()) past.sum() / past.size else 0L
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = "Spends each day in ${monthName(ym)}, " + (if (avg > 0) "average ${Money.whole(avg)} a day" else "nothing yet") + ". Opens Spending." }) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth()) {
                T("Each day", 13, 400, st.t2, modifier = Modifier.weight(1f))
                if (avg > 0) androidx.compose.material3.Text(buildAnnotatedString { append("Average "); withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.SemiBold)) { append(Money.whole(avg)) } },
                    color = st.t2, style = androidx.compose.ui.text.TextStyle(fontFamily = Geist, fontSize = 13.sp, fontFeatureSettings = TNUM))
                else T("Average after your first spends", 13, 400, st.t2)
            }
            Box(Modifier.fillMaxWidth().height(56.dp)) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    daily.forEachIndexed { i, v ->
                        val h = if (v < 0) 4f else maxOf(4f, 56f * v / mx)
                        val c = when { v < 0 -> Color.White.copy(alpha = .8f); i == todayIdx -> L2.orange; else -> Color(0x3314171C) }
                        Box(Modifier.weight(1f).height(h.dp).graphicsLayer { scaleY = intro.barRise(i); transformOrigin = TransformOrigin(.5f, 1f) }.clip(RoundedCornerShape(3.dp)).background(c))
                    }
                }
                if (avg > 0 && past.count { it > 0 } > 1) Canvas(Modifier.fillMaxSize()) {
                    val y = size.height * (1f - avg.toFloat() / mx)
                    drawLine(st.t2.copy(alpha = .5f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                }
            }
            Row(Modifier.fillMaxWidth()) { T(Dates.dayMonth(first), 12, 400, st.t2, modifier = Modifier.weight(1f)); T("${ym.lengthOfMonth()}", 12, 400, st.t2) }
        }
    }
}

/** A spend or money-in row (L2): category square, name, time and subcategory, amount. */
@Composable
fun TxRow(t: TransactionEntity, top: Boolean, scale: Float = 1f, onClick: () -> Unit) {
    val dim = t.status == TxnStatus.IGNORED || t.type == TxnType.TRANSFER
    val credit = t.isCredit && !dim
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (credit) Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFDCF3E5)), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.kit.L.CallReceived, null, tint = L2.green, modifier = Modifier.size(18.dp)) }
        else Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(catSoft(t.categoryKey)), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(t.categoryKey)), null, tint = catColor(t.categoryKey), modifier = Modifier.size(18.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            T(Ledger.title(t), 15, 500, if (dim) L2.t3 else L2.ink, maxLines = 1)
            val what = when { dim -> "Not counted"; credit -> Catalog.subName(t.subcategoryKey)?.takeIf { it != "Other" } ?: "Money in"; else -> Catalog.subName(t.subcategoryKey) ?: Catalog.categoryName(t.categoryKey) }
            T(Dates.time(t.occurredAt) + ", " + what, 13, 400, L2.t3, maxLines = 1)
        }
        val amt = if (scale >= 1f) t.amountPaise else Math.round(t.amountPaise * scale.toDouble() / 100.0) * 100
        T((if (credit) "+" else "") + Money.whole(amt), 15, 600, when { dim -> L2.t3; credit -> L2.green; else -> L2.ink }, num = true)
    }
}

/** The one empty card (30 Nov): grey card, white icon square, title, one sentence, one white action. */
@Composable
fun EmptyCard(icon: ImageVector, title: String, text: String, action: String?, actionIcon: ImageVector?, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(L2.grey).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.padding(bottom = 4.dp).size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) { Icon(icon, null, tint = L2.ink, modifier = Modifier.size(19.dp)) }
        T(title, 17, 600, L2.ink)
        T(text, 14, 400, L2.t2, lh = 1.5f)
        if (action != null) Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(48.dp).clip(CircleShape).background(Color.White).clickable(onClick = onAction),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (actionIcon != null) { Icon(actionIcon, null, tint = L2.ink, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
            T(action, 16, 600, L2.ink)
        }
    }
}

@Composable
private fun GhostRows() {
    Column(Modifier.padding(top = 10.dp)) {
        repeat(3) { i ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
            Row(Modifier.fillMaxWidth().graphicsLayer { alpha = .55f - i * .15f }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(L2.grey))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth(.6f - i * .1f).height(10.dp).clip(CircleShape).background(Color(0xFFE6E9EE)))
                    Box(Modifier.fillMaxWidth(.35f).height(8.dp).clip(CircleShape).background(L2.grey))
                }
                Box(Modifier.size(44.dp, 10.dp).clip(CircleShape).background(Color(0xFFE6E9EE)))
            }
        }
    }
}

// ------------------------------------------------------------------ 4.10 loading

@Composable
private fun Loading() {
    val calm = animationsOff(LocalContext.current)
    val x = if (calm) .5f else rememberInfiniteTransition(label = "shim").animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "s").value
    val shim = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFE6E9EE), Color(0xFFF3F5F8), Color(0xFFE6E9EE)),
        start = Offset(-600f + 1200f * x, 0f), end = Offset(1200f * x, 0f))
    @Composable fun S(w: Float?, h: Int, r: Int = 6, m: Modifier = Modifier) = Box(m.then(if (w != null) Modifier.fillMaxWidth(w) else Modifier.fillMaxWidth()).height(h.dp).clip(RoundedCornerShape(r.dp)).background(shim))
    Box(Modifier.size(1.dp).semantics { contentDescription = "Loading this month’s spends" })
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(L2.grey).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        S(.3f, 14); S(.55f, 48, 12); S(.7f, 12)
        Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            listOf(20, 34, 14, 40, 26, 12, 30, 44, 18, 28, 22, 38, 16, 32, 24, 10, 36, 28, 20, 42, 18, 30, 26, 14, 34, 22, 40, 30, 4, 4, 4).forEach { Box(Modifier.weight(1f).height(it.dp).clip(RoundedCornerShape(3.dp)).background(shim)) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line2))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Box(Modifier.size(36.dp).clip(CircleShape).background(shim)); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { S(.6f, 12); S(.4f, 10) } }
    }
    Column {
        S(.25f, 18)
        repeat(4) { Row(Modifier.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(shim)); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { S(.55f, 11); S(.3f, 9) }; Box(Modifier.size(48.dp, 11.dp).clip(RoundedCornerShape(6.dp)).background(shim))
        } }
    }
}

// ------------------------------------------------------------------ 4.11 end of Home

@Composable
private fun MonthStack(first: LocalDate, before: List<YearMonth>, txns: List<TransactionEntity>, budgets: List<BudgetEntity>, onOpen: () -> Unit) {
    // The torn edge: Home is a receipt, so the months before it are receipts too (4.11).
    Column(Modifier.padding(top = 10.dp)) {
    Canvas(Modifier.bleed(22.dp).fillMaxWidth().height(8.dp)) {
        val step = 12.dp.toPx(); val path = androidx.compose.ui.graphics.Path()
        path.moveTo(0f, size.height); var x = 0f
        while (x < size.width) { path.lineTo(x + step / 2, 0f); path.lineTo(x + step, size.height); x += step }
        path.close(); drawPath(path, Color(0xFFF3F5F8))
    }
    Column(Modifier.bleed(22.dp).fillMaxWidth().background(Color(0xFFF3F5F8))
        .padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 170.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        // B11 (Rohit, 1 Dec): reads right on any day of the month, the 1st included.
        T("That's " + first.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH) + " so far", 22, 600, L2.ink, ls = -0.02f, align = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        T("Earlier months are filed underneath.", 14, 400, L2.t2, align = TextAlign.Center, lh = 1.5f)
        Spacer(Modifier.height(24.dp))
        val stack = before.take(3).reversed()
        Box(Modifier.fillMaxWidth().height((96 + 40 * (stack.size - 1)).dp).clickable(onClick = onOpen)) {
            stack.forEachIndexed { i, m ->
                val topCard = i == stack.lastIndex
                val spent = Ledger.spentBetween(txns, m.atDay(1), m.atEndOfMonth())
                val b = Budgets.statuses(budgets, txns, m).firstOrNull { it.isOverall }
                // E9: every card is white with a 1dp #E4E6EA line and the same soft shadow. Back cards fan out:
                // each one 14dp narrower a side and 40dp higher than the card in front (no scaling).
                val inset = (14 * (stack.lastIndex - i)).dp
                Column(Modifier.offset(y = (40 * i).dp).padding(horizontal = inset)
                    .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x1414171C), spotColor = Color(0x1414171C))
                    .fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, Color(0xFFE4E6EA), RoundedCornerShape(20.dp))
                    .padding(start = 20.dp, end = 20.dp, top = if (topCard) 18.dp else 11.dp, bottom = if (topCard) 16.dp else 48.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        T(monthName(m), if (topCard) 17 else 15, 600, if (topCard) L2.ink else Color(0xFF5A6271), modifier = Modifier.weight(1f)); T(Money.whole(spent), if (topCard) 24 else 15, 600, if (topCard) L2.ink else Color(0xFF5A6271), ls = -0.02f, num = true)
                    }
                    if (topCard) {
                        Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawLine(Color(0xFFD5D9DF), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))) }
                        Row(Modifier.fillMaxWidth()) {
                            T("${m.lengthOfMonth()} days" + (b?.let { ", budget " + Money.whole(it.budget.amountPaise) } ?: ""), 13, 400, L2.t3, modifier = Modifier.weight(1f))
                            if (b != null) T(Money.whole(kotlin.math.abs(b.leftPaise)) + if (b.over) " over" else " under", 13, 600, if (b.over) L2.over.fg else L2.green)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.height(44.dp).clip(CircleShape).background(L2.ink).clickable(onClick = onOpen).padding(start = 20.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T("See earlier months", 14, 600, Color.White); Icon(L2I.chev, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
    }
}
