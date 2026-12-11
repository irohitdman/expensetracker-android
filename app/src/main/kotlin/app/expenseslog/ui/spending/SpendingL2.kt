package app.expenseslog.ui.spending

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.canvas.shortRupees
import app.expenseslog.ui.home.TxRow
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.catText
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.l2.animationsOff
import app.expenseslog.ui.theme.Geist
import app.expenseslog.ui.theme.TNUM
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

/** Set before opening the tab to land on a given month ("See October" on Home). */
object SpendingRequest { var month: YearMonth? = null }

private enum class Period { WEEK, MONTH, YEAR, CUSTOM }

internal fun monthFull(m: YearMonth) = m.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH)
internal fun weekdayFull(d: LocalDate) = d.dayOfWeek.getDisplayName(JTextStyle.FULL, Locale.ENGLISH)
internal fun dShort(d: LocalDate) = "${d.dayOfMonth} " + d.month.getDisplayName(JTextStyle.SHORT, Locale.ENGLISH)
internal fun dLong(d: LocalDate) = weekdayFull(d) + ", " + dShort(d)
internal val numStyle = TextStyle(fontFamily = Geist, fontFeatureSettings = TNUM)

/** Spends indexed once per change of the list. */
internal class SpendData(val txns: List<TransactionEntity>) {
    val spends = txns.filter { Ledger.isSpend(it) }
    val earns = txns.filter { Ledger.isEarn(it) }
    val byDay: Map<LocalDate, Long> = spends.groupBy { Ledger.day(it) }.mapValues { (_, v) -> v.sumOf { it.amountPaise } }
    val earliest: LocalDate? = txns.filter { Ledger.isListed(it) }.minOfOrNull { Ledger.day(it) }
    fun amt(d: LocalDate) = byDay[d] ?: 0L
    fun sum(a: LocalDate, b: LocalDate): Long { var s = 0L; var d = a; while (!d.isAfter(b)) { s += amt(d); d = d.plusDays(1) }; return s }
    fun inRange(a: LocalDate, b: LocalDate, list: List<TransactionEntity> = spends) = list.filter { val d = Ledger.day(it); !d.isBefore(a) && !d.isAfter(b) }
}

/** "₹2,248 less" + " than September at this point"; "About the same" within 3%. */
internal fun compare(now: Long, then: Long, rest: String): Pair<String, String>? {
    if (then <= 0L && now <= 0L) return null
    val diff = now - then
    if (then > 0 && kotlin.math.abs(diff) * 100 <= then * 3) return "" to "About the same as " + rest.removePrefix(" than ")
    return (Money.whole(kotlin.math.abs(diff)) + if (diff < 0) " less" else " more") to rest
}

@Composable
internal fun BoldLine(bold: String, rest: String, color: Color = L2.t2, size: Int = 14, modifier: Modifier = Modifier) =
    Text(buildAnnotatedString { if (bold.isNotEmpty()) withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.SemiBold)) { append(bold) }; append(rest) }, modifier,
        color = color, style = TextStyle(fontFamily = Geist, fontSize = size.sp, lineHeight = (size * 1.5f).sp, fontFeatureSettings = TNUM))

@Composable
internal fun Rupees56(paise: Long, color: Color = L2.ink) = Row(verticalAlignment = Alignment.Top) {
    // A1: the total counts to its new value (350 ms) instead of snapping.
    val calm = animationsOff(LocalContext.current)
    var from by remember { mutableStateOf(paise) }
    val p = remember { Animatable(1f) }
    var target by remember { mutableStateOf(paise) }
    LaunchedEffect(paise) {
        if (paise == target) return@LaunchedEffect
        from = (from + (target - from) * p.value.toDouble()).toLong(); target = paise
        if (calm) p.snapTo(1f) else { p.snapTo(0f); p.animateTo(1f, tween(350, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) }
    }
    val shown = if (p.value >= 1f) paise else from + ((target - from) * p.value.toDouble()).toLong()
    T("₹", 26, 500, L2.t4, modifier = Modifier.padding(top = 7.dp, end = 4.dp))
    T(Money.group(Math.round(shown / 100.0)), 52, 600, color, ls = -0.04f, num = true, lh = 1.02f)
}

/** Grey segmented control: the picked segment is white with a small lift. */
@Composable
internal fun Segmented(items: List<String>, picked: Int, height: Int, size: Int, weight: Int, fill: Boolean, pickedColor: Color = L2.ink, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    // A1: one white pill that slides (200 ms) to the picked segment.
    val xs = remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Float, Int>>() }
    val target = xs[picked]
    val x = remember { Animatable(0f) }; val w = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        if (!placed) { x.snapTo(target.first); w.snapTo(target.second.toFloat()); placed = true }
        else { launch { x.animateTo(target.first, tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }; w.animateTo(target.second.toFloat(), tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(modifier.clip(CircleShape).background(Color(0xFFEEF0F3)).padding(3.dp)) {
        if (target != null && picked >= 0) Box(Modifier.graphicsLayer { translationX = x.value }.width(with(density) { w.value.toDp() }).height(height.dp)
            .shadow(2.dp, CircleShape, ambientColor = Color(0x2914171C), spotColor = Color(0x2914171C)).clip(CircleShape).background(Color.White))
        Row(if (fill) Modifier.fillMaxWidth() else Modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items.forEachIndexed { i, s ->
                val on = i == picked
                val fg by androidx.compose.animation.animateColorAsState(if (on) pickedColor else L2.t2, tween(200), label = "seg")
                Box((if (fill) Modifier.weight(1f) else Modifier).height(height.dp).onPlaced { c -> xs[i] = c.positionInParent().x to c.size.width }
                    .clip(CircleShape).clickable { onPick(i) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    T(s, size, weight, fg, maxLines = 1)
                }
            }
        }
    }
}

/** One bar of the Spending chart. [part] is the picked category's share, drawn in its colour from the bottom. */
internal class BarD(val v: Long, val fut: Boolean, val before: Boolean = false, val label: String, val strong: Boolean, val today: Boolean, val part: Long? = null, val desc: String, val click: (() -> Unit)?)

/** How [SpendBars] sits on its card. Home (F10) draws the same chart on its tinted card, rising with its own intro. */
internal class BarLook(val rest: Color = Color(0xFFB1B8C3), val line: Color = Color(0xFFA3AAB6), val ground: Color = L2.grey, val text: Color = L2.t2, val rise: ((Int) -> Float)? = null)

@Composable
internal fun SpendBars(bars: List<BarD>, picked: Int?, catColor: Color?, gap: Int, radius: Int, animKey: Any, look: BarLook = BarLook()) {
    val calm = animationsOff(LocalContext.current)
    val grow = remember(animKey) { Animatable(if (calm) 1f else 0f) }
    // A1: on a new period the bars cross-fade and grow in 300 ms.
    LaunchedEffect(animKey) { grow.animateTo(1f, tween(300, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) }
    val past = bars.filter { !it.fut && !it.before }
    val max = (past.maxOfOrNull { it.v } ?: 0L).coerceAtLeast(1L)
    val avg = if (past.isNotEmpty()) past.sumOf { it.v } / past.size else 0L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(160.dp)) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap.dp), verticalAlignment = Alignment.Bottom) {
                bars.forEachIndexed { i, b ->
                    val h = if (b.fut) 4f else maxOf(4f, 140f * b.v / max)
                    val dimmed = picked != null || catColor != null
                    val bg = when { b.fut -> Color.White; picked == i -> L2.ink; b.today && catColor == null -> L2.orange; dimmed -> L2.handle; else -> look.rest }
                    val stagger = look.rise?.invoke(i) ?: ((grow.value * (1f + bars.size * .006f)) - i * .006f).coerceIn(0f, 1f)
                    Box(Modifier.weight(1f).fillMaxHeight().then(if (b.click != null) Modifier.clickable(onClick = b.click) else Modifier).semantics { contentDescription = b.desc }, contentAlignment = Alignment.BottomCenter) {
                        val barBg by androidx.compose.animation.animateColorAsState(bg, tween(200), label = "bar")
                        Box(Modifier.fillMaxWidth().height(h.dp).graphicsLayer { scaleY = stagger; alpha = if (look.rise != null) 1f else .3f + .7f * grow.value; transformOrigin = TransformOrigin(.5f, 1f) }.clip(RoundedCornerShape(radius.dp)).background(barBg), contentAlignment = Alignment.BottomCenter) {
                            if (catColor != null && b.part != null && b.part > 0 && b.v > 0) Box(Modifier.fillMaxWidth().fillMaxHeight((b.part.toFloat() / b.v).coerceIn(0f, 1f)).background(catColor))
                        }
                    }
                }
            }
            if (avg > 0 && past.size > 1) {
                val y = 140f * avg / max
                Canvas(Modifier.fillMaxWidth().height(2.dp).align(Alignment.BottomStart).offset(y = (-y).dp)) {
                    drawLine(look.line, Offset(0f, 0f), Offset(size.width, 0f), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                }
                Box(Modifier.align(Alignment.BottomEnd).offset(y = (-(y + 4)).dp).clip(RoundedCornerShape(4.dp)).background(look.ground).padding(start = 6.dp, end = 2.dp)) { T("avg " + Money.whole(avg), 12, 400, look.text, num = true, minSize = 9) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
            bars.forEachIndexed { i, b -> T(b.label, 12, if (b.strong || picked == i) 600 else 400, if (b.strong || picked == i) L2.ink else look.text, align = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f).wrapContentWidth(unbounded = true)) }
        }
    }
}

/** The ring of "Where it went": r 40, stroke 14 in a 100 box, drawn 184 wide, small gaps. */
@Composable
internal fun WhereRing(segs: List<Pair<String, Long>>, focus: String?, onPick: (String) -> Unit) {
    val total = segs.sumOf { it.second }.coerceAtLeast(1L)
    val top = focus ?: segs.firstOrNull()?.first
    val calm = animationsOff(LocalContext.current)
    val sweep = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(900, easing = CubicBezierEasing(.45f, 0f, .2f, 1f))) }
    Box(Modifier.padding(top = 12.dp, bottom = 16.dp).size(184.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / 100f; val r = 40f * u; val w = 14f * u
            val tl = Offset(center.x - r, center.y - r); val sz = Size(2 * r, 2 * r)
            var a = -90f; val gap = if (segs.size > 1) 2.2f / (2 * Math.PI.toFloat() * 40f) * 360f else 0f
            segs.forEach { (k, v) ->
                val sw = v * 360f / total
                drawArc(catColor(k), a, ((sw - gap) * sweep.value).coerceAtLeast(.1f), false, tl, sz, alpha = if (focus == null || focus == k) 1f else .25f, style = Stroke(w, cap = StrokeCap.Butt))
                a += sw * sweep.value
            }
        }
        if (top != null) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val v = segs.firstOrNull { it.first == top }?.second ?: 0L
            T(pct(v, total), 28, 600, L2.ink, ls = -0.03f, lh = 1f); T(Catalog.categoryName(top), 13, 600, catText(top))
        }
    }
}

internal fun pct(v: Long, total: Long): String { val p = v * 100.0 / total.coerceAtLeast(1L); return if (p > 0 && p < 1) "<1%" else "${Math.round(p)}%" }

@Composable
internal fun Chev(down: Boolean? = null, tint: Color = L2.t4) = Icon(if (down == null) L2I.chev else L2I.chevDown, null, tint = tint,
    modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = if (down == false) 180f else 0f })

/**
 * Spending (4.11 to 4.16, 8.6): Money out or in, Week, Month or Year, the grey card with the total and
 * bars, one sentence about the period, then Where it went. A bar picks its day (or month); a category
 * row picks the category in place and opens into its subcategories.
 */
@Composable
fun SpendingFlow(vm: KharchaViewModel, txns: List<TransactionEntity>, today: LocalDate, onSearch: () -> Unit, onOpenTxn: (Long) -> Unit, onCategory: (String, LocalDate, LocalDate) -> Unit, onAdd: (LocalDate) -> Unit) = CanvasSized {
    val data = remember(txns) { SpendData(txns) }
    val req = remember { SpendingRequest.month.also { SpendingRequest.month = null } }
    var moneyIn by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    var anchor by rememberSaveable { mutableStateOf(req?.let { if (YearMonth.from(today) == it) today else it.atEndOfMonth() } ?: today) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    var from by rememberSaveable { mutableStateOf(today.minusDays(6)) }
    var to by rememberSaveable { mutableStateOf(today) }
    var picker by remember { mutableStateOf(false) }
    fun reset() { picked = null; cat = null }

    // The period on screen: [a, b] and what counts as "so far" (to today).
    val (a, b) = when (period) {
        Period.WEEK -> anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it to it.plusDays(6) }
        Period.MONTH -> YearMonth.from(anchor).let { it.atDay(1) to it.atEndOfMonth() }
        Period.YEAR -> anchor.withDayOfYear(1).let { it to it.withDayOfYear(it.lengthOfYear()) }
        Period.CUSTOM -> from to to
    }
    val last = minOf(b, today)
    val current = !b.isBefore(today)
    val title = when (period) {
        Period.WEEK -> dShort(a) + " to " + dShort(b)
        Period.MONTH -> monthFull(YearMonth.from(a)) + " " + a.year
        Period.YEAR -> "${a.year}"
        Period.CUSTOM -> dShort(a) + " to " + dShort(b)
    }
    val canPrev = data.earliest?.let { a.isAfter(it) } ?: false
    fun shift(n: Long) { reset(); anchor = when (period) { Period.WEEK -> anchor.plusWeeks(n); Period.MONTH -> YearMonth.from(anchor).plusMonths(n).let { if (it == YearMonth.from(today)) today else it.atEndOfMonth() }; Period.YEAR -> anchor.plusYears(n); Period.CUSTOM -> anchor } }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T("Spending", 30, 600, L2.ink, ls = -0.03f, lh = 1.1f, modifier = Modifier.weight(1f))
                Segmented(listOf("Money out", "Money in"), if (moneyIn) 1 else 0, 32, 13, 600, false, if (moneyIn) L2.green else L2.ink) { moneyIn = it == 1; reset() }
            }
            Segmented(listOf("Week", "Month", "Year"), when (period) { Period.WEEK -> 0; Period.MONTH -> 1; Period.YEAR -> 2; Period.CUSTOM -> -1 }, 38, 14, 500, true, modifier = Modifier.fillMaxWidth()) {
                reset(); period = listOf(Period.WEEK, Period.MONTH, Period.YEAR)[it]; anchor = today
            }
            Row(Modifier.fillMaxWidth().offset(y = (-10).dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = canPrev && period != Period.CUSTOM) { shift(-1) }.semantics { contentDescription = "Previous period" }, contentAlignment = Alignment.Center) {
                    Icon(L2I.back, null, tint = if (canPrev && period != Period.CUSTOM) L2.t2 else Color(0xFFD5D9E0), modifier = Modifier.size(18.dp)) }
                Row(Modifier.weight(1f).wrapContentWidth().height(36.dp).clip(CircleShape).clickable { picker = true }.padding(horizontal = 12.dp).semantics { contentDescription = "$title. Pick dates" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    T(title, 16, 600, L2.ink); Icon(L2I.cal, null, tint = L2.t3, modifier = Modifier.size(14.dp))
                }
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = !current && period != Period.CUSTOM) { shift(1) }.semantics { contentDescription = "Next period" }, contentAlignment = Alignment.Center) {
                    Icon(L2I.chev, null, tint = if (!current && period != Period.CUSTOM) L2.t2 else Color(0xFFD5D9E0), modifier = Modifier.size(18.dp)) }
            }
            if (moneyIn) MoneyIn(data, a, last, period, current, onSearch, onOpenTxn)
            else MoneyOut(data, period, a, b, last, today, current, picked, cat, { picked = it }, { cat = it }, onOpenTxn, onCategory) { m -> reset(); period = Period.MONTH; anchor = if (m == YearMonth.from(today)) today else m.atEndOfMonth() }
        }
    }
    if (picker) DatePickerSheet(a, last, today, { picker = false }) { x, y -> from = x; to = y; reset(); period = Period.CUSTOM; picker = false }
}

@Composable
private fun MoneyOut(
    data: SpendData, period: Period, a: LocalDate, b: LocalDate, last: LocalDate, today: LocalDate, current: Boolean, picked: Int?, cat: String?,
    onPick: (Int?) -> Unit, onCat: (String?) -> Unit, onOpenTxn: (Long) -> Unit, onCategory: (String, LocalDate, LocalDate) -> Unit, onMonth: (YearMonth) -> Unit,
) {
    val byMonth = period == Period.YEAR || (period == Period.CUSTOM && ChronoUnit.DAYS.between(a, b) > 62)
    // Bars: one a day, or one a month for a year.
    val units: List<Pair<LocalDate, LocalDate>> = if (byMonth) {
        var m = YearMonth.from(a); val out = mutableListOf<Pair<LocalDate, LocalDate>>()
        while (!m.isAfter(YearMonth.from(b))) { out += maxOf(m.atDay(1), a) to minOf(m.atEndOfMonth(), b); m = m.plusMonths(1) }; out
    } else generateSequence(a) { it.plusDays(1) }.takeWhile { !it.isAfter(b) }.map { it to it }.toList()
    val catDay = remember(data, cat) { cat?.let { k -> data.spends.filter { it.categoryKey == k }.groupBy { Ledger.day(it) }.mapValues { (_, v) -> v.sumOf { it.amountPaise } } } }
    fun catSum(x: LocalDate, y: LocalDate): Long { val m = catDay ?: return 0L; var s = 0L; var d = x; while (!d.isAfter(y)) { s += m[d] ?: 0L; d = d.plusDays(1) }; return s }
    val bars = units.mapIndexed { i, (x, y) ->
        val fut = x.isAfter(today)
        val label = when {
            byMonth -> x.month.getDisplayName(JTextStyle.NARROW, Locale.ENGLISH)
            period == Period.WEEK -> x.dayOfWeek.getDisplayName(JTextStyle.NARROW, Locale.ENGLISH)
            units.size <= 7 -> "${x.dayOfMonth}"
            else -> {
                val off = ChronoUnit.DAYS.between(a, x).toInt()
                val nearToday = !today.isBefore(a) && !today.isAfter(b) && x != today && kotlin.math.abs(ChronoUnit.DAYS.between(x, today)) < 3
                if (x == today || (off % 7 == 0 && !nearToday)) "${x.dayOfMonth}" else ""
            }
        }
        val strong = if (byMonth) YearMonth.from(x) == YearMonth.from(today) else x == today
        BarD(data.sum(x, minOf(y, today)), fut, data.earliest?.let { y.isBefore(it) } ?: true, label, strong, strong, if (cat != null && !fut) catSum(x, minOf(y, today)) else null,
            (if (byMonth) monthFull(YearMonth.from(x)) else dLong(x)) + ", " + if (fut) "not yet" else Money.whole(data.sum(x, minOf(y, today))),
            if (fut) null else ({ onCat(null); onPick(if (picked == i) null else i) }))
    }
    val pickedUnit = picked?.let { units.getOrNull(it) }
    val ringFrom = pickedUnit?.first ?: a; val ringTo = pickedUnit?.second?.let { minOf(it, today) } ?: last
    val spends = remember(data, ringFrom, ringTo) { data.inRange(ringFrom, ringTo) }
    val total = spends.sumOf { it.amountPaise }
    val catTotal = cat?.let { k -> spends.filter { it.categoryKey == k }.sumOf { it.amountPaise } }

    // The card's label and comparison.
    val periodName = when (period) { Period.WEEK -> "this week"; Period.MONTH -> monthFull(YearMonth.from(a)); Period.YEAR -> "${a.year}"; Period.CUSTOM -> "these days" }
    val n = ChronoUnit.DAYS.between(a, last).toInt() + 1
    val prevA: LocalDate; val prevB: LocalDate; val prevWord: String
    when (period) {
        Period.WEEK -> { prevA = a.minusWeeks(1); prevB = last.minusWeeks(1); prevWord = " than the same days last week" }
        Period.MONTH -> { val pm = YearMonth.from(a).minusMonths(1); prevA = pm.atDay(1); prevB = pm.atDay(minOf(last.dayOfMonth, pm.lengthOfMonth())); prevWord = " than ${monthFull(pm)}" + if (current) " at this point" else "" }
        Period.YEAR -> { prevA = a.minusYears(1); prevB = last.minusYears(1); prevWord = " than ${a.year - 1}" + if (current) " at this point" else "" }
        Period.CUSTOM -> { prevA = a.minusDays(n.toLong()); prevB = a.minusDays(1); prevWord = " than the $n days before" }
    }
    val label: String; val chip: String?; val cmp: Pair<String, String>?
    when {
        pickedUnit != null && byMonth -> {
            val m = YearMonth.from(pickedUnit.first); label = ""; chip = monthFull(m) + " " + m.year
            val pv = data.sum(m.minusMonths(1).atDay(1), m.minusMonths(1).atEndOfMonth())
            cmp = compare(total, pv, " than ${monthFull(m.minusMonths(1))}")
        }
        pickedUnit != null -> {
            val d = pickedUnit.first; label = ""; chip = if (d == today) "Today" else dLong(d)
            val usual = (1..4).map { data.amt(d.minusWeeks(it.toLong())) }.let { if (data.earliest == null || data.earliest.isAfter(d.minusWeeks(4))) null else it.sum() / 4 }
            cmp = usual?.let { compare(total, it, " than a usual ${weekdayFull(d)}") }
        }
        cat != null -> {
            label = ""; chip = Catalog.categoryName(cat) + " · " + when (period) { Period.MONTH -> monthFull(YearMonth.from(a)); Period.WEEK -> "this week"; Period.YEAR -> "${a.year}"; Period.CUSTOM -> "these days" }
            val prevCat = data.inRange(prevA, prevB).filter { it.categoryKey == cat }.sumOf { it.amountPaise }
            cmp = if (data.earliest != null && !data.earliest.isAfter(prevA)) compare(catTotal ?: 0, prevCat, prevWord) else null
        }
        else -> {
            label = when (period) { Period.WEEK -> if (current) "Spent this week" else "Spent that week"; Period.CUSTOM -> "Spent in these $n days"; else -> "Spent in $periodName" + if (current) " so far" else "" }
            chip = null
            cmp = if (data.earliest != null && !data.earliest.isAfter(prevA)) compare(total, data.sum(prevA, prevB), prevWord) else null
        }
    }

    Column(Modifier.offset(y = (-6).dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(L2.grey).padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.CenterStart) {
                if (chip != null) Row(Modifier.height(32.dp).clip(CircleShape).background(L2.ink).clickable { onPick(null); onCat(null) }.padding(start = 14.dp, end = 10.dp).semantics { contentDescription = "Back to the whole period" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { T(chip, 14, 500, Color.White); Icon(L2I.close, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                else T(label, 15, 500, L2.t2)
            }
            Rupees56(catTotal ?: total)
            Box(Modifier.padding(top = 6.dp).heightIn(min = 20.dp)) { if (cmp != null) BoldLine(cmp.first, cmp.second) }
        }
        SpendBars(bars, picked, cat?.let { catColor(it) }, if (units.size <= 7) 10 else if (units.size <= 12) 6 else 3, if (units.size <= 12) 7 else 3, period to a)
    }

    // A1: what's under the card cross-fades when a bar (or category) is picked.
    val listIn = remember(picked, cat) { Animatable(0f) }
    LaunchedEffect(picked, cat) { listIn.animateTo(1f, tween(250)) }
    if (pickedUnit != null && !byMonth) {
        // A picked day: its spends.
        val rows = data.inRange(pickedUnit.first, pickedUnit.first, data.txns.filter { Ledger.isListed(it) }).sortedByDescending { it.occurredAt }
        Column(Modifier.graphicsLayer { alpha = listIn.value }) {
            T(if (rows.isEmpty()) "Nothing spent" else "${rows.size} " + if (rows.size == 1) "spend" else "spends", 17, 600, L2.ink, modifier = Modifier.padding(bottom = 4.dp))
            rows.forEachIndexed { i, t -> TxRow(t, i > 0) { onOpenTxn(t.id) } }
        }
        return
    }

    // One sentence about the period.
    val insight = remember(spends, byMonth, pickedUnit) {
        if (spends.isEmpty()) null
        else if (byMonth && pickedUnit == null) {
            val bm = spends.groupBy { YearMonth.from(Ledger.day(it)) }.maxByOrNull { (_, v) -> v.sumOf { it.amountPaise } }!!
            val topCat = bm.value.groupBy { it.categoryKey }.maxByOrNull { (_, v) -> v.sumOf { it.amountPaise } }!!.key
            listOf(monthFull(bm.key) to true, " was your biggest month at ${Money.whole(bm.value.sumOf { it.amountPaise })}, and " to false, Catalog.categoryName(topCat) to true, " took the most of it." to false)
        } else if (byMonth) {
            val tc = spends.groupBy { it.categoryKey }.maxByOrNull { (_, v) -> v.sumOf { it.amountPaise } }!!
            val big = spends.maxByOrNull { it.amountPaise }!!
            listOf(Catalog.categoryName(tc.key) to true, " took the most, ${Money.whole(tc.value.sumOf { it.amountPaise })}. The single biggest spend was ${Ledger.title(big)}, ${Money.whole(big.amountPaise)}." to false)
        } else {
            val bd = spends.groupBy { Ledger.day(it) }.maxByOrNull { (_, v) -> v.sumOf { it.amountPaise } }!!
            val tc = bd.value.groupBy { it.categoryKey }.maxByOrNull { (_, v) -> v.sumOf { it.amountPaise } }!!
            val where = tc.value.maxByOrNull { it.amountPaise }?.counterparty
            listOf("Your biggest day was " to false, dLong(bd.key) to true, " at ${Money.whole(bd.value.sumOf { it.amountPaise })}, mostly " to false, Catalog.categoryName(tc.key) to true, (if (where != null) " at $where." else ".") to false)
        }
    }
    if (insight != null) Column(Modifier.graphicsLayer { alpha = listIn.value }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(buildAnnotatedString { insight.forEach { (s, b) -> if (b) withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.SemiBold)) { append(s) } else append(s) } },
            color = L2.t2, style = TextStyle(fontFamily = Geist, fontSize = 15.sp, lineHeight = 22.5.sp, fontFeatureSettings = TNUM))
        if (byMonth && pickedUnit != null) T("Show ${monthFull(YearMonth.from(pickedUnit.first))} by day", 14, 600, L2.ink, modifier = Modifier.clickable { onMonth(YearMonth.from(pickedUnit.first)) }.padding(vertical = 4.dp)
            .drawUnderline())
    }

    // Where it went.
    val segs = remember(spends) { spends.groupBy { it.categoryKey }.map { (k, v) -> k to v.sumOf { it.amountPaise } }.sortedByDescending { it.second } }
    if (segs.isEmpty()) {
        app.expenseslog.ui.home.EmptyCard(L2I.cal, "Nothing spent", "No spends in this period yet.", null, null) {}
        return
    }
    Column(Modifier.graphicsLayer { alpha = .4f + .6f * listIn.value }) {
        T("Where it went", 17, 600, L2.ink, modifier = Modifier.padding(bottom = 4.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { WhereRing(segs, cat) { onCat(if (cat == it) null else it) } }
        segs.forEachIndexed { i, (k, v) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
            val open = false // B1: a row opens the category's own page; the ring slice only highlights.
            Row(Modifier.fillMaxWidth().clickable { onCategory(k, ringFrom, ringTo) }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(catSoft(k)), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(k)), null, tint = catColor(k), modifier = Modifier.size(18.dp)) }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) { T(Catalog.categoryName(k), 15, 500, L2.ink, maxLines = 1); T(pct(v, total), 13, 400, L2.t3) }
                T(Money.whole(v), 15, 600, L2.ink, num = true)
                Chev()
            }
            if (open) {
                val subs = spends.filter { it.categoryKey == k }.groupBy { it.subcategoryKey }.map { (s, l) -> s to l }.sortedByDescending { (_, l) -> l.sumOf { it.amountPaise } }
                Column(Modifier.padding(start = 50.dp, bottom = 14.dp)) {
                    subs.forEachIndexed { j, (s, l) ->
                        if (j > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFF1F3F5)))
                        Row(Modifier.fillMaxWidth().clickable { onCategory(k, ringFrom, ringTo) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(buildAnnotatedString { withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.Medium)) { append(Catalog.subName(s) ?: "Other") }; append(", ${l.size} " + if (l.size == 1) "spend" else "spends") },
                                Modifier.weight(1f), color = L2.t2, maxLines = 1, style = TextStyle(fontFamily = Geist, fontSize = 14.sp))
                            T(Money.whole(l.sumOf { it.amountPaise }), 14, 500, L2.ink, num = true); Chev()
                        }
                    }
                    Row(Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(L2.iconBg).clickable { onCategory(k, ringFrom, ringTo) }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val c = spends.count { it.categoryKey == k }
                        T("See all $c ${Catalog.categoryName(k)} " + if (c == 1) "spend" else "spends", 15, 500, L2.ink, modifier = Modifier.weight(1f)); Chev()
                    }
                }
            }
        }
    }
}

private fun Modifier.drawUnderline(): Modifier = this.then(androidx.compose.ui.Modifier.drawBehind { drawLine(L2.ink, Offset(0f, size.height - 3.dp.toPx()), Offset(size.width, size.height - 3.dp.toPx()), 1.dp.toPx()) })

/** 8.6 Money in: where it came from by source, and what was paid back (refunds), which isn't income. */
@Composable
private fun MoneyIn(data: SpendData, a: LocalDate, last: LocalDate, period: Period, current: Boolean, onSearch: () -> Unit, onOpenTxn: (Long) -> Unit) {
    val ins = remember(data, a, last) { data.inRange(a, last, data.earns) }
    val back = ins.filter { it.subcategoryKey == "income.refund" }
    val came = ins - back.toSet()
    val total = came.sumOf { it.amountPaise }
    val spent = data.sum(a, last)
    val name = when (period) { Period.WEEK -> "this week"; Period.MONTH -> monthFull(YearMonth.from(a)); Period.YEAR -> "${a.year}"; Period.CUSTOM -> "these days" }
    Column(Modifier.offset(y = (-6).dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(L2.grey).padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.CenterStart) { T("Came in during $name" + if (current) " so far" else "", 15, 500, L2.t2) }
        Rupees56(total)
    }
    if (came.isEmpty() && back.isEmpty()) { app.expenseslog.ui.home.EmptyCard(L2I.down, "Nothing came in", "Salary, refunds and money from people show here when an SMS says so.", null, null) {}; return }
    val bySrc = came.groupBy { it.subcategoryKey }.map { (k, v) -> k to v }.sortedByDescending { (_, v) -> v.sumOf { it.amountPaise } }
    bySrc.firstOrNull()?.let { (k, v) ->
        val left = total - spent
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.SemiBold)) { append(Catalog.subName(k) ?: "Money in") }; append(" was ${pct(v.sumOf { it.amountPaise }, total)} of it.")
            if (left > 0) { append(" After ${Money.whole(spent)} spent, "); withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.SemiBold)) { append(Money.whole(left)) }; append(" is left over.") }
        }, color = L2.t2, style = TextStyle(fontFamily = Geist, fontSize = 15.sp, lineHeight = 22.5.sp, fontFeatureSettings = TNUM))
    }
    if (bySrc.isNotEmpty()) Column {
        T("Where it came from", 17, 600, L2.ink, modifier = Modifier.padding(bottom = 4.dp))
        bySrc.forEachIndexed { i, (k, v) -> SourceRow(Catalog.subName(k) ?: "Money in", pct(v.sumOf { it.amountPaise }, total), null, Money.whole(v.sumOf { it.amountPaise }), i > 0, onSearch) }
    }
    if (back.isNotEmpty()) Column {
        T("Paid back to you", 17, 600, L2.ink)
        T(Money.whole(back.sumOf { it.amountPaise }) + " that people owed you or that shops returned. It isn’t counted as money in.", 13, 400, L2.t2, lh = 1.45f, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
        SourceRow("Refunds", null, back.take(2).mapNotNull { it.counterparty }.joinToString(", ") + ", ${back.size} " + if (back.size == 1) "payment" else "payments", "+" + Money.whole(back.sumOf { it.amountPaise }), false, onSearch)
    }
}

@Composable
private fun SourceRow(name: String, share: String?, sub: String?, amount: String, top: Boolean, onClick: () -> Unit) {
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFDCF3E5)), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.kit.L.CallReceived, null, tint = L2.green, modifier = Modifier.size(18.dp)) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) { T(name, 15, 500, L2.ink); if (share != null) T(share, 13, 400, L2.t3) }
            if (sub != null) T(sub, 13, 400, L2.t3, maxLines = 1)
        }
        T(amount, 15, 600, L2.ink, num = true); Chev()
    }
}
