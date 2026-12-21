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

/**
 * 5.10 To check: one grey card per spend (tap it to open, tap the pill to pick in place), folded rows
 * with Undo, then the centred end states: 5.10d all caught up, 5.10f nothing to check, 5.10g reminders
 * in manual mode.
 */
@Composable
fun ToCheckScreen(vm: KharchaViewModel, pending: List<TransactionEntity>, manual: Boolean = false, onChangeTime: () -> Unit = {}, onOpen: (Long) -> Unit, onBack: () -> Unit) = CanvasSized {
    val handled = remember { mutableStateListOf<Handled>() }
    var picking by remember { mutableStateOf<TransactionEntity?>(null) }
    val handledIds = handled.map { it.t.id }.toSet()
    val open = if (manual) emptyList() else pending.filter { it.id !in handledIds }
    val total = open.sumOf { it.amountPaise }
    fun undo(h: Handled) { handled.remove(h); vm.undo(h.t.id) }
    fun approve(t: TransactionEntity) { handled.add(0, Handled(t, false, null)); vm.approve(t.id, t.categoryKey, t.subcategoryKey, false) }
    fun no(t: TransactionEntity) { handled.add(0, Handled(t, true, null)); vm.notSpending(t.id, LedgerRepository.NotSpending.NOT_EXPENSE, false) }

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

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        L2Header("To check", "${open.size} spend" + (if (open.size == 1) "" else "s") + " · " + Money.whole(total), close = false, onBack = onBack)
        Spacer(Modifier.height(8.dp))
        handled.forEach { h -> Folded(h) { undo(h) } }
        open.forEach { t -> OpenCard(t, vm, { onOpen(t.id) }, { picking = t }, { no(t) }, { if (ready(t)) approve(t) }) }
        T("Spends you swipe away land here. If any are left, your daily reminder brings you back.", 13, 400, L2.t2, lh = 1.5f, modifier = Modifier.padding(top = 8.dp))
    }
    picking?.let { t ->
        CategorySheet(t, { picking = null }, verb = "Save as") { cat, sub ->
            picking = null
            handled.add(0, Handled(t, false, Catalog.label(cat, sub)))
            vm.approve(t.id, cat, sub, false)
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

@Composable
private fun Folded(h: Handled, onUndo: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp)).border(1.dp, L2.line2, RoundedCornerShape(18.dp)).padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.material3.Text(androidx.compose.ui.text.buildAnnotatedString {
            this.withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = L2.ink)) { append(if (h.no) "Marked not a spend" else if (h.saved != null) "Saved as " + h.saved else "Approved") }
            append(" · " + Ledger.title(h.t) + " " + Money.whole(h.t.amountPaise))
        }, Modifier.weight(1f), color = L2.t2, maxLines = 1, style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)),
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Box(Modifier.height(34.dp).clip(CircleShape).background(L2.grey).clickable(onClick = onUndo).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { T("Undo", 13, 600, L2.ink) }
    }
}

@Composable
private fun OpenCard(t: TransactionEntity, vm: KharchaViewModel, onOpen: () -> Unit, onPick: () -> Unit, onNo: () -> Unit, onApprove: () -> Unit) {
    val known = t.categoryKey != "uncategorized"; val ok = ready(t)
    val meta = listOfNotNull(vm.instrumentLabel(t.instrumentId), t.channel?.takeIf { it == "UPI" }, Dates.time(t.occurredAt)).joinToString(" · ")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(L2.grey).padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                if (known) Icon(iconVector(Catalog.icon(t.categoryKey)), null, tint = catColor(t.categoryKey), modifier = Modifier.size(18.dp)) else T("···", 13, 600, L2.t3)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T(Ledger.title(t), 16, 600, L2.ink, maxLines = 1); T(meta, 13, 400, L2.t2, maxLines = 1) }
            T((if (t.isCredit) "+" else "") + Money.whole(t.amountPaise), 17, 600, if (t.isCredit) L2.green else L2.ink, num = true)
        }
        // The pill: tinted when filed, outlined when a type is missing, dashed with no category.
        val label = when { ok -> Catalog.subName(t.subcategoryKey) ?: Catalog.categoryName(t.categoryKey); known -> Catalog.categoryName(t.categoryKey) + " · pick a subcategory"; else -> "Pick a category" }
        val pillMod = when {
            ok -> Modifier.background(Color.White)
            known -> Modifier.background(Color.White)
            else -> Modifier.drawBehind { drawRoundRect(Color(0xFF8E95A2), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))) }
        }
        Row(Modifier.height(30.dp).clip(CircleShape).then(pillMod).clickable(onClick = onPick).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val fg = if (known) catText(t.categoryKey) else L2.ink
            T(label, 13, 600, fg, maxLines = 1); if (known) Icon(L2I.chevDown, null, tint = fg, modifier = Modifier.size(13.dp))
        }
        if (!ok) T(if (known) "Pick a subcategory to approve." else "Pick a category and subcategory to approve.", 12, 400, L2.t2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(44.dp).clip(CircleShape).background(Color.White).clickable(onClick = onNo), contentAlignment = Alignment.Center) { T("Not a spend", 15, 600, L2.ink) }
            Box(Modifier.weight(1f).height(44.dp).clip(CircleShape).background(if (ok) L2.ink else Color(0xFFE6E9EE)).clickable(enabled = ok, onClick = onApprove), contentAlignment = Alignment.Center) { T("Approve", 15, 600, if (ok) Color.White else L2.t4) }
        }
    }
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
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(iconVector(Catalog.icon(c.key)), null, tint = catColor(c.key), modifier = Modifier.size(18.dp)) }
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
