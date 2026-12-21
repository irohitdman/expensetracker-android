package app.expenseslog.ui.tocheck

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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.expenseslog.data.LedgerRepository
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.catText
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2Button
import app.expenseslog.ui.l2.L2Header
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.l2.L2RoundButton

private class Handled(val t: TransactionEntity, val no: Boolean, val saved: String?)

private fun ready(t: TransactionEntity) = t.categoryKey != "uncategorized" && (t.subcategoryKey != null || Catalog.subs(t.categoryKey).isEmpty())

private val Green = Color(0xFF0E6A33)
private val Red = Color(0xFFB42318)

/**
 * 5.10 To check, F18 swipe to sort (20 Dec): one grey card per spend with no buttons. Swipe right approves
 * (green panel), swipe left is Not a spend (red panel); the icon gets a white circle only past the commit
 * point and an early release springs back. A card missing its category can't be swiped right: it asks one
 * question with suggestion chips. Tap a card for the full spend. The swipe is taught in onboarding (2.6), not here.
 */
@Composable
fun ToCheckScreen(vm: KharchaViewModel, pending: List<TransactionEntity>, manual: Boolean = false, onChangeTime: () -> Unit = {}, onOpen: (Long) -> Unit, onBack: () -> Unit) = CanvasSized {
    val handled = remember { mutableStateListOf<Handled>() }
    var picking by remember { mutableStateOf<TransactionEntity?>(null) }
    val handledIds = handled.map { it.t.id }.toSet()
    val open = if (manual) emptyList() else pending.filter { it.id !in handledIds }
    val total = open.sumOf { it.amountPaise }
    val all by vm.txns.collectAsState()
    // Suggestions: the subcategories used most, overall and per category.
    val usage = remember(all) { all.filter { it.subcategoryKey != null && it.categoryKey != "uncategorized" && !it.isCredit }.groupingBy { it.categoryKey to it.subcategoryKey!! }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
    fun undo(h: Handled) { handled.remove(h); vm.undo(h.t.id) }
    fun toast(h: Handled) {
        val what = if (h.no) "Not a spend" else "Approved"
        val path = if (h.no) "" else ", " + (h.saved ?: Catalog.categoryName(h.t.categoryKey) + (Catalog.subName(h.t.subcategoryKey)?.let { " › $it" } ?: ""))
        app.expenseslog.ui.kit.AppToast.showUndo("$what, " + Ledger.title(h.t) + " " + Money.whole(h.t.amountPaise) + path, 4500) { undo(h) }
    }
    fun approve(t: TransactionEntity) { val h = Handled(t, false, null); handled.add(0, h); vm.approve(t.id, t.categoryKey, t.subcategoryKey, false); toast(h) }
    fun no(t: TransactionEntity) { val h = Handled(t, true, null); handled.add(0, h); vm.notSpending(t.id, LedgerRepository.NotSpending.NOT_EXPENSE, false); toast(h) }
    fun file(t: TransactionEntity, cat: String, sub: String?) {
        // A chip files the spend, as the board's chips do: approved with that category.
        val h = Handled(t, false, Catalog.categoryName(cat) + (Catalog.subName(sub)?.let { " › $it" } ?: "")); handled.add(0, h); vm.approve(t.id, cat, sub, false); toast(h)
    }

    if (open.isEmpty()) {
        val prefs = (androidx.compose.ui.platform.LocalContext.current.applicationContext as app.expenseslog.ExpensesApp).prefs
        when {
            manual -> CentredEnd("Reminders", "Manual mode", { Box(Modifier.size(46.dp).clip(CircleShape).background(L2.iconBg), contentAlignment = Alignment.Center) { Icon(L2I.clock, null, tint = L2.ink, modifier = Modifier.size(22.dp)) } },
                "Nothing yet", "Your daily reminder to add spends comes at ${app.expenseslog.ui.settings.timeLabel(prefs.reminderMinutes)}.",
                "Kharcha doesn’t read SMS in this mode, so only your reminder shows here.", "Change the time", onChangeTime, onBack)
            handled.isNotEmpty() -> CentredEnd("To check", "Nothing waiting", { Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF1E9E57)), contentAlignment = Alignment.Center) { Icon(L2I.check, null, tint = Color.White, modifier = Modifier.size(22.dp)) } },
                "All caught up", "${handled.size} handled · " + Money.whole(handled.filter { !it.no }.sumOf { it.t.amountPaise }) + " added to spending", "New spends will show up as notifications.", null, {}, onBack)
            else -> CentredEnd("To check", "Nothing waiting", { Box(Modifier.size(46.dp).clip(CircleShape).background(L2.iconBg), contentAlignment = Alignment.Center) { Icon(L2I.bell, null, tint = L2.ink, modifier = Modifier.size(20.dp)) } },
                "Nothing to check", "Every spend from your bank SMS is sorted.", "Ones you swipe away from a notification wait here.", null, {}, onBack)
        }
        return@CanvasSized
    }

    val readyCount = open.count { ready(it) }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 32.dp)) {
            L2Header("To check", "${open.size} spend" + (if (open.size == 1) "" else "s") + ", " + Money.whole(total) + (if (readyCount > 0) " · $readyCount ready to approve" else ""), close = false, onBack = onBack)
            Spacer(Modifier.height(20.dp))
            open.forEach { t ->
                androidx.compose.runtime.key(t.id) {
                    Box(Modifier.padding(bottom = 10.dp)) {
                        SwipeCard(t, vm, usage, onOpen = { onOpen(t.id) }, onPick = { picking = t }, onFile = { c, s -> file(t, c, s) }, onApprove = { approve(t) }, onNo = { no(t) })
                    }
                }
            }
            T("Spends you swipe away land here. If any are left, your daily reminder brings you back.", 13, 400, L2.t2, lh = 1.5f, modifier = Modifier.padding(top = 8.dp))
        }
    }
    picking?.let { t ->
        CategorySheet(t, { picking = null }, verb = "Save as") { cat, sub ->
            picking = null
            file(t, cat, sub)
        }
    }
}

/** Rohit's pick (30 Nov): no card; one mark, the title and two short lines in the middle; Back to Home at the bottom. */
@Composable
private fun CentredEnd(title: String, sub: String, mark: @Composable () -> Unit, head: String, line: String, note: String, extra: String?, onExtra: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 22.dp)) {
        L2Header(title, sub, close = false, onBack = onBack)
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            mark()
            Spacer(Modifier.height(20.dp))
            T(head, 22, 600, L2.ink, ls = -0.02f, align = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            T(line, 15, 400, L2.t2, align = TextAlign.Center, lh = 1.45f)
            Spacer(Modifier.height(6.dp))
            T(note, 13, 400, L2.t2, align = TextAlign.Center, lh = 1.45f)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (extra != null) L2Button(extra, app.expenseslog.ui.l2.L2Btn.GREY, onClick = onExtra)
            L2Button("Back to Home", onClick = onBack)
        }
    }
}

/** The panel behind a dragged card: green Approve on the left, red Not a spend on the right. */
@Composable
private fun SwipePanel(dx: Float, committed: Boolean, modifier: Modifier = Modifier) {
    val right = dx >= 0f
    Box(modifier.clip(RoundedCornerShape(26.dp)).background(if (right) Green else Red), contentAlignment = if (right) Alignment.CenterStart else Alignment.CenterEnd) {
        Column(Modifier.width(112.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val iconTint = if (committed) (if (right) Green else Red) else Color.White
            Box(Modifier.size(30.dp).clip(CircleShape).background(if (committed) Color.White else Color.Transparent), contentAlignment = Alignment.Center) {
                Icon(if (right) L2I.check else L2I.close, null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            T(if (right) "Approve" else "Not a spend", 13, 600, Color.White, maxLines = 1)
        }
    }
}

@Composable
private fun SwipeCard(t: TransactionEntity, vm: KharchaViewModel, usage: List<Pair<String, String>>, onOpen: () -> Unit, onPick: () -> Unit, onFile: (String, String?) -> Unit, onApprove: () -> Unit, onNo: () -> Unit) {
    val ok = ready(t)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val commitPx = with(density) { 112.dp.toPx() }
    val scope = rememberCoroutineScope()
    val x = remember { androidx.compose.animation.core.Animatable(0f) }
    var width by remember { mutableStateOf(1f) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var passed by remember { mutableStateOf(false) }
    val committed = if (x.value >= 0) ok && x.value >= commitPx else -x.value >= commitPx
    LaunchedEffect(committed) { if (committed != passed) { passed = committed; if (committed) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) } }
    var gone by remember { mutableStateOf(false) }
    androidx.compose.animation.AnimatedVisibility(!gone, exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(220)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))) {
        Box(Modifier.fillMaxWidth().onSizeChanged { width = it.width.toFloat() }) {
            if (x.value != 0f) SwipePanel(x.value, committed, Modifier.matchParentSize())
            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(x.value.toInt(), 0) }
                .pointerInput(t.id, ok) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val v = x.value
                            scope.launch {
                                when {
                                    v >= commitPx && ok -> { x.animateTo(width * 1.1f, androidx.compose.animation.core.tween(180)); gone = true; kotlinx.coroutines.delay(200); onApprove() }
                                    -v >= commitPx -> { x.animateTo(-width * 1.1f, androidx.compose.animation.core.tween(180)); gone = true; kotlinx.coroutines.delay(200); onNo() }
                                    else -> x.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 500f))
                                }
                            }
                        },
                        onDragCancel = { scope.launch { x.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f)) } },
                    ) { change, d ->
                        change.consume()
                        // A card without a category resists a right drag and never commits.
                        val step = if (!ok && x.value + d > 0f) d * 0.25f else d
                        scope.launch { x.snapTo((x.value + step).let { if (!ok) it.coerceAtMost(commitPx * 0.4f) else it }) }
                    }
                }) {
                CardBody(t, vm, usage, onOpen, onPick, onFile)
            }
        }
    }
}

/** The card itself: icon, title, meta and amount; then the full path pill, or one question with chips. */
@Composable
private fun CardBody(t: TransactionEntity, vm: KharchaViewModel, usage: List<Pair<String, String>>, onOpen: () -> Unit, onPick: () -> Unit, onFile: (String, String?) -> Unit, interactive: Boolean = true) {
    val known = t.categoryKey != "uncategorized"; val ok = ready(t)
    val meta = listOfNotNull(vm.instrumentLabel(t.instrumentId), t.channel?.takeIf { it == "UPI" }, Dates.time(t.occurredAt)).joinToString(" · ")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(L2.grey).then(if (interactive) Modifier.clickable(onClick = onOpen) else Modifier).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(if (known) iconVector(Catalog.icon(t.categoryKey)) else L2I.user, null, tint = if (known) app.expenseslog.ui.kit.catInk(t.categoryKey) else L2.t2, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f)) { T(Ledger.title(t), 16, 600, L2.ink, maxLines = 1); T(meta, 13, 400, L2.t2, maxLines = 1) }
            T((if (t.isCredit) "+" else "") + Money.whole(t.amountPaise), 17, 600, if (t.isCredit) L2.green else L2.ink, num = true)
        }
        if (ok) {
            val fg = catText(t.categoryKey)
            Row(Modifier.height(30.dp).clip(CircleShape).background(Color.White).then(if (interactive) Modifier.clickable(onClick = onPick) else Modifier).padding(horizontal = 12.dp)
                .semantics { contentDescription = "Category: " + Catalog.label(t.categoryKey, t.subcategoryKey) + ". Change" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                T(Catalog.categoryName(t.categoryKey), 13, 500, fg, maxLines = 1)
                Catalog.subName(t.subcategoryKey)?.let { s -> T("›", 13, 500, fg.copy(alpha = .55f)); T(s, 13, 600, fg, maxLines = 1) }
                Icon(L2I.chevDown, null, tint = fg, modifier = Modifier.size(14.dp))
            }
        } else {
            val chips: List<Pair<String, String>> = if (known) Catalog.subs(t.categoryKey).map { it.key }.sortedBy { k -> usage.indexOfFirst { it.second == k }.let { if (it < 0) Int.MAX_VALUE else it } }.map { t.categoryKey to it }
                else usage.take(6).ifEmpty { Catalog.expense().take(4).mapNotNull { c -> Catalog.subs(c.key).firstOrNull()?.let { c.key to it.key } } }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                T(if (known) Catalog.categoryName(t.categoryKey) + ", but which kind?" else "What was this for?", 13, 500, L2.ink)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.weight(1f).fadeRight().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chips.forEach { (c, s) ->
                            Row(Modifier.height(32.dp).clip(CircleShape).background(Color.White).then(if (interactive) Modifier.clickable { onFile(c, s) } else Modifier).padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (!known) { T(Catalog.categoryName(c), 13, 500, L2.t2, maxLines = 1); T("›", 13, 500, L2.t2.copy(alpha = .7f)) }
                                T(Catalog.subName(s) ?: "", 13, 600, catText(c), maxLines = 1)
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                    }
                    Box(Modifier.height(32.dp).clip(CircleShape).drawBehind { drawRoundRect(Color(0xFFB1B8C3), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))) }
                        .then(if (interactive) Modifier.clickable(onClick = onPick) else Modifier).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T("See all", 13, 600, L2.ink, maxLines = 1) }
                }
            }
        }
    }
}

/** The chip row fades out on the right, so it reads as scrolling. */
private fun Modifier.fadeRight(): Modifier = this.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(0.82f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
}

/**
 * The one category sheet (5.6, 5.10e, 6.2d): tiles in their colours with the picked one ringed in ink,
 * its types on a panel in the category tint, "Doesn't fit?" with Other and Transfer, and a button that
 * names exactly what will be saved.
 */
@Composable
fun CategorySheet(t: TransactionEntity, onClose: () -> Unit, verb: String = "Use", onSave: (String, String?) -> Unit) {
    var cat by remember(t.id) { mutableStateOf(t.categoryKey.takeIf { it != "uncategorized" }) }
    var sub by remember(t.id) { mutableStateOf(t.subcategoryKey) }
    var other by remember(t.id) { mutableStateOf(t.isCredit) }
    var making by remember { mutableStateOf(false) }
    val spend = Catalog.expense()
    // Every spend category, the ones the user made included: they used to hide behind "Other" after the first 8 (F1b).
    val cats = if (other) Catalog.income() else spend
    val done = cat != null && (sub != null || Catalog.subs(cat!!).isEmpty())
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T("Pick a category", 22, 600, L2.ink, ls = -0.02f); T(Ledger.title(t) + " · " + Money.whole(t.amountPaise), 13, 400, L2.t2, maxLines = 1)
            }
            L2RoundButton(L2I.close, "Close", L2.grey, onClick = onClose)
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CatPicker(cats, cat, sub, { if (it != cat) sub = null; cat = it }, { sub = it }, onNew = if (other) null else ({ making = true }))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                T("Doesn’t fit?", 13, 400, L2.t2)
                MiniChip(if (other) "Spending" else "Other", false) { other = !other; cat = null; sub = null }
                MiniChip("Transfer between my accounts", cat == "transfers") { cat = "transfers"; sub = "transfers.own_account" }
            }
        }
        L2Button(if (done) "$verb " + Catalog.label(cat!!, sub) else if (cat != null) "Pick a subcategory" else "Pick a category", enabled = done) { if (done) onSave(cat!!, sub) }
    } } }
    if (making) app.expenseslog.ui.settings.NewCategoryHere({ making = false }) { cat = it; sub = null; making = false }
}

@Composable
private fun MiniChip(text: String, on: Boolean, onClick: () -> Unit) =
    Box(Modifier.height(34.dp).clip(CircleShape).background(if (on) L2.ink else L2.grey).clickable(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(text, 13, 500, if (on) Color.White else L2.ink, maxLines = 1) }

/** Tiles in rows of 4, then the picked category's types on a panel in its tint. Shared by every category sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatPicker(cats: List<app.expenseslog.data.CategoryEntity>, cat: String?, sub: String?, onCat: (String) -> Unit, onSub: (String) -> Unit, onNew: (() -> Unit)? = null, newSub: Boolean = onNew != null) {
    var makingSub by remember { mutableStateOf(false) }
    if (makingSub && cat != null) app.expenseslog.ui.settings.NewSubcategoryHere(cat, { makingSub = false }) { k -> makingSub = false; onSub(k) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // F9: with [onNew], the grid ends on a grey "New" tile.
        (if (onNew != null) cats + null else cats).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    if (c == null) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(L2.grey).clickable { onNew?.invoke() }.semantics { contentDescription = "New category" }
                            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(L2I.plus, null, tint = L2.ink, modifier = Modifier.size(18.dp)) }
                            T("New", 12, 600, L2.ink, maxLines = 1)
                        }
                        return@forEach
                    }
                    val on = c.key == cat
                    val s = RoundedCornerShape(20.dp)
                    Column(Modifier.weight(1f).clip(s).background(catSoft(c.key)).then(if (on) Modifier.border(2.dp, catColor(c.key), s) else Modifier).semantics { selected = on }.clickable { onCat(c.key) }
                        .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(c.key)), null, tint = app.expenseslog.ui.kit.catInk(c.key), modifier = Modifier.size(18.dp)) }
                        T(c.name, 12, 600, L2.ink, maxLines = 1)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (cat != null && cats.any { it.key == cat } && (Catalog.subs(cat).isNotEmpty() || newSub)) Column(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(lerp(catSoft(cat), Color.White, .1f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T(Catalog.categoryName(cat) + " › pick a subcategory", 13, 600, catText(cat))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Catalog.subs(cat).forEach { s ->
                    val on = s.key == sub
                    Box(Modifier.height(34.dp).clip(CircleShape).background(if (on) L2.ink else Color.White).clickable { onSub(s.key) }.semantics { selected = on }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        T(s.name, 13, 500, if (on) Color.White else L2.ink, maxLines = 1)
                    }
                }
                // F15: "+ New" (dashed, in the category's colour) opens New subcategory; it comes back picked.
                if (newSub) {
                    val fg = catText(cat)
                    Row(Modifier.height(34.dp).clip(CircleShape).border(1.5.dp, fg, CircleShape).clickable { makingSub = true }.semantics { contentDescription = "New subcategory" }.padding(start = 10.dp, end = 13.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(L2I.plus, null, tint = fg, modifier = Modifier.size(14.dp)); T("New", 13, 600, fg, maxLines = 1)
                    }
                }
            }
        }
    }
}
