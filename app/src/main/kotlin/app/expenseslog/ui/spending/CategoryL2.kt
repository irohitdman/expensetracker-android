package app.expenseslog.ui.spending

import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.home.TxRow
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.l2.L2RoundButton
import java.time.LocalDate
import java.time.YearMonth

/** "October", "26 Oct to 1 Nov", "2026": how a range reads in headers. */
private fun rangeName(a: LocalDate, b: LocalDate): String {
    val m = YearMonth.from(a)
    return when {
        a == m.atDay(1) && YearMonth.from(b) == m -> monthFull(m)
        a.dayOfYear == 1 && b.year == a.year && b.dayOfYear == b.lengthOfYear() -> "${a.year}"
        a == b -> dShort(a)
        else -> dShort(a) + " to " + dShort(b)
    }
}

/** The To check header (L2 rules): back, then the title left-aligned at 22/600 with a one-line summary. */
@Composable
internal fun PushedHeader(title: String, sub: String?, back: String = "Back", onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        L2RoundButton(L2I.back, back, onClick = onBack)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(title, 22, 600, L2.ink, ls = -0.02f, lh = 1.15f, maxLines = 1)
            if (sub != null) T(sub, 13, 400, L2.t3, maxLines = 1)
        }
    }
}

/**
 * The category page (4.17a / 4.17b) and its spends (4.18, 4.19). The card is in the category's own tint.
 * Where it went is a split bar, then one row per subcategory, all closed; a row opens in place into its
 * shops (divider style, no inner lines), with See all … spends. Spends list by day, with subcategory chips.
 */
@Composable
fun CategoryDayScreen(key: String, a: LocalDate, b: LocalDate, txns: List<TransactionEntity>, today: LocalDate, vmPaid: (TransactionEntity) -> String, onBack: () -> Unit, onOpenTxn: (Long) -> Unit) = CanvasSized {
    val data = remember(txns) { SpendData(txns) }
    val last = minOf(b, today)
    val all = remember(data, key, a, last) { data.inRange(a, last).filter { it.categoryKey == key } }
    val total = all.sumOf { it.amountPaise }
    val periodTotal = data.sum(a, last).coerceAtLeast(1L)
    val name = Catalog.categoryName(key)
    val color = catColor(key); val tint = catSoft(key); val deep = lerp(color, L2.ink, .72f)
    val current = !b.isBefore(today)
    val when_ = rangeName(a, b)
    // The same span just before, for the comparison line.
    val m = YearMonth.from(a)
    val isMonth = a == m.atDay(1) && YearMonth.from(b) == m
    val prevTotal = if (isMonth) { val pm = m.minusMonths(1); data.inRange(pm.atDay(1), pm.atDay(minOf(last.dayOfMonth, pm.lengthOfMonth()))).filter { it.categoryKey == key }.sumOf { it.amountPaise } }
        else { val n = java.time.temporal.ChronoUnit.DAYS.between(a, last) + 1; data.inRange(a.minusDays(n), a.minusDays(1)).filter { it.categoryKey == key }.sumOf { it.amountPaise } }
    val hasPrev = data.earliest?.let { !it.isAfter(if (isMonth) m.minusMonths(1).atDay(1) else a.minusDays(1)) } ?: false
    val cmp = if (hasPrev) compare(total, prevTotal, if (isMonth) " than this point in ${monthFull(m.minusMonths(1))}" else " than the days before") else null

    var spendsOf by rememberSaveable { mutableStateOf<String?>(null) } // null: the page; "": every spend; else a subcategory
    BackHandler(enabled = spendsOf != null) { spendsOf = null }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)) {
        val subs = all.groupBy { it.subcategoryKey }.map { (s, l) -> s to l }.sortedByDescending { (_, l) -> l.sumOf { it.amountPaise } }
        if (spendsOf == null) {
            PushedHeader(name, Catalog.subs(key).size.let { n -> if (n > 0 && subs.size <= n) "${subs.size} of $n used in $when_" else "${subs.size} " + (if (subs.size == 1) "subcategory" else "subcategories") + " · $when_" }, "Back to Spending", onBack)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(tint).padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T("$when_" + (if (current) " so far" else "") + ", ${pct(total, periodTotal)} of all spending", 15, 500, deep)
                Row(verticalAlignment = Alignment.Top) { T("₹", 26, 500, L2.t4, modifier = Modifier.padding(top = 7.dp, end = 4.dp)); T(Money.group(Math.round(total / 100.0)), 52, 600, L2.ink, ls = -0.04f, num = true, lh = 1.02f) }
                Box(Modifier.padding(top = 6.dp).heightIn(min = 20.dp)) { if (cmp != null) BoldLine(cmp.first, cmp.second, deep) }
            }
            if (subs.isEmpty()) { app.expenseslog.ui.home.EmptyCard(L2I.cal, "Nothing spent on ${name.lowercase()}", "No ${name.lowercase()} spends in $when_.", null, null) {}; return@Column }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                T("Where it went", 17, 600, L2.ink)
                val shade = listOf(0f, .45f, .65f, .82f)
                val ramp = app.expenseslog.data.CategoryColors.segShades(Catalog.color(key))
                fun segColor(i: Int): Color = ramp?.let { r -> if (i < r.size) Color(r[i]) else lerp(Color(r.last()), Color.White, .25f * (i - r.size + 1)) } ?: lerp(color, Color.White, shade[minOf(i, 3)] + .04f * maxOf(0, i - 3))
                Row(Modifier.fillMaxWidth().height(12.dp).semantics { contentDescription = "$name by subcategory" }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    // 21 Dec: flat inner edges, only the two outer ends rounded.
                    subs.forEachIndexed { i, (_, l) -> Box(Modifier.weight(l.sumOf { it.amountPaise }.toFloat().coerceAtLeast(1f)).fillMaxHeight().clip(app.expenseslog.ui.l2.segShape(i, subs.size, 6.dp)).background(segColor(i))) }
                }
                var open by rememberSaveable { mutableStateOf<String?>(null) }
                Column(Modifier.padding(top = 4.dp)) {
                    subs.forEachIndexed { i, (s, l) ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
                        val v = l.sumOf { it.amountPaise }; val isOpen = open == (s ?: "")
                        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { open = if (isOpen) null else (s ?: "") }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(segColor(i)))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                T(Catalog.subName(s) ?: "Other", 16, 600, L2.ink, maxLines = 1)
                                T("${pct(v, total)} of $name, ${l.size} " + if (l.size == 1) "spend" else "spends", 13, 400, L2.t2)
                            }
                            // A2: the chevron turns 180° as the row opens.
                            val turn by androidx.compose.animation.core.animateFloatAsState(if (isOpen) 180f else 0f, androidx.compose.animation.core.tween(250), label = "chev")
                            T(Money.whole(v), 16, 600, L2.ink, num = true); Box(Modifier.graphicsLayer { rotationZ = turn }) { Chev(down = true) }
                        }
                        // A2: height animates 250 ms ease-out, one open at a time; shop bars grow from the left.
                        androidx.compose.animation.AnimatedVisibility(isOpen, enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(250, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
                            exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(250, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150))) {
                        val grow = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) { grow.animateTo(1f, androidx.compose.animation.core.tween(500, 80, androidx.compose.animation.core.CubicBezierEasing(.16f, 1f, .3f, 1f))) }
                        Column(Modifier.padding(start = 24.dp, bottom = 14.dp).offset(y = (-4).dp)) {
                            val shops = l.groupBy { it.counterparty ?: Ledger.title(it) }.map { (n, x) -> n to x }.sortedByDescending { (_, x) -> x.sumOf { it.amountPaise } }
                            shops.take(5).forEach { (n, x) ->
                                val sv = x.sumOf { it.amountPaise }
                                Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            T(n, 15, 500, L2.ink, maxLines = 1)
                                            T("${x.size} " + (if (x.size == 1) "spend" else "spends") + if (x.size > 1) ", about ${Money.whole(sv / x.size)} each" else "", 13, 400, L2.t2)
                                        }
                                        T(Money.whole(sv), 15, 600, L2.ink, num = true)
                                    }
                                    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(L2.line)) {
                                        Box(Modifier.fillMaxWidth((sv.toFloat() / v).coerceIn(0f, 1f)).fillMaxHeight().graphicsLayer { scaleX = grow.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f) }.clip(CircleShape).background(color))
                                    }
                                }
                            }
                            Row(Modifier.heightIn(min = 44.dp).clickable { spendsOf = s ?: "-" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                T("See all ${Catalog.subName(s) ?: "Other"} spends", 14, 600, L2.ink); Chev(tint = L2.ink)
                            }
                        } }
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(L2.iconBg).clickable { spendsOf = "" }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("See all ${all.size} $name " + if (all.size == 1) "spend" else "spends", 15, 500, L2.ink, modifier = Modifier.weight(1f)); Chev()
                }
            }
        } else {
            // 4.18 / 4.19 every spend, by day, with subcategory chips.
            val sel = spendsOf!!
            val shown = if (sel.isEmpty()) all else all.filter { (it.subcategoryKey ?: "-") == sel }
            val sv = shown.sumOf { it.amountPaise }
            // E8: no hero card; one 13sp T3 line under the title: when · count · total (· share of the category).
            val count = "${shown.size} " + if (shown.size == 1) "spend" else "spends"
            val line = if (sel.isEmpty()) "$when_ · $count · ${Money.whole(sv)}"
                else "${Catalog.subName(sel) ?: "Other"} · $count · ${Money.whole(sv)} · ${pct(sv, total)} of $name"
            PushedHeader("$name spends", line, "Back to $name") { spendsOf = null }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("" to all.size) + subs.map { (s, l) -> (s ?: "-") to l.size }).forEach { (k, c) ->
                    val on = k == sel
                    Row(Modifier.height(36.dp).clip(CircleShape).background(if (on) L2.ink else L2.grey).clickable { spendsOf = k }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        T(if (k.isEmpty()) "All" else Catalog.subName(k) ?: "Other", 14, 500, if (on) Color.White else L2.ink); T("$c", 14, 500, if (on) Color.White.copy(alpha = .7f) else L2.t2)
                    }
                }
            }
            shown.groupBy { Ledger.day(it) }.toSortedMap(compareByDescending { it }).forEach { (d, rows) ->
                Column {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                        T(if (d == today) "Today" else if (d == today.minusDays(1)) "Yesterday" else dLong(d), 15, 600, L2.ink, modifier = Modifier.weight(1f)); T(Money.whole(rows.sumOf { it.amountPaise }), 13, 400, L2.t2, num = true)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
                    rows.sortedByDescending { it.occurredAt }.forEachIndexed { i, t -> TxRow(t, i > 0) { onOpenTxn(t.id) } }
                }
            }
        }
    }
}
