package app.expenseslog.ui.txn

import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.withStyle
import app.expenseslog.data.ApplyTo
import app.expenseslog.data.LedgerRepository.NotSpending
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnStatus
import app.expenseslog.sms.SmsParseResult
import app.expenseslog.sms.SmsParser
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.*
import app.expenseslog.ui.kit.AppToast
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.theme.Geist
import app.expenseslog.ui.theme.TNUM
import app.expenseslog.ui.tocheck.CategorySheet
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

private val Orange2 = Color(0xFF14171C)
private val T635 = Color(0xFF5A6271)
private val Hint = Color(0xFF8E95A2)

internal fun Modifier.dottedUnderline(color: Color = Color(0xFFC5CAD3)) = drawBehind {
    val y = size.height - 1.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())))
}
private fun Modifier.solidUnderline() = drawBehind { val w = 2.dp.toPx(); drawLine(Orange2, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w) }

internal fun whenText(millis: Long, today: LocalDate = LocalDate.now()): String = Dates.whenLabel(millis, today)

@Composable
internal fun BigAmount(rupees: String, onClick: (() -> Unit)? = null) {
    Row(Modifier.heightIn(min = 56.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier), verticalAlignment = Alignment.Top) {
        T("₹", 26, 500, T635, modifier = Modifier.padding(top = 2.dp, end = 2.dp))
        T(rupees, 52, 600, ls = -0.05f, num = true, lh = 1.05f)
    }
}

@Composable
internal fun DateChip(text: String, onClick: () -> Unit) {
    Row(Modifier.height(32.dp).clip(CircleShape).background(C.white).clickable(onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        T(text, 14, 500, C.neutralFg, maxLines = 1); Icon(L.KeyboardArrowRight, null, tint = Hint, modifier = Modifier.size(14.dp))
    }
}

@Composable
internal fun CategoryRowC(label: String, value: String?, cat: String?, placeholder: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        T(label, 15, 400, T635)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val bg = if (cat != null) catSoft(cat) else C.soft; val fg = if (cat != null) catColor(cat) else C.rust
            Box(Modifier.height(32.dp).clip(CircleShape).background(bg).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(value ?: placeholder, 14, 600, fg, maxLines = 1) }
            Icon(L.KeyboardArrowRight, null, tint = Hint, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun Divider2() = Box(Modifier.fillMaxWidth().height(1.dp).background(C.line2))

@Composable
internal fun FormCard(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().ccard(24, true).padding(horizontal = 16.dp, vertical = 4.dp), content = content)

@Composable
internal fun NoteRow(note: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        T("Note", 15, 400, T635)
        T(note.ifEmpty { "Add a note" }, 15, 400, if (note.isEmpty()) Hint else C.ink, align = TextAlign.End, modifier = Modifier.weight(1f).padding(vertical = 8.dp), lh = 1.35f)
    }
}

@Composable
internal fun NoteEditor(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { fr.requestFocus() } }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T("Note", 13, 400, app.expenseslog.ui.l2.L2.t3)
        // P4: every key counts straight away; Done, Back, closing the keyboard or tapping elsewhere all keep the text.
        app.expenseslog.ui.l2.L2Field(value, onChange, "Add a note", singleLine = false, minLines = 2, weight = 400, focusRequester = fr, onDone = onDone)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Work" to "#work", "Shared" to "#shared", "Gift" to "#gift", "To claim back" to "#claim").forEach { (l, tag) ->
                Box(Modifier.height(32.dp).clip(CircleShape).background(C.line2).clickable { onChange((value.trimEnd() + " " + tag).trimStart()) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(l, 13, 500, maxLines = 1) }
            }
        }
    }
}

/** 6.2b2 then 6.2c2: pick the day; with [withTime], then the time (optional for a past day: closing keeps none). */
@Composable
internal fun DateTimePick(atMillis: Long, withTime: Boolean, onClose: () -> Unit, sameDayOnly: Boolean = false, onPicked: (Long) -> Unit) {
    val day0 = Dates.date(atMillis)
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val p = picked
    if (p == null) app.expenseslog.ui.l2.DaySheet(day0, onClose = onClose) { d ->
        if (!withTime || (sameDayOnly && d != day0)) { onPicked(Dates.millis(LocalDateTime.of(d, if (d == LocalDate.now()) LocalTime.now() else LocalTime.of(23, 59)))); onClose() }
        else picked = d
    } else app.expenseslog.ui.l2.TimeSheet(Dates.dateTime(atMillis).toLocalTime().let { if (it.hour == 23 && it.minute == 59) LocalTime.of(13, 0) else it },
        if (p != LocalDate.now()) "Optional for a past day." else null,
        onClose = { onPicked(Dates.millis(LocalDateTime.of(p, if (p == LocalDate.now()) LocalTime.now() else LocalTime.of(23, 59)))); onClose() }) { t ->
        onPicked(Dates.millis(LocalDateTime.of(p, t))); onClose()
    }
}

private fun rupeesText(p: Long) = Money.group(p / 100) + if (p % 100 != 0L) ".%02d".format(p % 100) else ""

/** The one transaction screen (7.3, and 5.5/5.7 when the spend is still waiting). */
@Composable
fun TxDetailScreen(id: Long, vm: KharchaViewModel, openCategory: Boolean, onBack: () -> Unit) = CanvasSized {
    val txn by vm.transaction(id).collectAsState(initial = null)
    val t = txn ?: return@CanvasSized
    var seeded by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf(t.amountPaise) }
    var name by remember { mutableStateOf(Ledger.title(t)) }
    var note by remember { mutableStateOf(t.note.orEmpty()) }
    var at by remember { mutableStateOf(t.occurredAt) }
    var base by remember { mutableStateOf(t) }
    LaunchedEffect(t.id, t.amountPaise, t.counterparty, t.note, t.occurredAt) {
        if (!seeded || (t.amountPaise == amount && t.note.orEmpty() == note && t.occurredAt == at)) { base = t; if (!seeded) { amount = t.amountPaise; name = Ledger.title(t); note = t.note.orEmpty(); at = t.occurredAt }; seeded = true }
    }
    val waiting = t.status == TxnStatus.PENDING || t.status == TxnStatus.NEEDS_REVIEW
    var pickCat by remember(t.id) { mutableStateOf(t.categoryKey.takeIf { it != "uncategorized" }) }
    var pickSub by remember(t.id) { mutableStateOf(t.subcategoryKey) }
    // F4: on by default for shops and apps, off for people. The line above Approve flips it.
    var always by remember(t.id) { mutableStateOf(t.payeeKey != null && !Categorish.person(t)) }
    var payeeCount by remember { mutableStateOf(0) }
    var smsBody by remember { mutableStateOf<String?>(null) }
    var smsSender by remember { mutableStateOf<String?>(null) }
    var smsAmount by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(t.id) {
        payeeCount = vm.payeeCount(t.payeeKey)
        t.rawSmsId?.let { vm.rawSms(it) }?.let { r ->
            smsBody = r.body; smsSender = r.sender
            smsAmount = (SmsParser.parse(r.sender, r.body, Dates.dateTime(r.receivedAt)) as? SmsParseResult.Transaction)?.txn?.amountPaise
        }
    }
    var mode by remember { mutableStateOf<String?>(null) } // amount / name / note
    var draft by remember { mutableStateOf("") }
    var amountBefore by remember { mutableStateOf(0L) }
    var sheet by remember { mutableStateOf(if (openCategory) "category" else null as String?) }
    var pendingPick by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    val title0 = Ledger.title(base)
    val newName = name.trim().takeIf { it.isNotEmpty() && it != title0 }
    val dirty = amount != base.amountPaise || newName != null || note.trim() != base.note.orEmpty() || at != base.occurredAt
    fun save(after: () -> Unit = {}) {
        vm.updateDetails(t.id, amount, newName, note.trim(), at, false)
        after()
    }
    /** Saves, and after a new title asks in the toast about the payee's other spends (F4). */
    fun saveAndAsk() {
        val key = t.payeeKey; val others = payeeCount - 1; val to = newName
        save()
        if (to != null && key != null && others > 0) AppToast.showAction("Saved. Rename the other $others from $title0 too?", "Rename all") {
            vm.renameOthers(key, to) { old -> AppToast.showUndo("Renamed all ${others + 1} to $to") { vm.restoreTitles(old.filter { it.id != t.id }) } }
        } else AppToast.show("Saved")
    }
    fun goBack() { if (dirty) sheet = "discard" else onBack() }
    BackHandler(enabled = dirty && sheet == null) { goBack() }
    val bank = vm.instrumentLabel(t.instrumentId)
    val ready = !waiting || (pickCat != null && (pickSub != null || Catalog.subs(pickCat!!).isEmpty()))
    val editing = mode != null
    // P4: what's typed is already kept, so closing the keyboard (Back, swipe, Done) just ends the edit and
    // the Save bar comes back. The bar hides only while the keyboard is actually up.
    val imeUp = app.expenseslog.ui.l2.imeVisible()
    var imeSeen by remember { mutableStateOf(false) }
    LaunchedEffect(imeUp) { if (imeUp) imeSeen = true else if (imeSeen) { imeSeen = false; mode = null } }

    val X = app.expenseslog.ui.l2.L2
    val I = app.expenseslog.ui.l2.L2I
    val fromLine = if (t.rawSmsId != null) "From " + (bank?.substringBefore(" ••")?.let { "an $it Bank SMS" } ?: "a bank SMS") else "Added by you"
    // F8: only the content sits above the keyboard; the bar stays at the bottom, under it.
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().imePadding().statusBarsPadding().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = if (imeUp) 260.dp else 190.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            app.expenseslog.ui.l2.L2Header(if (waiting) "Check this spend" else Ledger.title(t), fromLine, close = waiting, onBack = { goBack() },
                right = if (waiting) null else ({ app.expenseslog.ui.l2.L2RoundButton(L.MoreHoriz, "More options") { sheet = "menu" } }))
            // The grey card: category pill, amount with its pencil, date pill.
            val c = if (waiting) pickCat else t.categoryKey.takeIf { it != "uncategorized" }
            val sc = if (waiting) pickSub else t.subcategoryKey
            app.expenseslog.ui.l2.TxHero(if (t.isCredit) X.track.bg else X.grey) {
                app.expenseslog.ui.l2.CatPill(c, sc) { sheet = "category" }
                if (mode == "amount") {
                    val fr = remember { FocusRequester() }; LaunchedEffect(Unit) { fr.requestFocus() }
                    val commit = { Money.parse(draft)?.takeIf { it > 0 }?.let { amount = it }; mode = null }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).heightIn(min = 60.dp).solidUnderline(), verticalAlignment = Alignment.Top) {
                            T("₹", 26, 500, X.t2, modifier = Modifier.padding(top = 7.dp, end = 4.dp))
                            var av by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(draft, androidx.compose.ui.text.TextRange(draft.length))) }
                            BasicTextField(av, { v -> val cl = v.text.filter { it.isDigit() || it == '.' }.take(10); av = v.copy(text = cl); draft = cl; Money.parse(cl)?.takeIf { it > 0 }?.let { amount = it } }, Modifier.focusRequester(fr).weight(1f),
                                singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(X.orange),
                                textStyle = TextStyle(fontFamily = Geist, fontSize = 52.sp, lineHeight = 53.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.04).em, fontFeatureSettings = TNUM, color = X.ink),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { commit() }))
                        }
                        Box(Modifier.size(44.dp).clip(CircleShape).background(X.ink).clickable { commit() }, contentAlignment = Alignment.Center) { Icon(I.check, "Save the amount", tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        T(if (smsAmount != null) "SMS said " + Money.format(smsAmount!!) else "Type the right amount", 13, 400, X.t2)
                        T("Cancel", 13, 600, X.ink, modifier = Modifier.clickable { amount = amountBefore; mode = null }.padding(4.dp))
                    }
                } else {
                    app.expenseslog.ui.l2.TxAmount(rupeesText(amount), if (t.isCredit) X.green else X.ink) { amountBefore = amount; draft = (amount / 100).toString() + if (amount % 100 != 0L) ".%02d".format(amount % 100) else ""; mode = "amount" }
                    val orig = smsAmount
                    if (orig != null && amount != orig) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.height(24.dp).clip(CircleShape).background(X.near.bg).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) { T("Edited", 12, 600, X.near.fg) }
                        T("SMS said " + Money.format(orig), 13, 400, X.t2)
                        T("Undo", 13, 600, X.ink, modifier = Modifier.clickable { amount = orig }.padding(4.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    app.expenseslog.ui.l2.DatePill(whenText(at)) { pickDate = true }
                    notCounted(t)?.let { Box(Modifier.height(28.dp).clip(CircleShape).background(Color.White).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(it, 13, 600, X.t2) } }
                }
            }
            // E7 (boards PM-Tx-Detail, PM-Tx-Rename, PM-Tx-Note): Title and Note are tone fields that focus in place.
            // What's typed counts at once (P4); Rename shows its switch under the field, Note its #tag chips.
            app.expenseslog.ui.l2.ClearFocusWhenImeCloses()
            var noteFocus by remember { mutableStateOf(false) }
            Column {
                app.expenseslog.ui.l2.L2Field(name, { name = it }, "Add a title (optional)", fieldLabel = "Title", label = "Title", modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
                app.expenseslog.ui.l2.FieldRow(app.expenseslog.ui.kit.modeIconVector(PaymentModes.byKey(PaymentModes.keyOf(t)).icon), if (t.isCredit) "Received in" else "Paid with", vm.paidWithLabel(t), "Pick how it was paid",
                    sub = app.expenseslog.ui.payment.paidWithNote(t, smsBody)) { sheet = "mode" }
                app.expenseslog.ui.l2.L2Field(note, { note = it }, "Add a note", fieldLabel = "Note", label = "Note", singleLine = false, minLines = 2, minHeight = 84,
                    imeAction = ImeAction.Default, modifier = Modifier.padding(top = 4.dp), onFocus = { noteFocus = it },
                    below = if (noteFocus) ({ app.expenseslog.ui.add.NoteTags(note) { note = it } }) else null)
            }
            smsBody?.let { body ->
                app.expenseslog.ui.l2.SmsRow(bank?.substringBefore(" ••")?.let { "$it Bank" } ?: (smsSender ?: "Bank")) { app.expenseslog.ui.payment.SmsWithEvidence(body, PaymentModes.keyOf(t)) }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) {
            if (waiting) app.expenseslog.ui.l2.TxFooter(
                if (!ready) (if (pickCat == null) "Pick a category to approve." else "Pick a subcategory to approve.") else if (t.payeeKey == null) null else if (always) "New $title0 SMS will be filled in the same way." else "Just this one. Kharcha will ask again next time.",
                "Not a spend", "Approve", ready,
                hintLink = if (!ready || t.payeeKey == null) null else if (always) "Just this once" else "Every time", onHintLink = { always = !always },
                onSecondary = {
                    vm.notSpending(t.id, NotSpending.NOT_EXPENSE, false)
                    AppToast.showUndo("Not a spend · " + name + " " + Money.whole(amount)) { vm.undo(t.id) }
                    onBack()
                }) { save(); vm.approve(t.id, pickCat!!, pickSub, always); AppToast.showUndo("Saved " + Money.whole(amount) + " at " + name) { vm.undo(t.id) }; onBack() }
            else app.expenseslog.ui.l2.TxFooter(if (name.isBlank()) "No title: it shows as $title0" else if (dirty) "You have changes that aren’t saved" else "No changes yet", null, "Save", dirty) { saveAndAsk(); onBack() }
        }
    }

    if (pickDate) DateTimePick(at, true, { pickDate = false }) { at = it }

    fun saveCategory(cat: String, sub: String?, applyTo: ApplyTo) { vm.recategorize(t.id, cat, sub, applyTo); AppToast.show("Saved as " + Catalog.label(cat, sub)) }
    when (sheet) {
        "mode" -> app.expenseslog.ui.payment.ChangeModeSheet(vm, t) { sheet = null }
        "category" -> if (waiting) CategorySheet(t.copy(categoryKey = pickCat ?: "uncategorized", subcategoryKey = pickSub), { sheet = null }) { c, s -> pickCat = c; pickSub = s; sheet = null }
        else ChangeCategorySheet(t, onClose = { sheet = null }) { cat, sub ->
            if (cat == "__not_spending") { sheet = "notspending"; return@ChangeCategorySheet }
            if (t.payeeKey != null && payeeCount > 1) { pendingPick = cat to sub; sheet = "applyto" }
            else { saveCategory(cat, sub, if (t.payeeKey != null) ApplyTo.THIS_AND_FUTURE else ApplyTo.ONLY_THIS); sheet = null }
        }
        "applyto" -> pendingPick?.let { (cat, sub) -> ApplyToSheet(t, cat, sub, payeeCount - 1, onClose = { sheet = null }) { a -> saveCategory(cat, sub, a); sheet = null } }
        "split" -> SplitSheet(t, onClose = { sheet = null }) { parts -> vm.split(t.id, parts); sheet = null; AppToast.show("Split into ${parts.size} parts"); onBack() }
        "notspending" -> NotSpendingSheet(t, onClose = { sheet = null }) { kind, remember -> vm.notSpending(t.id, kind, remember); sheet = null; AppToast.show("Won't count in your totals" + if (remember) ". Rule saved." else "") }
        "menu" -> KSheet({ sheet = null }) { CanvasSized { Column {
            // BUG-009 (7.5 menu): heading, icons and dividers share the sheet's one left edge.
            T(name + " · " + Money.whole(amount) + " · " + whenText(at), 13, 400, Color(0xFF6B7280), modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
            if (t.status == TxnStatus.IGNORED) MenuRow(L.Repeat, "Count it again", top = false) { vm.approve(t.id, t.categoryKey, t.subcategoryKey, false); sheet = null }
            else MenuRow(L.CircleSlash, "Not a spend", sub = "A transfer, card bill or refund", top = false) { sheet = "notspending" }
            MenuRow(L.Copy2, "Duplicate", sub = "Adds a copy dated today") {
                sheet = null
                vm.duplicate(t) { copy -> AppToast.showUndo("Copy added for today") { vm.deleteManual(copy) } }
            }
            MenuRow(L.CallSplit, "Split", sub = "Across two or more categories") { sheet = "split" }
            MenuRow(L.Trash, "Delete", Color(0xFFB42318)) { sheet = "delete" }
        } } }
        "delete" -> KSheet({ sheet = null }) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFFCE9E6)), contentAlignment = Alignment.Center) { Icon(L.Trash, null, tint = Color(0xFFB42318), modifier = Modifier.size(22.dp)) }
            T("Delete " + Money.format(amount) + " at " + name + "?", 22, 600, X.ink, ls = -0.02f, lh = 1.25f)
            val link = "mark it as not a spend"
            val body = androidx.compose.ui.text.buildAnnotatedString {
                append("It leaves Home, Spending and your " + Catalog.categoryName(t.categoryKey) + " budget. If it isn’t spending, like a transfer to yourself, ")
                pushStringAnnotation("ns", "ns"); withStyle(androidx.compose.ui.text.SpanStyle(color = X.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)) { append(link) }; pop()
                append(" instead and it stays in search.")
            }
            androidx.compose.material3.Text(body, Modifier.clickable { sheet = "notspending" }, color = X.t2, style = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = 15.sp, lineHeight = 22.sp))
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(Color(0xFFB42318)).clickable { sheet = null; vm.softDelete(t.id); AppToast.showUndo("Deleted " + Money.format(amount) + " at " + name) { vm.restore(t) }; onBack() }, contentAlignment = Alignment.Center) { T("Delete", 16, 600, Color.White) }
                app.expenseslog.ui.l2.L2Button("Keep it", app.expenseslog.ui.l2.L2Btn.TEXT, height = 48) { sheet = null }
            }
        } } }
        "discard" -> KSheet({ sheet = null }) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val ch = buildList {
                if (amount != base.amountPaise) add("the amount from " + Money.format(base.amountPaise) + " to " + Money.format(amount))
                if (name != title0) add("the title"); if (note != base.note.orEmpty()) add("the note"); if (at != base.occurredAt) add("the date")
            }
            app.expenseslog.ui.l2.L2SheetHead("Discard changes?", null) { sheet = null }
            T("You changed " + (if (ch.size > 1) ch.dropLast(1).joinToString(", ") + " and " + ch.last() else ch.firstOrNull() ?: "this spend") + ". It isn’t saved yet.", 15, 400, X.t2, lh = 1.5f)
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                app.expenseslog.ui.l2.L2Button("Save and go back") { sheet = null; saveAndAsk(); onBack() }
                app.expenseslog.ui.l2.L2Button("Discard", app.expenseslog.ui.l2.L2Btn.GREY) { sheet = null; onBack() }
            }
        } } }
    }
}

private object Categorish { fun person(t: TransactionEntity) = app.expenseslog.categorizer.Categorizer.looksLikePerson(app.expenseslog.categorizer.Categorizer.normalise(t.counterparty), t.vpa) }

private fun notCounted(t: TransactionEntity) = when {
    t.status == TxnStatus.IGNORED -> "Not a spend · not counted"
    t.subcategoryKey == "transfers.own_account" -> "Own-account transfer · not counted"
    t.subcategoryKey == "transfers.card_bill_payment" -> "Card bill payment · not counted"
    t.subcategoryKey == "income.refund" && !t.isCredit -> "Refund · not counted"
    else -> null
}

@Composable
internal fun Circle44(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(C.white).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, label, tint = C.ink, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun MiniSwitch(on: Boolean) {
    Box(Modifier.size(34.dp, 20.dp).clip(CircleShape).background(if (on) C.ink else C.ring)) { Box(Modifier.offset(x = if (on) 16.dp else 2.dp, y = 2.dp).size(16.dp).clip(CircleShape).background(C.white)) }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color = C.ink, sub: String? = null, top: Boolean = true, onClick: () -> Unit) {
    val danger = color != C.ink
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECEEF2)))
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (danger) Color(0xFFFCE9E6) else Color(0xFFF3F4F7)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(19.dp)) }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { T(label, 16, 600, color); if (sub != null) T(sub, 13, 400, Color(0xFF6B7280)) }
    }
}

@Composable
private fun Btn52(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) { T(label, 16, 600, fg) }
}
