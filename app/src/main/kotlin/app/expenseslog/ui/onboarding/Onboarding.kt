package app.expenseslog.ui.onboarding

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import app.expenseslog.ui.kit.L
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.R
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.KCard
import app.expenseslog.ui.kit.PillButton
import app.expenseslog.ui.kit.PillStyle
import app.expenseslog.ui.kit.RadioRow
import app.expenseslog.ui.kit.VGap
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KShape
import app.expenseslog.ui.theme.KType

/** Onboarding step as (step, of), drawn as the bar at the top of each set-up screen. Null on Welcome. */
/** B5: the AnimatedContent scope and direction, so a step can slide only its middle content. */
class OnbAnim(val scope: androidx.compose.animation.AnimatedVisibilityScope, val forward: Boolean)
val LocalOnbAnim = androidx.compose.runtime.compositionLocalOf<OnbAnim?> { null }
val LocalOnbProgress = androidx.compose.runtime.staticCompositionLocalOf<Pair<Int, Int>?> { null }
/** Back from an onboarding step, when there is one. */
val LocalOnbBack = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** The Kharcha mark in the 56px grey onboarding icon tile (L2 onboarding structure). */
@Composable
fun KharchaTile(size: Int = 56) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 18f / 56f).dp)).background(Color(0xFFF1F2F4)), contentAlignment = Alignment.Center) {
        app.expenseslog.ui.l2.KharchaMark((size * 32f / 56f).dp)
    }
}

data class ImportState(val found: Int, val fraction: Float, val upTo: String?, val done: Boolean, val accounts: List<Pair<String, Int>>, val cats: List<Pair<String, Int>> = emptyList())

/** L2 PIN pad (1.3, 1.3c), also used to choose a PIN. Keys are the grey circles of the Home header buttons. */
@Composable
fun PinPad(title: String, subtitle: String?, error: String?, onPin: (String) -> Unit, onFingerprint: (() -> Unit)? = null, onForgot: (() -> Unit)? = null, waitLine: String? = null, fails: Int = 0, mark: Boolean = true,
           shake: Int = 0, leaving: Float = 0f, hold: Boolean = false, header: (@Composable () -> Unit)? = null) {
    var pin by remember { mutableStateOf("") }
    val waiting = waitLine != null
    val X = app.expenseslog.ui.l2.L2
    val view = androidx.compose.ui.platform.LocalView.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val calm = app.expenseslog.ui.l2.animationsOff(androidx.compose.ui.platform.LocalContext.current)
    // A8: a wrong PIN shakes the dots three times in 300 ms, then they clear.
    val dx = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(shake) {
        if (shake > 0) {
            app.expenseslog.ui.l2.Haptics.reject(view)
            if (!calm) dx.animateTo(0f, androidx.compose.animation.core.keyframes { durationMillis = 300; 10f at 25; -10f at 75; 8f at 125; -8f at 175; 5f at 225; -3f at 270 })
            pin = ""
        }
    }
    var busy by remember { mutableStateOf(false) }
    val shakeNow by androidx.compose.runtime.rememberUpdatedState(shake)
    app.expenseslog.ui.canvas.CanvasSized { Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding().padding(start = 34.dp, end = 34.dp, top = if (header == null) 60.dp else 14.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (header != null) { header(); VGap(48.dp) }
        // A10: on unlock the ring lifts away while the rest slides down.
        if (mark) app.expenseslog.ui.l2.KharchaMark(48.dp, modifier = Modifier.graphicsLayer { translationY = -60.dp.toPx() * leaving; alpha = 1f - leaving })
        Column(Modifier.weight(1f).graphicsLayer { translationY = 240.dp.toPx() * leaving * leaving; alpha = 1f - leaving }, horizontalAlignment = Alignment.CenterHorizontally) {
        VGap(18.dp)
        app.expenseslog.ui.canvas.T(title, 22, 600, X.ink, ls = -0.02f)
        VGap(10.dp)
        if (waiting) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).clip(RoundedCornerShape(24.dp)).background(X.over.bg).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(L.Clock, null, tint = X.over.fg, modifier = Modifier.size(19.dp)) }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    app.expenseslog.ui.canvas.T("Wrong PIN $fails times", 15, 600, X.ink)
                    androidx.compose.material3.Text(buildAnnotatedString { append("Try again in "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = X.ink)) { append(waitLine!!) }; append(". The wait gets longer after more wrong tries." + if (onFingerprint != null) " Your fingerprint still works." else "") },
                        style = KType.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = X.over.t2)
                }
            }
        } else if (error != null || subtitle != null) app.expenseslog.ui.canvas.T(error ?: subtitle!!, 14, if (error != null) 500 else 400, if (error != null) X.over.fg else X.t2, align = androidx.compose.ui.text.style.TextAlign.Center)
        VGap(18.dp)
        Row(Modifier.graphicsLayer { translationX = dx.value.dp.toPx() }.semantics { contentDescription = "${pin.length} of 4 digits entered" }, horizontalArrangement = Arrangement.spacedBy(18.dp)) { repeat(4) { i -> val on = (i < pin.length || hold) && !waiting
            val fill by androidx.compose.animation.animateColorAsState(if (on) X.ink else Color.Transparent, androidx.compose.animation.core.tween(if (calm) 0 else 90), label = "dot")
            Box(Modifier.size(14.dp).clip(CircleShape).background(fill).border(2.dp, if (on) X.ink else if (error != null) X.over.fg else Color(0xFFB4BAC4), CircleShape)) } }
        if (onForgot != null) { VGap(8.dp); app.expenseslog.ui.canvas.T("Forgot PIN?", 14, 500, X.t2, modifier = Modifier.clip(CircleShape).clickable(onClick = onForgot).padding(horizontal = 14.dp, vertical = 13.dp)) }
        Spacer(Modifier.weight(1f))
        // F5: the fingerprint sits right above the keypad.
        if (onFingerprint != null) { Row(Modifier.height(44.dp).clip(CircleShape).background(X.grey).clickable(onClick = onFingerprint).padding(start = 14.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(L.Fingerprint, null, tint = X.ink, modifier = Modifier.size(18.dp)); app.expenseslog.ui.canvas.T("Use fingerprint", 15, 600, X.ink) }; VGap(18.dp) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) { row.forEach { k ->
                    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val pressed by src.collectIsPressedAsState()
                    val keyBg by androidx.compose.animation.animateColorAsState(when { k.isEmpty() -> Color.Transparent; pressed -> X.grey; else -> Color.Transparent },
                        androidx.compose.animation.core.tween(80), label = "key")
                    Box(Modifier.weight(1f).height(64.dp).graphicsLayer { alpha = if (waiting) .38f else 1f }.clip(CircleShape)
                    .background(keyBg).clickable(interactionSource = src, indication = null, enabled = k.isNotEmpty() && !waiting && !busy && !hold) {
                    app.expenseslog.ui.l2.Haptics.key(view)
                    when (k) { "⌫" -> pin = pin.dropLast(1); else -> if (pin.length < 4) { pin += k; if (pin.length == 4) {
                        // The last dot fills and is seen before the PIN is checked (A10).
                        val p = pin; busy = true
                        scope.launch { if (!calm) kotlinx.coroutines.delay(110); val before = shakeNow; onPin(p); kotlinx.coroutines.delay(48); if (shakeNow == before) pin = ""; busy = false }
                    } } }
                }, contentAlignment = Alignment.Center) {
                    if (k == "⌫") Icon(L.Backspace, "Delete", tint = X.ink, modifier = Modifier.size(24.dp)) else if (k.isNotEmpty()) app.expenseslog.ui.canvas.T(k, 28, 500, X.ink)
                } } }
            }
        }
        }
    } }
}


