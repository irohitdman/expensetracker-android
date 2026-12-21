package app.expenseslog.ui.home

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/** Row 14 "Home opening after unlock" (1.4). Set on a cold open and after unlock, used up by the next Home. */
object HomeIntro {
    @Volatile var pending = true
    /** The intro waits for the splash to finish, or it would play out behind it. */
    val splashGone = androidx.compose.runtime.mutableStateOf(false)
}

private const val END = 1700f
/** P6: blocks further down than this share the last slot: they're below the fold, so they mustn't wait. */
private const val MaxRise = 9
private val Rise = CubicBezierEasing(.2f, .8f, .2f, 1f)

/** Times are the canvas times less 0.3 s: Android's own fingerprint prompt plays the tick and slide-away. */
class IntroClock(start: Float) {
    val t = Animatable(start)
    private fun eased(start: Int, dur: Int): Float { val x = ((t.value - start) / dur).coerceIn(0f, 1f); val y = 1f - x; return 1f - y * y * y }
    val spent get() = eased(350, 1100)
    val month get() = eased(450, 1200)
    val bar get() = Rise.transform(((t.value - 520f) / 700f).coerceIn(0f, 1f))
    val rows get() = eased(540, 1000)
    /** Block [i] from the top rises 18 dp and fades in, 70 ms after the one above. */
    fun rise(i: Int): Float = if (t.value >= END) 1f else Rise.transform(((t.value - (60f + 70 * minOf(i, MaxRise))) / 460f).coerceIn(0f, 1f))
    /** Day bar [i] rises from the baseline, left to right (kh-rise: 1 s, 18 ms apart, after 150 ms). */
    fun barRise(i: Int): Float = Rise.transform(((t.value - (150f + 18 * i)) / 1000f).coerceIn(0f, 1f))
    val running get() = t.value < END
}

@Composable
fun rememberIntroClock(ready: Boolean): IntroClock {
    val ctx = LocalContext.current
    val off = remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val c = remember { IntroClock(if (HomeIntro.pending && !off) 0f else END) }
    val readyNow by androidx.compose.runtime.rememberUpdatedState(ready)
    // Keyed on nothing, so a change of [ready] or the splash flag can't cancel the intro half way.
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { readyNow && HomeIntro.splashGone.value }.first { it }
        if (HomeIntro.pending) {
            HomeIntro.pending = false
            if (!off) c.t.animateTo(END, tween(END.toInt(), easing = LinearEasing)) else c.t.snapTo(END)
        } else c.t.snapTo(END)
    }
    return c
}

/** A tap during the animation jumps to the end; the tap still reaches the screen. */
@Composable
fun Modifier.introSkip(c: IntroClock): Modifier {
    val scope = rememberCoroutineScope()
    return pointerInput(c) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (c.running) scope.launch { c.t.snapTo(END) }
        }
    }
}

@Composable
fun Modifier.introRise(c: IntroClock, i: Int): Modifier {
    val px = with(LocalDensity.current) { 18.dp.toPx() }
    return graphicsLayer { val p = c.rise(i); alpha = p; translationY = (1f - p) * px }
}

fun Modifier.introGrow(c: IntroClock): Modifier = graphicsLayer { scaleX = c.bar; transformOrigin = TransformOrigin(0f, .5f) }
