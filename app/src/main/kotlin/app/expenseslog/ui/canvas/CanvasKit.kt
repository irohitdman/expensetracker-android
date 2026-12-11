package app.expenseslog.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnStatus
import app.expenseslog.data.TxnType
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.theme.Geist
import app.expenseslog.ui.theme.TEXT_SCALE
import app.expenseslog.ui.theme.TNUM

/** Colours and pieces shared by the screens built from the 0.8.5 canvas. */
object C {
    // L2 neutrals (0.10.0): white page, ink #14171C, grey #F1F2F4 cards, cool greys for text and lines.
    val ground = Color(0xFFFFFFFF); val white = Color.White; val ink = Color(0xFF14171C)
    val t2 = Color(0xFF5A6271); val t3 = Color(0xFF6B7280); val line = Color(0xFFECEEF2); val line2 = Color(0xFFF1F2F4)
    val orange = Color(0xFFFF6A1F); val rust = Color(0xFF14171C); val debit = Color(0xFF14171C); val credit = Color(0xFF14804A)
    val upBg = Color(0xFFFCE9E6); val upFg = Color(0xFFB42318); val downBg = Color(0xFFE7F4EC); val downFg = Color(0xFF0E6A33)
    val neutralBg = Color(0xFFF1F2F4); val neutralFg = Color(0xFF5A6271); val track = Color(0xFFEEF0F3); val barOff = Color(0xFFF1F2F4)
    val soft = Color(0xFFF1F2F4); val disabled = Color(0xFFE6E9EE); val ring = Color(0xFFC5CAD3)
}

/** The canvas sizes are exact, so these screens undo the app-wide 0.9 text scale. */
@Composable
fun CanvasSized(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale / TEXT_SCALE), content = content)
}

/**
 * Canvas text. Numbers ([num]) follow the app-wide amount rule (P5): one line, never wrapped or split,
 * full Indian grouping and tabular digits; when the amount doesn't fit it shrinks step by step down to
 * [minSize] (by default a little over half the size), with no short forms like ₹1.18L.
 */
@Composable
fun T(text: String, size: Int, weight: Int = 400, color: Color = C.ink, ls: Float = 0f, num: Boolean = false, maxLines: Int = Int.MAX_VALUE,
      align: TextAlign? = null, lh: Float? = null, modifier: Modifier = Modifier, minSize: Int? = null) {
    if (num) {
        val min = (minSize ?: maxOf(11, (size * .5f).toInt())).coerceAtMost(size)
        androidx.compose.foundation.text.BasicText(
            text, modifier, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
            style = TextStyle(fontFamily = Geist, fontSize = size.sp, fontWeight = FontWeight(weight), letterSpacing = ls.em, color = color, textAlign = align ?: TextAlign.Unspecified,
                lineHeight = if (lh != null) lh.em else TextStyle.Default.lineHeight, fontFeatureSettings = TNUM),
            autoSize = if (min < size) androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = min.sp, maxFontSize = size.sp, stepSize = (if (size >= 40) 4 else 1).sp) else null,
        )
        return
    }
    Text(
        text, modifier, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align,
        style = TextStyle(fontFamily = Geist, fontSize = size.sp, fontWeight = FontWeight(weight), letterSpacing = ls.em,
            lineHeight = if (lh != null) (size * lh).sp else TextStyle.Default.lineHeight, fontFeatureSettings = null),
    )
}

/** White card: hairline plus (for the big cards) the soft drop shadow. */
fun Modifier.ccard(radius: Int, lifted: Boolean = false, edge: Color = Color(0x0D161412), edgeW: Dp = 1.dp): Modifier {
    val s = RoundedCornerShape(radius.dp)
    // L2: cards are grey fills, no hairline or shadow.
    return this.clip(s).background(Color(0xFFF1F2F4))
}

@Composable
fun Hero(rupees: String, size: Int = 44, rupeeSize: Int = 24) {
    Row(verticalAlignment = Alignment.Top) {
        T("₹", rupeeSize, 500, C.t2, modifier = Modifier.padding(top = 2.dp, end = 2.dp))
        T(rupees, size, 600, ls = -0.04f, num = true, lh = 1.05f)
    }
}

@Composable
fun StatusChip(c: ChipData, height: Int = 26, size: Int = 12) {
    Box(Modifier.height(height.dp).clip(CircleShape).background(c.bg).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
        T(c.text, size, 600, c.fg, maxLines = 1)
    }
}
class ChipData(val text: String, val bg: Color, val fg: Color)

fun chipVs(diffPaise: Long, what: String): ChipData = when {
    diffPaise > 0 -> ChipData("↑ " + Money.whole(diffPaise) + " vs " + what, C.upBg, C.upFg)
    diffPaise < 0 -> ChipData("↓ " + Money.whole(-diffPaise) + " vs " + what, C.downBg, C.downFg)
    else -> ChipData("Same as $what", C.line2, C.t2)
}

/** "₹6.6k", "₹3.8L", "₹920". */
fun shortRupees(paise: Long): String {
    val r = Math.round(paise / 100.0)
    fun one(v: Double) = "%.1f".format(v).removeSuffix(".0")
    return when { r >= 100000 -> "₹" + one(r / 100000.0) + "L"; r >= 1000 -> "₹" + one(r / 1000.0) + "k"; else -> "₹$r" }
}
fun kfmt(paise: Long): String {
    val r = Math.round(paise / 100.0); if (r == 0L) return ""
    return if (r < 1000) "$r" else "%.1f".format(r / 1000.0).removeSuffix(".0") + "k"
}

/** Donut (148 box, radius 56, stroke 18, 2-unit gaps) with a label and total in the middle. */
@Composable
fun Ring(segs: List<Pair<Color, Long>>, label: String, total: String, modifier: Modifier = Modifier) {
    Box(modifier.size(148.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / 148f; val r = 56f * u; val w = 18f * u
            val tl = Offset(center.x - r, center.y - r); val sz = Size(2 * r, 2 * r)
            drawCircle(C.line2, r, style = Stroke(w))
            val sum = segs.sumOf { it.second }.toFloat().coerceAtLeast(1f); var a = -90f
            val gap = if (segs.size > 1) (2f / (2 * Math.PI.toFloat() * 56f)) * 360f else 0f
            segs.forEach { (c, v) -> val sw = v / sum * 360f; drawArc(c, a, (sw - gap).coerceAtLeast(.1f), false, tl, sz, style = Stroke(w, cap = StrokeCap.Butt)); a += sw }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { T(label, 12, 400, C.t3); T(total, 20, 600, ls = -0.02f, num = true) }
    }
}

/** "1:42 PM · Food · Ordering in", with the payment mode on Spending lists. */
fun rowMeta(t: TransactionEntity, lead: String = Dates.time(t.occurredAt), mode: String? = null): String {
    val notCounted = t.status == TxnStatus.IGNORED || t.type == TxnType.TRANSFER
    val parts = when {
        notCounted -> listOf(lead, "Not counted")
        t.isCredit -> listOf(lead, Catalog.subName(t.subcategoryKey)?.takeIf { it != "Other" } ?: "Money in")
        else -> listOfNotNull(lead, Catalog.categoryName(t.categoryKey), Catalog.subName(t.subcategoryKey))
    }
    return (parts + listOfNotNull(mode)).joinToString(" · ")
}

@Composable
fun TxRowC(t0: TransactionEntity, meta: String, divider: Boolean, scale: Float = 1f, onClick: () -> Unit) {
    val t = if (scale < 1f) t0.copy(amountPaise = Math.round(t0.amountPaise * scale / 100.0) * 100) else t0
    val dim = t.status == TxnStatus.IGNORED || t.type == TxnType.TRANSFER
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (t.isCredit && !dim) IconDisc(L.CallReceived, C.downBg, C.credit, 40) else CatIcon(t.categoryKey, 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T(Ledger.title(t), 15, 600, if (dim) C.t3 else C.ink, maxLines = 1)
                T(meta, 13, 400, C.t2, maxLines = 1)
            }
            T(if (dim) Money.format(t.amountPaise) else Ledger.amountText(t), 16, 600, if (dim) C.t3 else if (t.isCredit) C.credit else C.debit, num = true)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}

@Composable
fun IconDisc(icon: ImageVector, bg: Color, fg: Color, size: Int, iconSize: Int = 20, radius: Int? = null) {
    Box(Modifier.size(size.dp).clip(if (radius != null) RoundedCornerShape(radius.dp) else CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(iconSize.dp))
    }
}

@Composable
fun TxCard(items: List<TransactionEntity>, meta: (TransactionEntity) -> String, onOpen: (Long) -> Unit, scale: Float = 1f) {
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().ccard(24).padding(horizontal = 16.dp, vertical = 4.dp)) {
        items.forEachIndexed { i, t -> TxRowC(t, meta(t), i < items.lastIndex, scale) { onOpen(t.id) } }
    }
}

@Composable
fun TodayPill() = Box(Modifier.height(24.dp).clip(CircleShape).background(C.ink).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { T("Today", 12, 600, C.white) }

@Composable
fun Tile(k: String, v: String, sub: String, modifier: Modifier = Modifier, color: Color = C.ink) {
    Column(modifier.ccard(22).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        T(k, 13, 400, C.t2, maxLines = 1); T(v, 22, 600, color, -0.02f, true, 1); T(sub, 12, 400, C.t3, maxLines = 1)
    }
}


/** Sheet title block from the boards: 22/600 title, 14 sub line, 44 round close. */
@Composable
fun CSheetHead(title: String, sub: String?, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            T(title, 22, 600, ls = -0.02f)
            if (sub != null) T(sub, 14, 400, Color(0xFF5A6271))
        }
        Box(Modifier.size(44.dp).clip(CircleShape).background(C.line2).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
            Icon(L.Close, "Close", tint = C.ink, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun CRadio(title: String, sub: String?, on: Boolean, onClick: () -> Unit, divider: Boolean = true) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            app.expenseslog.ui.l2.RadioMark(on) // E1: the ring sits on the left again
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T(title, 16, 500)
                if (sub != null) T(sub, 13, 400, C.t3)
            }
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line2))
    }
}

@Composable
fun CButton(text: String, enabled: Boolean = true, height: Int = 54, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height.dp).clip(CircleShape).background(if (enabled) C.ink else C.disabled).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        T(text, 16, 600, C.white)
    }
}

/** 50x30 switch from the boards (L2: ink when on). */
@Composable
fun CSwitch(on: Boolean, onChange: (Boolean) -> Unit) = app.expenseslog.ui.l2.L2Switch(on, onChange)
