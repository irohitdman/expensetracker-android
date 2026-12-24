package app.expenseslog.ui.kit

import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.contentDescription
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KShape
import app.expenseslog.ui.theme.KType

/** Icon names stored on categories, as the app draws them. Also the choices in "New category". */
val IconChoices = listOf("pets", "receipt", "gift", "plane", "sparkle", "tag", "card", "phone", "home", "health", "shopping", "fun")

fun iconVector(name: String): ImageVector = when (name) {
    "food" -> L.Restaurant
    "transport" -> L.DirectionsCar
    "shopping" -> L.ShoppingBag
    "bills" -> L.Bolt
    "fun" -> L.SmartDisplay
    "health" -> L.FavoriteBorder
    "home" -> L.Home
    "personal" -> L.PersonOutline
    "income" -> L.CallReceived
    "transfer" -> L.SwapHoriz
    "pets" -> L.Pets
    "receipt" -> L.ReceiptLong
    "gift" -> L.CardGiftcard
    "plane" -> L.Flight
    "sparkle" -> L.AutoAwesome
    "tag" -> L.Sell
    "card" -> L.CreditCard
    "phone" -> L.PhoneAndroid
    else -> L.QuestionMark
}

/** Soft background for a category colour (the designs pair e.g. #0E7F7C with #DBF3F2). */
fun softOf(color: Color): Color = Color(
    red = 1f - (1f - color.red) * 0.15f,
    green = 1f - (1f - color.green) * 0.15f,
    blue = 1f - (1f - color.blue) * 0.15f,
)

fun catColor(key: String): Color = if (key == "uncategorized") Color(0xFF5A6271) else Color(app.expenseslog.data.CategoryColors.display(Catalog.color(key)))
/** 21 Dec: the colour for a category's glyph on its tile. Food's teal is #077A6B there (4.65:1 on mint). */
fun catInk(key: String): Color = catColor(key).let { if (it == Color(0xFF09A48F)) Color(0xFF077A6B) else it }
fun catSoft(key: String): Color = if (key == "uncategorized") Color(0xFFF1F2F4) else app.expenseslog.data.CategoryColors.tint(Catalog.color(key))?.let { Color(it) } ?: softOf(catColor(key))
/** Category colour for text (a darker shade of the Bright colour). */
fun catText(key: String): Color = if (key == "uncategorized") Color(0xFF5A6271) else Color(app.expenseslog.data.CategoryColors.text(Catalog.color(key)))

/** Lucide icon for a payment mode's icon name. */
fun modeIconVector(icon: String): ImageVector = when (icon) {
    "banknote" -> L.Banknote
    "qr-code" -> L.QrCode
    "credit-card" -> L.CreditCard
    "landmark" -> L.Landmark
    "wallet" -> L.Wallet
    "repeat" -> L.Repeat
    "gift" -> L.CardGiftcard
    "ticket" -> L.Ticket
    "coins" -> L.Coins
    "smartphone" -> L.Smartphone
    "piggy-bank" -> L.PiggyBank
    "store" -> L.Store
    else -> L.Wallet
}

/** 22dp ink badge with a white mode icon and a 2dp white ring. */
@Composable
fun ModeBadge(modeKey: String, modifier: Modifier = Modifier) {
    val m = app.expenseslog.data.PaymentModes.byKey(modeKey)
    Box(
        modifier.size(22.dp).clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape).background(K.ink)
            .semantics { contentDescription = m.name },
        contentAlignment = Alignment.Center,
    ) { Icon(modeIconVector(m.icon), null, tint = Color.White, modifier = Modifier.size(11.dp)) }
}

/** Round category icon: soft fill and coloured glyph in cards; [solid] (colour fill, white glyph) when it sits on the page. */
@Composable
fun CatIcon(categoryKey: String, size: Dp = 44.dp, ring: Boolean = false, solid: Boolean = false) {
    val color = catColor(categoryKey)
    Box(
        Modifier.size(size).clip(CircleShape).background(if (solid && categoryKey != "uncategorized") color else catSoft(categoryKey))
            .then(if (ring) Modifier.border(2.dp, K.accent, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(iconVector(Catalog.icon(categoryKey)), null, tint = if (solid && categoryKey != "uncategorized") Color.White else catInk(categoryKey), modifier = Modifier.size(size * 0.45f))
    }
}

/** White card with the A2 hairline and soft shadow. */
@Composable
fun KCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(KShape.card)
            .background(K.card)
            .padding(padding),
        content = content,
    )
}

/** 44dp white circle with an icon, used in top bars. */
@Composable
fun CircleButton(icon: ImageVector, label: String, onClick: () -> Unit, bg: Color = Color(0xFFF3F4F7), dot: Boolean = false) {
    Box(Modifier.size(44.dp)) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, tint = K.ink, modifier = Modifier.size(20.dp)) }
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(9.dp).clip(CircleShape).background(K.accent))
    }
}

/** L2 pushed-screen header (30 Nov rule): back, then the title left-aligned at 22/600, optional action on the right. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, action: (@Composable () -> Unit)? = null, backIcon: ImageVector = L.ArrowBack) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) CircleButton(if (backIcon == L.ArrowBack) app.expenseslog.ui.l2.L2I.back else backIcon, "Back", onBack)
        app.expenseslog.ui.canvas.CanvasSized { app.expenseslog.ui.canvas.T(title, 22, 600, K.ink, ls = -0.02f, maxLines = 1, modifier = Modifier.weight(1f)) }
        if (action != null) action()
    }
}

enum class PillStyle { DARK, LIGHT, OUTLINE, DANGER, ORANGE }

@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: PillStyle = PillStyle.DARK, enabled: Boolean = true, height: Dp = 54.dp, leading: ImageVector? = null) {
    val (bg, fg) = when (style) {
        PillStyle.DARK -> K.ink to Color.White
        PillStyle.LIGHT -> Color(0xFFF1F2F4) to K.ink
        PillStyle.OUTLINE -> Color.White to K.ink
        PillStyle.DANGER -> K.danger to Color.White
        PillStyle.ORANGE -> K.accent to Color.White
    }
    Row(
        modifier.height(height).clip(KShape.pill).background(if (enabled) bg else bg.copy(alpha = 0.35f))
            .then(if (style == PillStyle.OUTLINE) Modifier.border(1.dp, K.ring, KShape.pill) else Modifier)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = fg, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = KType.button, color = fg, maxLines = 1)
    }
}

/** Small rounded chip; [selected] turns it ink. */
@Composable
fun Chip(text: String, onClick: () -> Unit, selected: Boolean = false, bg: Color = K.chip, fg: Color = K.ink2, ringColor: Color? = null, leading: ImageVector? = null, height: Dp = 36.dp, trailing: ImageVector? = null) {
    Row(
        Modifier.height(height).clip(KShape.pill).background(if (selected) K.ink else bg)
            .then(if (ringColor != null && !selected) Modifier.border(1.5.dp, ringColor, KShape.pill) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = if (selected) Color.White else fg, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = KType.chip.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = if (selected) Color.White else fg, maxLines = 1)
        if (trailing != null) { Spacer(Modifier.width(4.dp)); Icon(trailing, null, tint = if (selected) Color.White else fg, modifier = Modifier.size(15.dp)) }
    }
}

/** "Food › Eating out" chip in the category's colours. */
@Composable
fun CategoryChip(categoryKey: String, subKey: String?, onClick: () -> Unit) {
    Chip(Catalog.label(categoryKey, subKey), onClick, bg = catSoft(categoryKey), fg = catColor(categoryKey), height = 32.dp)
}

@Composable
fun SmsTag() {
    Text("SMS", style = KType.tiny, color = K.text3, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(K.chip).padding(horizontal = 6.dp, vertical = 1.dp))
}

/** 44dp icon, title over meta, signed amount on the right. */
@Composable
fun TxnRow(
    categoryKey: String,
    title: String,
    meta: String,
    amount: String,
    amountColor: Color,
    sms: Boolean,
    onClick: () -> Unit,
    divider: Boolean = true,
    dim: Boolean = false,
    /** Payment mode badge on the category icon (payment-mode spec, rows = B). */
    modeKey: String? = null,
    /** Geist Mono amount (trial screens only). */
    mono: Boolean = false,
) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                CatIcon(categoryKey)
                if (modeKey != null) ModeBadge(modeKey, Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = KType.rowMedium, color = if (dim) K.text3 else K.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(meta, style = KType.meta, color = K.text3, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (sms) { Spacer(Modifier.width(6.dp)); SmsTag() }
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(amount, style = if (mono) KType.amountMono else KType.amount, color = if (dim) K.hint else amountColor)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
    }
}

@Composable
fun KSwitch(checked: Boolean, onChange: (Boolean) -> Unit) = app.expenseslog.ui.l2.L2Switch(checked, onChange)

/** E1: the radio everywhere is the 0.10.0 ring (7 dp ink ring when picked, 2 dp grey ring when not). */
@Composable
fun RadioDot(selected: Boolean) = app.expenseslog.ui.l2.RadioMark(selected)

@Composable
fun RadioRow(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit, divider: Boolean = true) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioDot(selected)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = KType.rowMedium, color = K.ink)
                if (subtitle != null) Text(subtitle, style = KType.meta, color = K.text3)
            }
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
    }
}

/** L2 tick box: ink when ticked. */
@Composable
fun CheckBox(checked: Boolean) {
    Box(
        Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(if (checked) Color(0xFF14171C) else Color.White)
            .then(if (!checked) Modifier.border(2.dp, Color(0xFFC5CAD3), RoundedCornerShape(7.dp)) else Modifier),
        contentAlignment = Alignment.Center,
    ) { if (checked) Icon(app.expenseslog.ui.l2.L2I.check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
}

/** One step or screen sliding in from the right, or back from the left when [forward] is false. */
fun <S> androidx.compose.animation.AnimatedContentTransitionScope<S>.pushPop(forward: Boolean): androidx.compose.animation.ContentTransform {
    val spec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(ScreenSlideMs, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    val dir = if (forward) 1 else -1
    // A4: the new screen comes in full width; the one underneath moves only 30%.
    return if (forward) androidx.compose.animation.slideInHorizontally(spec) { it } togetherWith androidx.compose.animation.slideOutHorizontally(spec) { -it * 3 / 10 }
    else (androidx.compose.animation.slideInHorizontally(spec) { -it * 3 / 10 } togetherWith androidx.compose.animation.slideOutHorizontally(spec) { it }).apply { targetContentZIndex = -1f }
}

const val ScreenSlideMs = 400

/** Short messages shown by [ToastHost]: they slide up from the bottom and back down. */
object AppToast {
    class Item(val text: String, val long: Boolean, val onUndo: (() -> Unit)? = null, val millis: Long = 4000, val action: String = "Undo")
    val current = kotlinx.coroutines.flow.MutableStateFlow<Item?>(null)
    fun show(text: String, long: Boolean = false) { current.value = Item(text, long) }
    /** A7: every toast stays 4 s; Undo is there for as long as the toast is. */
    fun showUndo(text: String, millis: Long = 4000, onUndo: () -> Unit) { current.value = Item(text, true, onUndo, millis) }
    /** F4: a toast that asks something, with its own action word. */
    fun showAction(text: String, action: String, millis: Long = 6000, onAction: () -> Unit) { current.value = Item(text, true, onAction, millis, action) }
    fun dismiss() { current.value = null }
    /** 21 Dec: set by AppRoot; with no bottom nav the toast sits 16 dp above the gesture area. */
    val navShown = kotlinx.coroutines.flow.MutableStateFlow(true)
}

@Composable
fun ToastHost(modifier: Modifier = Modifier) {
    val item by AppToast.current.collectAsState()
    val nav by AppToast.navShown.collectAsState()
    var text by remember { mutableStateOf("") }
    var undo by remember { mutableStateOf<(() -> Unit)?>(null) }
    var action by remember { mutableStateOf("Undo") }
    LaunchedEffect(item) {
        val shown = item ?: return@LaunchedEffect
        text = shown.text
        undo = shown.onUndo
        action = shown.action
        kotlinx.coroutines.delay(shown.millis)
        AppToast.current.compareAndSet(shown, null)
    }
    // 1.0.1 (Rohit: "it's instant"): the toast rises 48 dp on a soft spring while it fades in, so it lifts a
    // touch past its spot and settles back. It leaves quicker, sinking 16 dp as it fades. No scaling (E0).
    // With animations off it only fades.
    val calm = app.expenseslog.ui.l2.animationsOff(androidx.compose.ui.platform.LocalContext.current)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val rise = with(density) { 48.dp.roundToPx() }
    val sink = with(density) { 16.dp.roundToPx() }
    val enter = if (calm) androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)) else
        androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 380f, visibilityThreshold = androidx.compose.ui.unit.IntOffset.VisibilityThreshold)) { rise } +
        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
    val outEase = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val exit = if (calm) androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) else
        androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(220, easing = outEase)) { sink } +
        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180, easing = outEase))
    androidx.compose.animation.AnimatedVisibility(
        item != null, modifier.navigationBarsPadding().imePadding().padding(start = 24.dp, end = 24.dp, bottom = if (nav) 14.dp + 68.dp + 12.dp else 16.dp),
        enter = enter, exit = exit,
    ) {
        // B14: one compact pill for every toast, sized to its content and centred, 12 dp above the nav.
        val u = undo
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
        Row(Modifier.widthIn(max = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp - 48.dp).defaultMinSize(minHeight = 44.dp)
                .shadow(8.dp, shape, ambientColor = Color(0x2614171C), spotColor = Color(0x2614171C))
                .clip(shape).background(Color(0xEB14171C)).padding(start = 18.dp, end = if (u != null) 4.dp else 18.dp)
                .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp), fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                color = Color.White, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).padding(vertical = 6.dp))
            if (u != null) Box(Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clip(KShape.pill).clickable { AppToast.dismiss(); u() }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Text(action, maxLines = 1, style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Color.White.copy(alpha = .8f))
            }
        }
    }
}

private class SheetEntry(content: @Composable ColumnScope.() -> Unit, onDismiss: () -> Unit, locals: androidx.compose.runtime.CompositionLocalContext) {
    var content by mutableStateOf(content)
    var onDismiss by mutableStateOf(onDismiss)
    var locals by mutableStateOf(locals)
    var closing by mutableStateOf(false)
}

private val LocalSheets = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.snapshots.SnapshotStateList<SheetEntry>> { error("SheetHost missing") }

/**
 * Hosts every [KSheet], so a sheet can play its slide-down after the screen stops asking for it.
 * Most sheets close by flipping a state flag, which would otherwise remove them with no animation.
 */
@Composable
fun SheetHost(content: @Composable () -> Unit) {
    val entries = remember { androidx.compose.runtime.mutableStateListOf<SheetEntry>() }
    androidx.compose.runtime.CompositionLocalProvider(LocalSheets provides entries) {
        content()
        entries.forEach { e -> androidx.compose.runtime.key(e) { HostedSheet(e) { entries.remove(e) } } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostedSheet(e: SheetEntry, onGone: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(e.closing) {
        if (e.closing) try { state.hide() } finally { onGone() }
    }
    ModalBottomSheet(
        onDismissRequest = { if (e.closing) onGone() else e.onDismiss() },
        sheetState = state,
        shape = KShape.sheet,
        containerColor = Color.White,
        scrimColor = Color(0x6B14171C),
        dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(40.dp, 4.dp).clip(KShape.pill).background(Color(0xFFD5D9DF))) },
        // E0: Material's own back handling shrinks the sheet as you swipe. Turn it off and close on Back
        // ourselves, so the sheet only slides down.
        properties = androidx.compose.material3.ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        androidx.activity.compose.BackHandler { if (e.closing) onGone() else e.onDismiss() }
        // F1a: the screen's locals are the main window's. The ones tied to a window must be this sheet's own,
        // or a focused field here thinks its window has no focus and Compose never draws the caret.
        val window = androidx.compose.ui.platform.LocalWindowInfo.current
        val view = androidx.compose.ui.platform.LocalView.current
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        val toolbar = androidx.compose.ui.platform.LocalTextToolbar.current
        androidx.compose.runtime.CompositionLocalProvider(e.locals) { androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalWindowInfo provides window,
            androidx.compose.ui.platform.LocalView provides view,
            androidx.compose.ui.platform.LocalFocusManager provides focus,
            androidx.compose.ui.platform.LocalSoftwareKeyboardController provides keyboard,
            androidx.compose.ui.platform.LocalTextToolbar provides toolbar,
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 16.dp), content = e.content)
        } }
    }
}

/** Bottom sheet in the app's shape: rounded top, white, title row with a close button. */
@Composable
fun KSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val sheets = LocalSheets.current
    val locals = androidx.compose.runtime.currentCompositionLocalContext
    val entry = remember { SheetEntry(content, onDismiss, locals) }
    androidx.compose.runtime.SideEffect { entry.content = content; entry.onDismiss = onDismiss; entry.locals = locals }
    androidx.compose.runtime.DisposableEffect(Unit) {
        sheets.add(entry)
        onDispose { entry.closing = true }
    }
}

@Composable
fun SheetHeader(title: String, subtitle: String?, onClose: () -> Unit) {
    Box(Modifier.padding(top = 4.dp, bottom = 12.dp)) { app.expenseslog.ui.canvas.CanvasSized { app.expenseslog.ui.l2.L2SheetHead(title, subtitle, onClose) } }
}

@Composable
fun RowScope.Gap(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun VGap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun Caption(text: String, color: Color = K.text3, align: TextAlign = TextAlign.Start, modifier: Modifier = Modifier, style: TextStyle = KType.meta) =
    Text(text, style = style, color = color, textAlign = align, modifier = modifier)
