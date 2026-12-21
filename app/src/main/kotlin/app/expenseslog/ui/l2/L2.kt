package app.expenseslog.ui.l2

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.ui.canvas.T

/** Language 2 (L2) tokens from the Kharcha L2 canvas (generator kit.py). */
object L2 {
    val ink = Color(0xFF14171C); val t2 = Color(0xFF5A6271); val t3 = Color(0xFF6B7280); val t4 = Color(0xFF8E95A2)
    val line = Color(0xFFECEEF2); val line2 = Color(0xFFE1E4E9); val grey = Color(0xFFF1F2F4); val iconBg = Color(0xFFF3F4F7)
    val orange = Color(0xFFFF6A1F); val green = Color(0xFF14804A); val white = Color.White
    val dotOff = Color(0xFFC5CAD3); val handle = Color(0xFFD5D9DF); val scrim = Color(0x6B14171C)

    class State(val bg: Color, val t2: Color, val dot: Color, val fg: Color)
    val track = State(Color(0xFFE7F4EC), Color(0xFF3F5E4B), Color(0xFF1E9E57), Color(0xFF0E6A33))
    val near = State(Color(0xFFFBF1D6), Color(0xFF6B5418), Color(0xFFF2B705), Color(0xFF7A5500))
    val over = State(Color(0xFFFCE9E6), Color(0xFF7A3A33), Color(0xFFDC3B2F), Color(0xFFB42318))
    val neutral = State(Color(0xFFF1F2F4), Color(0xFF5A6271), Color(0xFF8E95A2), Color(0xFF5A6271))

    /** Brand ring slices (BRAND.md). Light ground uses the darker teal. */
    val ringLight = listOf(Color(0xFFFF6A1F), Color(0xFF0E9E9A), Color(0xFF3D8BFF), Color(0xFFA35CFF))
    val ringDark = listOf(Color(0xFFFF6A1F), Color(0xFF3CC7C2), Color(0xFF3D8BFF), Color(0xFFA35CFF))
    val brandInk = Color(0xFF161412); val cream = Color(0xFFF4F1EE)
}

/** Slice start and sweep, clockwise from 12 o'clock (BRAND.md ring geometry). */
private val Slices = listOf(0f to 132.2f, 144f to 78.1f, 234f to 60.1f, 306f to 42.1f)

/**
 * The category ring in a 100-unit box: centreline radius 29, stroke 22, butt caps.
 * [fan] 0..1 plays the splash "Fan": each slice turns from 12 o'clock into place.
 */
fun DrawScope.kharchaRing(colors: List<Color>, fan: Float = 1f, alpha: Float = 1f, box: Float = size.minDimension, at: Offset = center) {
    val u = box / 100f
    val r = 29f * u; val w = 22f * u
    val tl = Offset(at.x - r, at.y - r); val sz = Size(2 * r, 2 * r)
    Slices.forEachIndexed { i, (start, sweep) ->
        rotate(-start * (1f - fan), pivot = at) {
            drawArc(colors[i], start - 90f, sweep, false, tl, sz, alpha = alpha, style = Stroke(w, cap = StrokeCap.Butt))
        }
    }
}

/** The Kharcha mark (category ring), as used on the PIN pad and the fingerprint sheet. */
@Composable
fun KharchaMark(size: Dp, dark: Boolean = false, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).semantics { contentDescription = "Kharcha" }) { kharchaRing(if (dark) L2.ringDark else L2.ringLight) }
}

/**
 * The Fan splash picture in its 288-unit box: two dotted circles (r 80 and 66), and the ring at 0.68.
 * [fan] 0..1 turns the slices into place, [ring] scales the ring (0.85 → 1 while fanning, 1 → 0.82 on exit).
 */
@Composable
fun FanSplash(dark: Boolean, fan: Float, ring: Float, ringAlpha: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.size(288.dp)) {
        val u = size.minDimension / 288f
        val dash = PathEffect.dashPathEffect(floatArrayOf(3f * u, 5f * u))
        drawCircle(if (dark) L2.cream.copy(alpha = .25f) else L2.brandInk.copy(alpha = .22f), 80f * u, style = Stroke(1f * u, pathEffect = dash))
        drawCircle(L2.orange.copy(alpha = .7f), 66f * u, style = Stroke(1f * u, pathEffect = dash))
        // The 100-unit ring is drawn 128 units wide (scale 1.28), inside the 0.68 "size" group of the 288 box.
        kharchaRing(if (dark) L2.ringDark else L2.ringLight, fan, ringAlpha, box = 128f * u * ring)
    }
}

/** 44px round grey header button (search, back, close). */
@Composable
fun L2RoundButton(icon: ImageVector, label: String, bg: Color = L2.iconBg, size: Int = 44, iconSize: Int = 19, onClick: () -> Unit) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg).clickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = L2.ink, modifier = Modifier.size(iconSize.dp))
    }
}

/** Full-width pill button: ink (main), grey (secondary) or plain text. */
enum class L2Btn { INK, GREY, TEXT }

@Composable
fun L2Button(text: String, style: L2Btn = L2Btn.INK, height: Int = 56, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    val bg = when (style) { L2Btn.INK -> if (enabled) L2.ink else L2.dotOff; L2Btn.GREY -> L2.grey; L2Btn.TEXT -> Color.Transparent }
    val fg = if (style == L2Btn.INK) L2.white else L2.ink
    Box(modifier.height(height.dp).clip(CircleShape).background(bg).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        T(text, 16, 600, fg)
    }
}

/** True when the phone's "Remove animations" is on (animator duration scale 0). */
fun animationsOff(context: android.content.Context): Boolean =
    android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Grey circle with a soft pulsing halo (kh-pulse: 2 s, 0 → 14px ring of ink at 12%). */
@Composable
fun PulseCircle(size: Int, animate: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val t = if (animate) {
        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "pulse")
        inf.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween<Float>(2000, easing = androidx.compose.animation.core.LinearEasing)), label = "p").value
    } else 0f
    // ease-in-out between 0%, 50% and 100%: the halo grows to 14px while fading out, then resets.
    val phase = if (t < .5f) t * 2f else (1f - t) * 2f
    val eased = (1f - kotlin.math.cos(phase * Math.PI.toFloat())) / 2f
    Box(Modifier.size((size + 28).dp), contentAlignment = Alignment.Center) {
        if (animate) Canvas(Modifier.size((size + 28).dp)) {
            val r0 = size.dp.toPx() / 2f
            val grow = 14.dp.toPx() * eased
            drawCircle(L2.ink.copy(alpha = .12f * (1f - eased)), r0 + grow)
        }
        Box(Modifier.size(size.dp).clip(CircleShape).background(L2.grey).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
    }
}

/** Light haptics (A8): a key tap, a tick for each step (budget dial, drag swaps), and a firmer one for a reject. */
object Haptics {
    fun key(v: android.view.View) { v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP) }
    fun tick(v: android.view.View) { v.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 27) android.view.HapticFeedbackConstants.TEXT_HANDLE_MOVE else android.view.HapticFeedbackConstants.CLOCK_TICK) }
    fun lift(v: android.view.View) { v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }
    fun reject(v: android.view.View) { v.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.REJECT else android.view.HapticFeedbackConstants.LONG_PRESS) }
}

/**
 * E1 radio mark (back to 0.10.0): a 22 dp ring. Picked is a 7 dp ink ring around a white centre; unpicked a
 * 2 dp #C5CAD3 ring. A9: the centre fills over 120 ms.
 */
@Composable
fun RadioMark(on: Boolean, modifier: Modifier = Modifier) {
    // Selection C (21 Dec): picked is a filled ink circle with a white tick; unpicked is the grey ring.
    val p by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(140), label = "radio")
    Canvas(modifier.size(22.dp)) {
        val r = size.minDimension / 2f
        if (p < 1f) {
            drawCircle(Color.White, r)
            drawCircle(Color(0xFFC5CAD3), r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
        }
        if (p > 0f) {
            drawCircle(L2.ink.copy(alpha = p), r * (0.6f + 0.4f * p))
            val k = 13.dp.toPx() / 24f
            val o = (size.width - 13.dp.toPx()) / 2f
            val path = androidx.compose.ui.graphics.Path().apply { moveTo(o + 5f * k, o + 12.5f * k); lineTo(o + 9.5f * k, o + 17f * k); lineTo(o + 19f * k, o + 7.5f * k) }
            drawPath(path, Color.White.copy(alpha = p), style = Stroke(3f * k, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

/**
 * Option card, selection C (21 Dec). Picked: #F6F7F9 with a 2 dp rgba(20,23,28,.22) border and a filled ink radio; unpicked: white with a 1 dp #E1E4E9 border. The ring radio sits on the LEFT. Radius 24,
 * padding 18, gap 14; title 16/600, description 13.5/400 at 1.45; chips follow the surface (white on grey,
 * grey on white). [tag] sits above the title ("Now", "Recommended"). A9: the border turns ink at once.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun OptionCard(title: String, desc: String?, on: Boolean, modifier: Modifier = Modifier, chips: List<String> = emptyList(), tag: String? = null,
               leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
    androidx.compose.foundation.layout.Row(
        modifier.fillMaxWidth().clip(shape).background(if (on) Color(0xFFF6F7F9) else Color.White)
            .border(if (on) 2.dp else 1.dp, if (on) Color(0x3814171C) else Color(0xFFE1E4E9), shape)
            .clickable(onClick = onClick).padding(18.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 1.dp)) { RadioMark(on) }
        leading?.invoke()
        androidx.compose.foundation.layout.Column(Modifier.weight(1f), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
            if (tag != null) Box(Modifier.padding(bottom = 4.dp).height(26.dp).clip(CircleShape)
                .background(if (on) Color.White else if (tag == "Recommended") Color(0xFFE7F4EC) else L2.grey).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                T(tag, 13, 600, if (!on && tag == "Recommended") Color(0xFF0E6A33) else L2.ink)
            }
            T(title, 16, 600, L2.ink, lh = 1.3f)
            if (desc != null) androidx.compose.material3.Text(desc, color = L2.t2, style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = 13.5.sp, lineHeight = (13.5f * 1.45f).sp))
            if (chips.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                chips.forEach { c -> Box(Modifier.height(26.dp).clip(CircleShape).background(if (on) Color.White else L2.grey).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(c, 13, 500, L2.t2) } }
            }
        }
    }
}

/** A stacked or split bar's segment: inner edges flat, only the outer ends rounded by [r]. */
fun segShape(i: Int, n: Int, r: Dp): androidx.compose.foundation.shape.RoundedCornerShape {
    val a = if (i == 0) r else 0.dp; val b = if (i == n - 1) r else 0.dp
    return androidx.compose.foundation.shape.RoundedCornerShape(topStart = a, bottomStart = a, topEnd = b, bottomEnd = b)
}
