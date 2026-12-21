package app.expenseslog.ui.l2

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/**
 * Drag-and-drop list (P3, boards 10.3 and 10.4). The lifted row follows the finger with a slight lift and
 * shadow, the rows it passes slide aside (150 ms), there is a haptic tick on lift and on each swap, and
 * the new order is handed to [onReorder] once, on drop. Rows are keyed by id, so the gesture stays on the
 * row it started on. Drag starts at once from the grip (44 dp area) or after a long press anywhere on a row.
 *
 * [row] gets the item, whether it is lifted, the grip modifier and the long-press modifier for the whole row.
 */
@Composable
fun <T> ReorderColumn(
    items: List<T>, key: (T) -> String, onReorder: (List<String>) -> Unit, modifier: Modifier = Modifier,
    row: @Composable (item: T, lifted: Boolean, grip: Modifier, longPress: Modifier) -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val keys = items.map(key)
    // While dragging (and until the saved order comes back from the database) this order wins.
    var order by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(keys) { if (order != null && order == keys) order = null }
    val shown = order?.let { o -> items.sortedBy { o.indexOf(key(it)).let { i -> if (i < 0) Int.MAX_VALUE else i } } } ?: items
    val shownNow by rememberUpdatedState(shown)
    val keysNow by rememberUpdatedState(keys)
    val onReorderNow by rememberUpdatedState(onReorder)
    var dragKey by remember { mutableStateOf<String?>(null) }
    var off by remember { mutableFloatStateOf(0f) }
    var rowH by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }

    fun start(k: String) {
        if (dragKey != null || settling) return
        order = shownNow.map(key); dragKey = k; off = 0f
        Haptics.lift(view)
    }
    fun move(dy: Float) {
        val k = dragKey ?: return
        val o = (order ?: return).toMutableList()
        var i = o.indexOf(k); if (i < 0) return
        var y = off + dy
        val h = rowH.takeIf { it > 0f } ?: return
        while (y > h / 2 && i < o.lastIndex) { o.add(i + 1, o.removeAt(i)); i++; y -= h; Haptics.tick(view) }
        while (y < -h / 2 && i > 0) { o.add(i - 1, o.removeAt(i)); i--; y += h; Haptics.tick(view) }
        order = o; off = y
    }
    fun drop() {
        if (dragKey == null) return
        settling = true
        scope.launch {
            animate(off, 0f, animationSpec = tween(150, easing = FastOutSlowInEasing)) { v, _ -> off = v }
            val o = order
            dragKey = null; settling = false
            if (o != null && o != keysNow) onReorderNow(o) else order = null
        }
    }

    Column(modifier.fillMaxWidth()) {
        shown.forEachIndexed { idx, item ->
            val k = key(item)
            key(k) {
                val lifted = dragKey == k
                val slide = remember { Animatable(0f) }
                val last = remember { intArrayOf(-1) }
                LaunchedEffect(idx) {
                    val was = last[0]; last[0] = idx
                    if (was >= 0 && was != idx && dragKey != k && rowH > 0f) { slide.snapTo((was - idx) * rowH); slide.animateTo(0f, tween(150, easing = FastOutSlowInEasing)) }
                }
                val grip = Modifier.pointerInput(k) {
                    detectDragGestures(onDragStart = { start(k) }, onDragEnd = { drop() }, onDragCancel = { drop() }) { c, d -> c.consume(); move(d.y) }
                }
                val long = Modifier.pointerInput(k) {
                    detectDragGesturesAfterLongPress(onDragStart = { start(k) }, onDragEnd = { drop() }, onDragCancel = { drop() }) { c, d -> c.consume(); move(d.y) }
                }
                Box(
                    Modifier.zIndex(if (lifted) 1f else 0f).onSizeChanged { if (rowH == 0f || lifted) rowH = it.height.toFloat() }
                        .graphicsLayer {
                            translationY = if (lifted) off else slide.value
                            val lift = if (lifted) 1f else 0f
                            scaleX = 1f + .02f * lift; scaleY = 1f + .02f * lift
                            shadowElevation = 12.dp.toPx() * lift
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp); clip = false
                            ambientShadowColor = Color(0x3314171C); spotShadowColor = Color(0x3314171C)
                        },
                ) { row(item, lifted, grip, long) }
            }
        }
    }
}
