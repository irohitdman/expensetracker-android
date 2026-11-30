package app.expenseslog.ui.add

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnSource
import app.expenseslog.data.TxnStatus
import app.expenseslog.data.TxnType
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.*
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.theme.Geist
import app.expenseslog.ui.tocheck.CategorySheet
import app.expenseslog.ui.txn.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private val T635 = Color(0xFF5A6271)
private val Hint = Color(0xFF8E95A2)

/** 6.1 keypad, then 6.2 / 6.2b: the same layout as a transaction. */
@Composable
fun AddFlow(day: LocalDate, recent: List<TransactionEntity>, vm: KharchaViewModel, onClose: () -> Unit) = CanvasSized {
    val lastMode = remember { recent.filter { it.source == TxnSource.MANUAL && !it.isCredit }.maxByOrNull { it.occurredAt } }
    var step by rememberSaveable { mutableStateOf(0) }
    var amount by rememberSaveable { mutableStateOf("") }
    var income by rememberSaveable { mutableStateOf(false) }
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(lastMode?.let { PaymentModes.keyOf(it) } ?: PaymentModes.CASH) }
    var account by rememberSaveable { mutableStateOf(lastMode?.instrumentId) }
    var received by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    var at by rememberSaveable { mutableStateOf(Dates.millis(LocalDateTime.of(day, if (day == today) LocalTime.now() else LocalTime.of(23, 59)))) }
    var timeSet by rememberSaveable { mutableStateOf(day == today) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var editNote by remember { mutableStateOf(false) }
    var editDate by remember { mutableStateOf<Boolean?>(null) }
    val paise = Money.parse(amount) ?: 0L
    val instruments = vm.instruments.collectAsState().value
    val paidName = PaymentModes.byKey(mode).name + (instruments.firstOrNull { it.id == account }?.let { " · " + vm.accountLabel(it) } ?: "")
    val atDay = Dates.date(at)
    val past = atDay != today
    val dateLabel = if (timeSet) Dates.whenLabel(at, today) else Dates.weekdayDayMonth(atDay) + " · Add a time"
    val chipLine = (if (atDay == today) "Today, " + Dates.dayMonth(atDay) else Dates.weekdayDayMonth(atDay)) + " · " + PaymentModes.byKey(mode).name
    val ok = paise > 0 && if (income) (received || lastMode != null) && sub != null else cat != null && sub != null
    val fake = remember(income, cat, sub, paise, title) { TransactionEntity(amountPaise = paise, isCredit = income, type = if (income) TxnType.INCOME else TxnType.EXPENSE, occurredAt = at, instrumentId = null, counterparty = title.ifBlank { "This spend" }, vpa = null, payeeKey = null, categoryKey = cat ?: "uncategorized", subcategoryKey = sub, categorySource = "USER", source = TxnSource.MANUAL, rawSmsId = null, reference = null, channel = "CASH", note = null, status = TxnStatus.CONFIRMED) }
    BackHandler(enabled = step == 1) { step = 0 }
    val X = app.expenseslog.ui.l2.L2
    val I = app.expenseslog.ui.l2.L2I
    val shown = amount.let { a -> Money.group(a.substringBefore('.').toLongOrNull() ?: 0) + if (a.contains('.')) "." + a.substringAfter('.') else "" }
    var editTitle by remember { mutableStateOf(false) }

    if (step == 0) {
        // 6.1: full-screen keypad. The caret is the one orange mark (this screen comes from the orange +).
        Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                app.expenseslog.ui.l2.L2RoundButton(I.close, "Close", onClick = onClose)
                app.expenseslog.ui.spending.Segmented(listOf("Spend", "Money in"), if (income) 1 else 0, 40, 15, 600, false, if (income) X.green else X.ink) { i ->
                    val inc = i == 1; if (income != inc) { income = inc; cat = null; sub = null }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.Top) {
                T("₹", 34, 500, X.t3, modifier = Modifier.padding(top = 10.dp, end = 4.dp))
                T(if (amount.isEmpty()) "0" else shown, 72, 600, if (amount.isEmpty()) X.dotOff else if (income) X.green else X.ink, ls = -0.045f, num = true, lh = 1.05f)
                Caret()
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.align(Alignment.CenterHorizontally).height(36.dp).clip(CircleShape).background(X.grey).clickable { editDate = true }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(I.cal, null, tint = X.ink, modifier = Modifier.size(14.dp)); T(if (timeSet) Dates.whenLabel(at, today) else Dates.weekdayDayMonth(atDay), 14, 500, X.ink)
            }
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { k ->
                            Box(Modifier.weight(1f).height(56.dp).clip(CircleShape).background(X.grey).clickable {
                                if (k == "⌫") amount = amount.dropLast(1) else amount = when {
                                    k == "." && amount.contains('.') -> amount
                                    k == "." && amount.isEmpty() -> "0."
                                    amount.contains('.') && amount.substringAfter('.').length >= 2 -> amount
                                    !amount.contains('.') && amount.length >= 8 && k != "." -> amount
                                    amount == "0" && k != "." -> k
                                    else -> amount + k
                                }
                            }, contentAlignment = Alignment.Center) {
                                if (k == "⌫") Icon(L.Backspace, "Delete", tint = X.ink, modifier = Modifier.size(22.dp)) else T(k, 26, 500, X.ink)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                app.expenseslog.ui.l2.L2Button("Next", enabled = paise > 0) { step = 1 }
            }
        }
    } else {
        // 6.2 / 6.2b: the same skeleton as a transaction.
        val suggestions = remember(recent) { recent.filter { it.source == TxnSource.MANUAL && !it.counterparty.isNullOrBlank() && it.isCredit == income }.sortedByDescending { it.occurredAt }.mapNotNull { it.counterparty }.distinct().take(3) }
        Box(Modifier.fillMaxSize().background(Color.White).imePadding()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 170.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                app.expenseslog.ui.l2.L2Header(if (income) "Add money in" else "Add a spend", null, close = true, onBack = onClose)
                app.expenseslog.ui.l2.TxHero(if (income) X.track.bg else X.grey) {
                    if (income) {
                        if (sub == null) app.expenseslog.ui.l2.CatPill(null, null, "Pick a type") { sheet = "type" }
                        else Row(Modifier.height(40.dp).clip(CircleShape).background(Color.White).clickable { sheet = "type" }.padding(start = 6.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFFDCF3E5)), contentAlignment = Alignment.Center) { Icon(L.CallReceived, null, tint = X.green, modifier = Modifier.size(15.dp)) }
                            T(Catalog.subName(sub) ?: "Money in", 15, 600, X.ink); Icon(I.chevDown, null, tint = X.t2, modifier = Modifier.size(15.dp))
                        }
                    } else app.expenseslog.ui.l2.CatPill(cat, sub) { sheet = "category" }
                    app.expenseslog.ui.l2.TxAmount(shown, if (income) X.green else X.ink) { step = 0 }
                    app.expenseslog.ui.l2.DatePill(dateLabel) { editDate = true }
                    if (past && !timeSet) T("Time is optional for a past day.", 13, 400, X.t2)
                }
                Column {
                    if (editTitle) {
                        val fr = remember { androidx.compose.ui.focus.FocusRequester() }; LaunchedEffect(Unit) { fr.requestFocus() }
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            T("Title", 13, 400, X.t3)
                            BasicTextField(title, { title = it }, Modifier.androidxFocus(fr).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                                .border(2.dp, X.ink, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 14.dp), singleLine = true,
                                textStyle = TextStyle(fontFamily = Geist, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = X.ink),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { editTitle = false }))
                        }
                    } else app.expenseslog.ui.l2.FieldRow(I.titleT, "Title", title.ifBlank { null }, "Add a title (optional)", top = false,
                        extra = if (title.isBlank() && suggestions.isNotEmpty()) ({
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                suggestions.forEach { sg -> Box(Modifier.height(32.dp).clip(CircleShape).background(X.grey).clickable { title = sg }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(sg, 13, 500, X.ink, maxLines = 1) } }
                            }
                        }) else null) { editTitle = true }
                    app.expenseslog.ui.l2.FieldRow(app.expenseslog.ui.kit.modeIconVector(PaymentModes.byKey(mode).icon), if (income) "Received in" else "Paid with",
                        if (income && !received && lastMode == null) null else paidName, "Pick an account", sub = if (income && !received && lastMode == null) null else "Last used") { sheet = "mode" }
                    if (editNote) { Box(Modifier.fillMaxWidth().height(1.dp).background(X.line)); NoteEditor(note, { note = it }) { editNote = false } }
                    else app.expenseslog.ui.l2.FieldRow(I.note, "Note", note.ifBlank { null }, "Add a note") { editNote = true }
                }
            }
            if (!editNote && !editTitle) Box(Modifier.align(Alignment.BottomCenter)) {
                app.expenseslog.ui.l2.TxFooter(if (ok) null else if (income) (if (sub == null) "Pick a type to save." else "Pick where it came in to save.") else "Pick a category to save.", null, "Save", ok) {
                    vm.addManualTitled(paise, income, if (income) (cat ?: "income") else cat!!, sub, title.trim().ifEmpty { null }, note.trim(), at, mode, account); onClose()
                }
            }
        }
    }

    editDate?.let { full -> DateTimePick(at, full, { editDate = null }, sameDayOnly = true) { v ->
        val d = Dates.date(v)
        if (d == today) { at = Dates.millis(LocalDateTime.of(d, Dates.dateTime(v).toLocalTime().let { t -> if (t.hour == 23 && t.minute == 59) LocalTime.now() else t })); timeSet = true }
        else { at = v; timeSet = !(Dates.dateTime(v).hour == 23 && Dates.dateTime(v).minute == 59) }
    } }
    when (sheet) {
        "category" -> CategorySheet(fake, { sheet = null }) { c, s -> cat = c; sub = s; sheet = null }
        "type" -> KSheet({ sheet = null }) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            app.expenseslog.ui.l2.L2SheetHead("What came in?", "Pick the type of money in.") { sheet = null }
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Catalog.income().flatMap { root -> Catalog.subs(root.key).map { root.key to it } }.forEach { (root, s) ->
                    val on = s.key == sub
                    Box(Modifier.height(40.dp).clip(CircleShape).background(if (on) app.expenseslog.ui.l2.L2.ink else app.expenseslog.ui.l2.L2.grey).clickable { cat = root; sub = s.key; sheet = null }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { T(s.name, 14, 500, if (on) Color.White else app.expenseslog.ui.l2.L2.ink, maxLines = 1) }
                }
            }
        } } }
        "mode" -> app.expenseslog.ui.payment.PaidWithSheet(vm, mode, account, onPick = { m, a -> mode = m; account = a; received = true; sheet = null }, onClose = { sheet = null })
    }
}

private fun Modifier.androidxFocus(fr: androidx.compose.ui.focus.FocusRequester) = this.then(androidx.compose.ui.Modifier.focusRequester(fr))

/** The blinking orange caret after the amount. */
@Composable
private fun Caret() {
    val calm = app.expenseslog.ui.l2.animationsOff(androidx.compose.ui.platform.LocalContext.current)
    val a = if (calm) 1f else androidx.compose.animation.core.rememberInfiniteTransition(label = "caret").animateFloat(1f, 0f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween<Float>(530, easing = androidx.compose.animation.core.LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "c").value
    Box(Modifier.padding(start = 4.dp, top = 12.dp).size(3.dp, 64.dp).graphicsLayer { alpha = if (a > .5f) 1f else 0f }.background(app.expenseslog.ui.l2.L2.orange))
}
