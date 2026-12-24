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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.em
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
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

private fun mon(d: LocalDate) = d.month.getDisplayName(JTextStyle.SHORT, Locale.ENGLISH)
/** BUG-023: "7 – 18 Oct", "28 Sep – 4 Oct", with the year whenever the range isn't this year. [sep] is " – " or " to ". */
internal fun rangeText(a: LocalDate, b: LocalDate, today: LocalDate, sep: String = " – "): String {
    val yr = if (a.year != today.year || b.year != today.year) " ${b.year}" else ""
    return when {
        a == b -> "${a.dayOfMonth} ${mon(a)}" + yr
        a.year == b.year && a.month == b.month -> "${a.dayOfMonth}$sep${b.dayOfMonth} ${mon(b)}$yr"
        a.year == b.year -> "${a.dayOfMonth} ${mon(a)}$sep${b.dayOfMonth} ${mon(b)}$yr"
        else -> "${a.dayOfMonth} ${mon(a)} ${a.year}$sep${b.dayOfMonth} ${mon(b)} ${b.year}"
    }
}
/** "12 days", or "4 months" past two months. */
internal fun rangeLength(a: LocalDate, b: LocalDate): String {
    val n = ChronoUnit.DAYS.between(a, b).toInt() + 1
    if (n <= 62) return if (n == 1) "1 day" else "$n days"
    val m = ChronoUnit.MONTHS.between(YearMonth.from(a), YearMonth.from(b)).toInt() + 1
    return "$m months"
}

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
        else { launch { x.animateTo(target.first, tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }; w.animateTo(target.second.toFloat(), tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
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
                    .clip(CircleShape)
                    // 1.0.1 (Rohit): no ripple. Its grey wash covered the white pill, so the pill seemed to vanish
                    // and come back; the sliding pill is the feedback.
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, role = androidx.compose.ui.semantics.Role.Tab) { onPick(i) }
                    .semantics { selected = on }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    T(s, size, weight, fg, maxLines = 1)
                }
            }
        }
    }
}

/** One bar of the Spending chart. [part] is the picked category's share, drawn in its colour from the bottom. */
internal class BarD(val v: Long, val fut: Boolean, val before: Boolean = false, val label: String, val strong: Boolean, val today: Boolean, val part: Long? = null, val desc: String, val click: (() -> Unit)?)

/** How [SpendBars] sits on its card. Home draws the same chart on its tinted card, rising with its own intro. */
internal class BarLook(val rest: Color = Color(0xFFB1B8C3), val stub: Color = Color(0xFFD5D9E0), val ground: Color = L2.grey, val text: Color = L2.t2, val rise: ((Int) -> Float)? = null)

/** F14 (16 Dec): bar height on a square-root scale, so the biggest day is the tallest and small days stay readable. */
internal fun sqrtBar(v: Long, max: Long, full: Float): Float = if (v <= 0L) 0f else maxOf(8f, full * kotlin.math.sqrt(v.toDouble() / max.coerceAtLeast(1L)).toFloat())

/**
 * The one day chart (Home, Spending, category pages). F14: square-root scale, no cap and no dashed average line
 * (the average is written above the chart). A day with a spend is at least 8 dp, a day with none a 3 dp stub,
 * days still to come a white 2 dp stub, today in orange.
 */
@Composable
internal fun SpendBars(bars: List<BarD>, picked: Int?, catColor: Color?, gap: Int, radius: Int, animKey: Any, look: BarLook = BarLook(), height: Int = 84, labels: Boolean = true) {
    val calm = animationsOff(LocalContext.current)
    val grow = remember(animKey) { Animatable(if (calm) 1f else 0f) }
    // A1: on a new period the bars cross-fade and grow in 300 ms.
    LaunchedEffect(animKey) { grow.animateTo(1f, tween(300, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) }
    val past = bars.filter { !it.fut && !it.before }
    val max = (past.maxOfOrNull { it.v } ?: 0L).coerceAtLeast(1L)
    val full = height * 80f / 88f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(height.dp), horizontalArrangement = Arrangement.spacedBy(gap.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEachIndexed { i, b ->
                val stub = b.fut || b.v <= 0L
                val h = when { b.fut -> 2f; b.v <= 0L -> 3f; else -> sqrtBar(b.v, max, full) }
                val dimmed = picked != null || catColor != null
                val bg = when { b.fut -> Color.White; picked == i -> L2.ink; b.today && catColor == null && b.v > 0 -> L2.orange; b.v <= 0L -> look.stub; dimmed -> L2.handle; else -> look.rest }
                val stagger = look.rise?.invoke(i) ?: ((grow.value * (1f + bars.size * .006f)) - i * .006f).coerceIn(0f, 1f)
                Box(Modifier.weight(1f).fillMaxHeight().then(if (b.click != null) Modifier.clickable(onClick = b.click) else Modifier).semantics { contentDescription = b.desc }, contentAlignment = Alignment.BottomCenter) {
                    val barBg by androidx.compose.animation.animateColorAsState(bg, tween(200), label = "bar")
                    Box(Modifier.fillMaxWidth().height(h.dp).graphicsLayer { scaleY = if (stub) 1f else stagger; alpha = if (look.rise != null) 1f else .3f + .7f * grow.value; transformOrigin = TransformOrigin(.5f, 1f) }
                        .clip(RoundedCornerShape(if (stub) (h / 2).dp else radius.dp)).background(barBg), contentAlignment = Alignment.BottomCenter) {
                        if (catColor != null && b.part != null && b.part > 0 && b.v > 0) Box(Modifier.fillMaxWidth().fillMaxHeight((sqrtBar(b.part, max, full) / h).coerceIn(0f, 1f)).background(catColor))
                    }
                }
            }
        }
        if (labels) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
            bars.forEachIndexed { i, b -> T(b.label, 12, if (b.strong || picked == i) 600 else 400, if (b.strong || picked == i) L2.ink else look.text, align = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f).wrapContentWidth(unbounded = true)) }
        }
    }
}

/** "Each day" on the left and "Average ₹X" on the right, above every day chart (F14: the average is text, not a line). */
@Composable
internal fun ChartHead(left: String, avg: Long?, color: Color = L2.t2) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
    T(left, 13, 400, color, modifier = Modifier.weight(1f))
    if (avg != null) Text(buildAnnotatedString { append("Average "); withStyle(SpanStyle(color = L2.ink, fontWeight = FontWeight.SemiBold)) { append(Money.whole(avg)) } },
        color = color, style = TextStyle(fontFamily = Geist, fontSize = 13.sp, fontFeatureSettings = TNUM))
}

/** The ring of "Where it went": r 40, stroke 14 in a 100 box, drawn 184 wide, small gaps. */
@Composable
internal fun WhereRing(segs: List<Pair<String, Long>>, focus: String?, dim: Int = 184, onPick: (String) -> Unit) {
    val total = segs.sumOf { it.second }.coerceAtLeast(1L)
    val top = focus ?: segs.firstOrNull()?.first
    val calm = animationsOff(LocalContext.current)
    val sweep = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(900, easing = CubicBezierEasing(.45f, 0f, .2f, 1f))) }
    Box(Modifier.padding(top = if (dim < 184) 6.dp else 12.dp, bottom = if (dim < 184) 10.dp else 16.dp).size(dim.dp), contentAlignment = Alignment.Center) {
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
        Period.WEEK -> rangeText(a, b, today)
        Period.MONTH -> monthFull(YearMonth.from(a)) + " " + a.year
        Period.YEAR -> "${a.year}"
        Period.CUSTOM -> rangeText(a, b, today)
    }
    val canPrev = data.earliest?.let { a.isAfter(it) } ?: false
    fun shift(n: Long) { reset(); anchor = when (period) { Period.WEEK -> anchor.plusWeeks(n); Period.MONTH -> YearMonth.from(anchor).plusMonths(n).let { if (it == YearMonth.from(today)) today else it.atEndOfMonth() }; Period.YEAR -> anchor.plusYears(n); Period.CUSTOM -> anchor } }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T("Spending", 30, 600, L2.ink, ls = -0.03f, lh = 1.1f, modifier = Modifier.weight(1f))
                Segmented(listOf("Spends", "Money in"), if (moneyIn) 1 else 0, 32, 13, 600, false, if (moneyIn) L2.green else L2.ink) { moneyIn = it == 1; reset() }
            }
            Segmented(listOf("Week", "Month", "Year"), when (period) { Period.WEEK -> 0; Period.MONTH -> 1; Period.YEAR -> 2; Period.CUSTOM -> -1 }, 38, 14, 500, true, modifier = Modifier.fillMaxWidth()) {
                reset(); period = listOf(Period.WEEK, Period.MONTH, Period.YEAR)[it]; anchor = today
            }
            if (period == Period.CUSTOM) Row(Modifier.fillMaxWidth().offset(y = (-10).dp), horizontalArrangement = Arrangement.Center) {
                // 8.3 to 8.5: the custom range as an ink pill; × goes back to this month.
                Row(Modifier.height(36.dp).clip(CircleShape).background(L2.ink), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.fillMaxHeight().clickable { picker = true }.padding(start = 14.dp, end = 6.dp).semantics { contentDescription = rangeText(a, b, today, " to ") + ", " + rangeLength(a, b) + ". Pick dates" },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(L2I.cal, null, tint = Color.White, modifier = Modifier.size(14.dp)); T(rangeText(a, b, today) + " · " + rangeLength(a, b), 14, 500, Color.White, num = true)
                    }
                    Box(Modifier.size(36.dp).clip(CircleShape).clickable { reset(); period = Period.MONTH; anchor = today }.semantics { contentDescription = "Back to the month" }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0x29FFFFFF)), contentAlignment = Alignment.Center) { Icon(L2I.close, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                    }
                }
            } else Row(Modifier.fillMaxWidth().offset(y = (-10).dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = canPrev) { shift(-1) }.semantics { contentDescription = "Previous period" }, contentAlignment = Alignment.Center) {
                    Icon(L2I.back, null, tint = if (canPrev) L2.t2 else Color(0xFFD5D9E0), modifier = Modifier.size(18.dp)) }
                Row(Modifier.weight(1f).wrapContentWidth().height(36.dp).clip(CircleShape).clickable { picker = true }.padding(horizontal = 12.dp).semantics { contentDescription = "$title. Pick dates" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    T(title, 16, 600, L2.ink); Icon(L2I.cal, null, tint = L2.t3, modifier = Modifier.size(14.dp))
                }
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = !current) { shift(1) }.semantics { contentDescription = "Next period" }, contentAlignment = Alignment.Center) {
                    Icon(L2I.chev, null, tint = if (!current) L2.t2 else Color(0xFFD5D9E0), modifier = Modifier.size(18.dp)) }
            }
            if (moneyIn) MoneyIn(data, a, last, period, current, onSearch, onOpenTxn)
            else MoneyOut(data, period, a, b, last, today, current, picked, cat, { picked = it }, { cat = it }, onOpenTxn, onCategory,
                EmptyActions({ picker = true }, { reset(); period = Period.MONTH; anchor = today }, { onAdd(if (b.isBefore(today)) b else today) })) { m -> reset(); period = Period.MONTH; anchor = if (m == YearMonth.from(today)) today else m.atEndOfMonth() }
        }
    }
    if (picker) DatePickerSheet(a, last, today, data.earliest, { picker = false }) { x, y -> from = x; to = y; reset(); period = Period.CUSTOM; picker = false }
}

@Composable
private fun MoneyOut(
    data: SpendData, period: Period, a: LocalDate, b: LocalDate, last: LocalDate, today: LocalDate, current: Boolean, picked: Int?, cat: String?,
    onPick: (Int?) -> Unit, onCat: (String?) -> Unit, onOpenTxn: (Long) -> Unit, onCategory: (String, LocalDate, LocalDate) -> Unit, empty: EmptyActions, onMonth: (YearMonth) -> Unit,
) {
    // BUG-022 (8.7, 8.7b): a range with nothing spent gets one designed card, never ₹0 tiles or a "biggest day".
    if (picked == null && cat == null && data.sum(a, last) == 0L) { EmptyRange(data, period, a, b, today, current, empty); return }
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
            label = when (period) { Period.WEEK -> if (current) "Spent this week" else "Spent that week"; Period.CUSTOM -> "Spent " + rangeText(a, b, today, " to "); else -> "Spent in $periodName" + if (current) " so far" else "" }
            chip = null
            cmp = if (data.earliest != null && !data.earliest.isAfter(prevA)) compare(total, data.sum(prevA, prevB), prevWord) else null
        }
    }

    // 1.0.2 (Spending story): the total and its bars sit on the page, no grey card.
    Column(Modifier.offset(y = (-4).dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.CenterStart) {
                if (chip != null) Row(Modifier.height(32.dp).clip(CircleShape).background(L2.ink).clickable { onPick(null); onCat(null) }.padding(start = 14.dp, end = 10.dp).semantics { contentDescription = "Back to the whole period" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { T(chip, 14, 500, Color.White); Icon(L2I.close, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                else T(label, 15, 500, L2.t2)
            }
            Rupees56(catTotal ?: total)
            Box(Modifier.padding(top = 6.dp).heightIn(min = 20.dp)) { if (cmp != null) BoldLine(cmp.first, cmp.second) }
        }
        // F14: "Each day" and the average as text above the square-root chart.
        val pastBars = bars.filter { !it.fut && !it.before }
        val avg = if (pastBars.isEmpty()) null else (if (cat != null) pastBars.sumOf { it.part ?: 0L } else pastBars.sumOf { it.v }) / pastBars.size
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartHead(if (byMonth) "Each month" else "Each day", avg?.takeIf { it > 0 })
            SpendBars(bars, picked, cat?.let { catColor(it) }, if (units.size <= 7) 10 else if (units.size <= 12) 6 else 3, if (units.size <= 12) 7 else 3, period to a)
        }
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

    // 21 Dec story layout (Spending-Week/Month/Year): Where it went, Who you paid most, then the repeats.
    val segs = remember(spends) { spends.groupBy { it.categoryKey }.map { (k, v) -> k to v.sumOf { it.amountPaise } }.sortedByDescending { it.second } }
    if (segs.isEmpty()) return
    val months = (YearMonth.from(last).monthValue - YearMonth.from(a).monthValue + 1).coerceAtLeast(1)
    // 1.0.2: the centre says something new: how many categories, or for a year what an average month costs.
    val centreBig: String; val centreSub: String
    if (period == Period.YEAR && pickedUnit == null) { centreBig = Money.compact(total / months); centreSub = "a month" }
    else { centreBig = "${segs.size}"; centreSub = if (segs.size == 1) "category" else "categories" }
    val word = when {
        pickedUnit != null && byMonth -> monthFull(YearMonth.from(pickedUnit.first))
        pickedUnit != null -> "the day"
        period == Period.WEEK -> "the week"
        period == Period.MONTH -> "your " + monthFull(YearMonth.from(a))
        period == Period.YEAR -> "${a.year}"
        else -> "these days"
    }
    val unitWord = when { pickedUnit != null && byMonth -> "month"; period == Period.WEEK -> "week"; period == Period.MONTH -> "month"; period == Period.YEAR -> "year"; else -> "period" }
    val reps = remember(data, last, period, pickedUnit) { if (pickedUnit == null && (period == Period.MONTH || period == Period.YEAR)) findRepeats(data, last) else emptyList() }
    Column(Modifier.graphicsLayer { alpha = .4f + .6f * listIn.value }.padding(top = 30.dp), verticalArrangement = Arrangement.spacedBy(64.dp)) {
        WhereItWent(segs, total, centreBig, centreSub, word) { k -> onCategory(k, ringFrom, ringTo) }
        if (byMonth && pickedUnit != null) T("Show ${monthFull(YearMonth.from(pickedUnit.first))} by day", 14, 600, L2.ink, modifier = Modifier.offset(y = (-40).dp).clickable { onMonth(YearMonth.from(pickedUnit.first)) }.padding(vertical = 4.dp).drawUnderline())
        if (reps.isEmpty()) EndStrip { WhoYouPaid(spends, total, segs, unitWord, true, onOpenTxn) }
        else {
            WhoYouPaid(spends, total, segs, unitWord, false, onOpenTxn)
            EndStrip { Repeats(reps, period == Period.YEAR, a, last, today, total, onOpenTxn) }
        }
    }
}

/** 1.0.2: one sentence that carries on from what came before: ink for the point, grey for the detail. */
@Composable
private fun Bridge(text: androidx.compose.ui.text.AnnotatedString) = Text(text, Modifier.fillMaxWidth(),
    style = TextStyle(fontFamily = Geist, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.025).em, lineHeight = 32.sp, color = L2.ink, fontFeatureSettings = TNUM))

private val BridgeGrey = Color(0xFF8E95A2)

/** 1.0.2: the end of Spending, a grey strip with a torn top edge like the receipts at the end of Home. It runs edge to edge and to the bottom. */
@Composable
private fun EndStrip(content: @Composable ColumnScope.() -> Unit) {
    val bg = Color(0xFFF3F5F8)
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(Modifier.layout { m, c ->
        val side = 22.dp.roundToPx(); val under = (140.dp + nav).roundToPx()
        val p = m.measure(c.copy(minWidth = c.maxWidth + 2 * side, maxWidth = c.maxWidth + 2 * side))
        layout(c.maxWidth, (p.height - under).coerceAtLeast(0)) { p.place(-side, 0) }
    }) {
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val step = 13.4.dp.toPx(); val path = androidx.compose.ui.graphics.Path()
            path.moveTo(0f, size.height); var x = 0f
            while (x < size.width) { path.lineTo(x + step / 2, 0f); path.lineTo(x + step, size.height); x += step }
            path.close(); drawPath(path, bg)
        }
        Column(Modifier.fillMaxWidth().background(bg).padding(start = 22.dp, end = 22.dp, top = 38.dp, bottom = 170.dp + nav), content = content)
    }
}

/** Where it went: the 156 dp ring (r96 in a 232 box, stroke 30, small gaps), its centre, and every category. */
@Composable
private fun WhereItWent(segs: List<Pair<String, Long>>, total: Long, centreBig: String, centreSub: String, word: String, onOpen: (String) -> Unit) {
    // Two or more categories under 3% share one grey "Other" slice; each slice is drawn at least 3% of the circle.
    val small = segs.filter { it.second * 100 < total * 3 }
    val slices: List<Pair<String?, Long>> = if (small.size >= 2) segs.filter { it !in small }.map { it.first as String? to it.second } + (null to small.sumOf { it.second }) else segs.map { it.first as String? to it.second }
    val calm = animationsOff(LocalContext.current)
    val sweep = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(900, easing = CubicBezierEasing(.45f, 0f, .2f, 1f))) }
    // Angles: every slice at least 3% (10.8°, Rohit 21 Dec), the rest shared out by size. The list keeps true percentages.
    val minSw = 10.8f
    val raw = slices.map { it.second * 360f / total.coerceAtLeast(1) }
    val boost = raw.sumOf { (minSw - it).coerceAtLeast(0f).toDouble() }.toFloat()
    val big = raw.filter { it > minSw }.sum().coerceAtLeast(1f)
    val sweeps = raw.map { if (it <= minSw) minSw else it - boost * it / big }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1.0.2: a sentence in place of the "Where it went" label. One big category is named alone; else the top two, with their dots.
        val first = segs[0]; val second = segs.getOrNull(1)
        Bridge(buildAnnotatedString {
            fun dot(k: String) { withStyle(SpanStyle(color = catColor(k), fontSize = 17.sp)) { append("\u25CF\u00A0") } }
            if (second == null || first.second * 2 >= total) {
                append(Catalog.categoryName(first.first) + " took most of it")
                withStyle(SpanStyle(color = BridgeGrey)) { append(", " + pct(first.second, total) + " of " + word + ".") }
            } else {
                append("Most of it went on "); dot(first.first); append(Catalog.categoryName(first.first).replace(" ", "\u00A0")); append(" and "); dot(second.first); append(Catalog.categoryName(second.first).replace(" ", "\u00A0"))
                withStyle(SpanStyle(color = BridgeGrey)) { append(", " + pct(first.second + second.second, total) + " of " + word + ".") }
            }
        })
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.padding(vertical = 4.dp).size(156.dp).pointerInput(slices) {
                    detectTapGestures { p ->
                        val dx = p.x - size.width / 2f; val dy = p.y - size.height / 2f
                        val ang = ((Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f) % 360f + 360f) % 360f
                        var acc = 0f
                        for ((i, sw) in sweeps.withIndex()) { if (ang < acc + sw) { slices[i].first?.let(onOpen); break }; acc += sw }
                    }
                }.semantics { contentDescription = "Categories: " + segs.joinToString(", ") { Catalog.categoryName(it.first) + " " + pct(it.second, total) } }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val u = size.width / 232f; val r = 96f * u; val w = 30f * u
                        val tl = Offset(center.x - r, center.y - r); val sz = Size(2 * r, 2 * r)
                        val gap = if (slices.size > 1) 3f / (2 * Math.PI.toFloat() * 96f) * 360f else 0f
                        var at = -90f
                        slices.forEachIndexed { i, (k, _) ->
                            val sw = sweeps[i] * sweep.value
                            drawArc(if (k == null) Color(0xFFB1B8C3) else catColor(k), at, (sw - gap).coerceAtLeast(.1f), false, tl, sz, style = Stroke(w, cap = StrokeCap.Butt))
                            at += sw
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(centreBig, when { centreBig.length <= 6 -> 24; centreBig.length == 7 -> 22; else -> 20 }, 600, L2.ink, ls = -0.02f, lh = 1.1f, maxLines = 1) // longer amounts step down so they clear the ring
                        T(centreSub, 12, 400, L2.t2, maxLines = 1)
                    }
                }
                if (small.size >= 2) {
                    val names = small.map { Catalog.categoryName(it.first) }
                    T("Other is " + (if (names.size == 2) names.joinToString(" and ") else names.dropLast(1).joinToString(", ") + " and " + names.last()) + ", " + pct(small.sumOf { it.second }, total) + " together", 13, 400, L2.t2, align = TextAlign.Center)
                }
            }
            Column {
                segs.forEachIndexed { i, (k, v) ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { onOpen(k) }.padding(vertical = 6.dp).semantics(mergeDescendants = true) { contentDescription = Catalog.categoryName(k) + ", " + Money.whole(v) + ", " + pct(v, total) },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(catSoft(k)), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(k)), null, tint = app.expenseslog.ui.kit.catInk(k), modifier = Modifier.size(18.dp)) }
                        T(Catalog.categoryName(k), 15, 500, L2.ink, maxLines = 1, modifier = Modifier.weight(1f))
                        T(pct(v, total), 14, 400, L2.t2, align = TextAlign.End, modifier = Modifier.width(44.dp))
                        T(Money.fit(v, 10), 15, 600, L2.ink, num = true, align = TextAlign.End, maxLines = 1, modifier = Modifier.width(84.dp))
                    }
                }
            }
        }
    }
}

private fun payeeName(t: TransactionEntity) = t.counterparty?.takeIf { it.isNotBlank() } ?: Ledger.title(t)
private fun countWord(cat: String, n: Int) = when (cat) { "food", "shopping" -> if (n == 1) "order" else "orders"; "transport" -> if (n == 1) "ride" else "rides"; else -> if (n == 1) "payment" else "payments" }

/**
 * Who you paid most (A1, 24 Dec): a sentence that picks up from the top category, then the top 5 on a card,
 * two lines a row with the share under each amount. Opens to 10 at most; the rest are counted underneath.
 * [onStrip] when this is the end of the page: the card turns white on the grey strip.
 */
@Composable
private fun WhoYouPaid(spends: List<TransactionEntity>, total: Long, segs: List<Pair<String, Long>>, unitWord: String, onStrip: Boolean, onOpenTxn: (Long) -> Unit) {
    val people = remember(spends) { spends.groupBy { payeeName(it) }.map { (n, l) -> Triple(n, l, l.sumOf { it.amountPaise }) }.sortedByDescending { it.third } }
    if (people.isEmpty()) return
    var open by remember(spends) { mutableStateOf(false) }
    val top = people.take(10)
    val shown = if (open) top else top.take(5)
    val card = if (onStrip) Color.White else L2.grey
    val tile = if (onStrip) Color(0xFFF3F5F8) else Color.White
    fun catOf(l: List<TransactionEntity>) = l.groupBy { it.categoryKey }.maxByOrNull { it.value.sumOf { t -> t.amountPaise } }!!.key
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val p1 = people[0]; val p2 = people.getOrNull(1)
        val topCat = segs.firstOrNull()?.first
        val catSpend = segs.firstOrNull()?.second ?: 0L
        Bridge(buildAnnotatedString {
            when {
                p2 == null -> { append("All of it went to " + p1.first); withStyle(SpanStyle(color = BridgeGrey)) { append(".") } }
                topCat != null && catOf(p1.second) == topCat && p1.third * 2 >= catSpend && segs.size > 1 -> {
                    append(Catalog.categoryName(topCat) + " was mostly " + p1.first + ".")
                    withStyle(SpanStyle(color = BridgeGrey)) { append(" With " + p2.first + ", " + pct(p1.third + p2.third, total) + " of the " + unitWord + ".") }
                }
                else -> {
                    append(p1.first + " and " + p2.first + " got the most")
                    withStyle(SpanStyle(color = BridgeGrey)) { append(", " + pct(p1.third + p2.third, total) + " of the " + unitWord + ".") }
                }
            }
        })
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(card).padding(horizontal = 18.dp, vertical = 4.dp)) {
            shown.forEachIndexed { i, (n, l, v) ->
                val cat = catOf(l)
                val count = "${l.size} ${countWord(cat, l.size)}"
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE3E5EA)))
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { onOpenTxn(l.maxByOrNull { it.amountPaise }!!.id) }.padding(vertical = 10.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "$n, ${Catalog.categoryName(cat)}, $count, ${Money.whole(v)}, ${pct(v, total)} of the $unitWord" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(tile), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(cat)), null, tint = app.expenseslog.ui.kit.catInk(cat), modifier = Modifier.size(18.dp)) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(n, 15, 500, L2.ink, maxLines = 1); T(Catalog.categoryName(cat) + " · " + count, 13, 400, L2.t2, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T(Money.fit(v, 9), 15, 600, L2.ink, num = true); T(pct(v, total), 13, 400, L2.t2)
                    }
                }
            }
        }
        if (top.size > 5) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(card).clickable { open = !open }.semantics { contentDescription = if (open) "Show the top 5" else "Show ${top.size - 5} more" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            T(if (open) "Show the top 5" else "Show ${top.size - 5} more", 15, 600, L2.ink); Spacer(Modifier.width(6.dp)); Chev(down = !open, tint = L2.t4)
        }
        val others = people.size - shown.size
        if (others > 0) T("$others " + (if (others == 1) "other got " else "others got ") + Money.whole(total - shown.sumOf { it.third }) + if (others == 1) "." else " between them.",
            13, 400, Color(0xFF6B7280), align = TextAlign.Center, modifier = Modifier.fillMaxWidth().offset(y = (-4).dp))
    }
}

/** One payment that goes out every month: the same payee in each of the last 3 months, at about the same amount. */
private class Repeat(val name: String, val amount: Long, val last: TransactionEntity, val next: LocalDate)

private fun findRepeats(data: SpendData, upTo: LocalDate): List<Repeat> {
    val m0 = YearMonth.from(upTo)
    val months = (0..3).map { m0.minusMonths(it.toLong()) }
    val recent = data.spends.filter { YearMonth.from(Ledger.day(it)) in months && !Ledger.day(it).isAfter(upTo) }
    return recent.groupBy { payeeName(it) }.mapNotNull { (n, l) ->
        val byM = l.groupBy { YearMonth.from(Ledger.day(it)) }
        if (byM.values.any { it.size > 2 }) return@mapNotNull null // daily shops (Swiggy) are not repeats
        // In the two months before, and this month too unless its day hasn't come yet.
        val prev = listOf(m0.minusMonths(1), m0.minusMonths(2))
        if (prev.any { byM[it] == null }) return@mapNotNull null
        val amounts = byM.values.map { v -> v.sumOf { it.amountPaise } }
        val mid = amounts.sorted()[amounts.size / 2]
        if (amounts.any { kotlin.math.abs(it - mid) * 5 > mid }) return@mapNotNull null
        val last = l.maxByOrNull { it.occurredAt }!!
        Repeat(n, byM[m0]?.sumOf { it.amountPaise } ?: last.amountPaise, last, Ledger.day(last).plusMonths(1))
    }.sortedByDescending { it.amount }
}

/** "₹4,296 goes out every month, before anything else.": a split bar, the next repeat, See all. */
@Composable
private fun Repeats(reps: List<Repeat>, year: Boolean, a: LocalDate, last: LocalDate, today: LocalDate, total: Long, onOpenTxn: (Long) -> Unit) {
    if (reps.isEmpty()) return
    val sum = reps.sumOf { it.amount }
    val monthTotal = if (year) total / (YearMonth.from(last).monthValue - YearMonth.from(a).monthValue + 1).coerceAtLeast(1) else total
    if (monthTotal <= 0) return
    val rest = (monthTotal - sum).coerceAtLeast(0)
    val p = Math.round(sum * 100.0 / (sum + rest).coerceAtLeast(1)).toInt()
    var all by remember(reps) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Bridge(buildAnnotatedString { append(Money.whole(sum) + " leaves on its own every month"); withStyle(SpanStyle(color = BridgeGrey)) { append(", before you spend a rupee.") } })
            T("${reps.size} payment" + (if (reps.size == 1) " repeats" else "s repeat") + ". That leaves " + Money.whole(rest) + " for everything else" + (if (year) " in an average month." else "."), 15, 400, L2.t2, lh = 1.5f)
        }
        Column {
            Row(Modifier.fillMaxWidth().height(28.dp).semantics { contentDescription = "Repeat payments ${Money.whole(sum)}, $p%. Everything else ${Money.whole(rest)}." }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.weight(sum.toFloat().coerceAtLeast(1f)).fillMaxHeight().clip(app.expenseslog.ui.l2.segShape(0, if (rest > 0) 2 else 1, 6.dp)).background(L2.ink))
                if (rest > 0) Box(Modifier.weight(rest.toFloat()).fillMaxHeight().clip(app.expenseslog.ui.l2.segShape(1, 2, 6.dp)).background(Color(0xFFD5D9E0)))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                BoldLine("$p%", " repeats", size = 13); T("${100 - p}% everything else", 13, 400, L2.t2)
            }
            val upcoming = reps.filter { !it.next.isBefore(today) }.minByOrNull { it.next }
            val list = if (all) reps.sortedBy { it.next } else listOfNotNull(upcoming ?: reps.first())
            list.forEachIndexed { i, r ->
                Box(Modifier.padding(top = if (i == 0) 14.dp else 0.dp).fillMaxWidth().height(1.dp).background(Color(0xFFE3E5EA)))
                Row(Modifier.fillMaxWidth().clickable { onOpenTxn(r.last.id) }.padding(top = 16.dp, bottom = if (all) 14.dp else 0.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(r.last.categoryKey)), null, tint = L2.ink, modifier = Modifier.size(19.dp)) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        T(r.name, 16, 600, L2.ink, ls = -0.01f, maxLines = 1)
                        T(if (!r.next.isBefore(today)) "Next one, on " + dShort(r.next) else "Last one, on " + dShort(Ledger.day(r.last)), 13, 400, L2.t3)
                    }
                    T(Money.whole(r.amount), 17, 600, L2.ink, ls = -0.01f, num = true)
                }
            }
        }
        if (reps.size > 1) Row(Modifier.padding(top = 4.dp).fillMaxWidth().height(48.dp).clip(CircleShape).background(Color.White).clickable { all = !all }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            T(if (all) "Show less" else "See all ${reps.size} repeats", 15, 600, L2.ink); Spacer(Modifier.width(6.dp)); Chev(down = !all, tint = L2.ink)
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

internal class EmptyActions(val pickDates: () -> Unit, val thisMonth: () -> Unit, val add: () -> Unit)

/** 8.7 before the first spend, 8.7b nothing spent in a range: grey card, icon tile, title, one line, two actions. */
@Composable
private fun EmptyRange(data: SpendData, period: Period, a: LocalDate, b: LocalDate, today: LocalDate, current: Boolean, act: EmptyActions) {
    val before = data.earliest == null || b.isBefore(data.earliest)
    val name = when (period) {
        Period.MONTH -> monthFull(YearMonth.from(a)) + if (a.year != today.year) " ${a.year}" else ""
        Period.YEAR -> "${a.year}"
        else -> rangeText(a, b, today, " to ")
    }
    val title = when {
        before -> "Nothing from $name"
        period == Period.WEEK && current -> "No spends this week yet"
        period == Period.MONTH && current -> "No spends in $name yet"
        period == Period.CUSTOM || period == Period.WEEK -> "No spends from $name"
        else -> "No spends in $name"
    }
    val text = when {
        before && data.earliest != null -> "Kharcha has your spends from ${data.earliest.dayOfMonth} ${data.earliest.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH)} ${data.earliest.year}, the oldest it has. These dates are before that."
        before -> "Nothing has been added yet. Spends show here once your bank sends an SMS or you add one."
        else -> "No bank SMS for a payment in these days, and nothing added by hand. Paid cash somewhere?"
    }
    Column(Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(L2.grey).padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(Color.White), contentAlignment = Alignment.Center) { Icon(L2I.cal, null, tint = L2.t2, modifier = Modifier.size(28.dp)) }
        T(title, 22, 600, L2.ink, ls = -0.02f, lh = 1.2f, align = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        T(text, 15, 400, L2.t2, lh = 1.45f, align = TextAlign.Center)
        Column(Modifier.padding(top = 10.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            @Composable fun Btn(label: String, ink: Boolean, onClick: () -> Unit) = Box(Modifier.fillMaxWidth().height(if (ink) 52.dp else 48.dp).clip(CircleShape).background(if (ink) L2.ink else Color.White).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
                T(label, if (ink) 16 else 15, 600, if (ink) Color.White else L2.ink)
            }
            if (before) { Btn("Pick other dates", true, act.pickDates); if (!current) Btn("Back to this month", false, act.thisMonth) }
            else { Btn("Add a spend", true, act.add); Btn("Pick other dates", false, act.pickDates) }
        }
    }
}
