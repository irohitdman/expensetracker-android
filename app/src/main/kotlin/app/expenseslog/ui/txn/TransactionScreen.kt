package app.expenseslog.ui.txn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.data.ApplyTo
import app.expenseslog.data.LedgerRepository
import app.expenseslog.data.LedgerRepository.NotSpending
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.*
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.catSoft
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.theme.Geist
import app.expenseslog.ui.theme.TNUM
import app.expenseslog.ui.tocheck.CatPicker

/** 7.5 Change category: 8 tiles and a required subcategory, then Other, Transfer and Not a spend. */
@Composable
fun ChangeCategorySheet(t: TransactionEntity, onClose: () -> Unit, onSave: (String, String?) -> Unit) {
    var cat by remember { mutableStateOf(t.categoryKey.takeIf { it != "uncategorized" }) }
    var sub by remember { mutableStateOf(t.subcategoryKey) }
    var other by remember { mutableStateOf(t.isCredit) }
    var making by remember { mutableStateOf(false) }
    val spend = Catalog.expense()
    val tiles = if (other) Catalog.income() else spend
    val done = cat != null && (sub != null || Catalog.subs(cat!!).isEmpty())
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CSheetHead("Change category", Ledger.title(t).substringBefore(" · ") + " · " + Money.format(t.amountPaise) + " · now " + Catalog.label(t.categoryKey, t.subcategoryKey), onClose)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            CatPicker(tiles, cat, sub, { if (it != cat) sub = null; cat = it }, { sub = it }, onNew = if (other) null else ({ making = true }))
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallChip(if (other) "Spending" else "Other", L.MoreHoriz, false) { other = !other; cat = null; sub = null }
                SmallChip("Transfer", L.SwapHoriz, cat == "transfers") { cat = "transfers"; sub = "transfers.own_account" }
                SmallChip("Not a spend", L.Block, false) { onSave("__not_spending", null) }
            }
        }
        CButton("Done", done) { cat?.let { onSave(it, sub) } }
    } } }
    if (making) app.expenseslog.ui.settings.NewCategoryHere({ making = false }) { cat = it; sub = null; making = false }
}

@Composable
private fun SmallChip(text: String, icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Row(Modifier.height(34.dp).clip(CircleShape).background(if (on) C.ink else C.line2).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = if (on) C.white else C.ink, modifier = Modifier.size(16.dp))
        T(text, 13, 500, if (on) C.white else C.ink, maxLines = 1)
    }
}

/** 7.6 Apply to past and future. */
@Composable
fun ApplyToSheet(t: TransactionEntity, cat: String, sub: String?, others: Int, onClose: () -> Unit, onApply: (ApplyTo) -> Unit) {
    var choice by remember { mutableStateOf(ApplyTo.THIS_AND_FUTURE) }
    val name = Ledger.title(t).substringBefore(" · ")
    val label = Catalog.label(cat, sub)
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        // E2 (board Tx-ApplyTo): outlined option cards, ring on the left.
        val from = t.vpa ?: name
        CSheetHead("Use $label for these?", "$others other spend" + (if (others == 1) "" else "s") + " came from $from.", onClose)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            app.expenseslog.ui.l2.OptionCard("Only this one", "The other $others stay" + (if (others == 1) "s" else "") + " as " + (if (others == 1) "it is." else "they are."), choice == ApplyTo.ONLY_THIS) { choice = ApplyTo.ONLY_THIS }
            app.expenseslog.ui.l2.OptionCard("This and future from $from", "New SMS to $from go straight to $label. Saved as a rule.", choice == ApplyTo.THIS_AND_FUTURE) { choice = ApplyTo.THIS_AND_FUTURE }
            app.expenseslog.ui.l2.OptionCard("All past and future", "Also changes the $others earlier spend" + if (others == 1) "." else "s.", choice == ApplyTo.ALL_PAST_AND_FUTURE) { choice = ApplyTo.ALL_PAST_AND_FUTURE }
        }
        CButton("Save") { onApply(choice) }
    } } }
}

private class Part(amount: String, cat: String?, sub: String?) {
    var amount by mutableStateOf(amount)
    var cat by mutableStateOf(cat)
    var sub by mutableStateOf(sub)
}

/** 7.7 Split one payment into parts that add up to it. Every part needs a category and subcategory. */
@Composable
fun SplitSheet(t: TransactionEntity, onClose: () -> Unit, onSave: (List<LedgerRepository.SplitPart>) -> Unit) {
    val total = t.amountPaise
    val parts = remember {
        mutableStateListOf(
            Part(Money.format(total / 2 / 100 * 100).removePrefix("₹").replace(",", ""), t.categoryKey.takeIf { it != "uncategorized" }, t.subcategoryKey),
            Part(Money.format(total - total / 2 / 100 * 100).removePrefix("₹").replace(",", ""), null, null),
        )
    }
    var picking by remember { mutableStateOf<Part?>(null) }
    val assigned = parts.sumOf { Money.parse(it.amount) ?: 0L }
    val left = total - assigned
    fun filled(p: Part) = p.cat != null && (p.sub != null || Catalog.subs(p.cat!!).isEmpty())
    val ok = left == 0L && parts.all { filled(it) && (Money.parse(it.amount) ?: 0) > 0 }
    val g = left == 0L
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CSheetHead("Split " + Money.format(total), Ledger.title(t) + " · " + Dates.whenLabel(t.occurredAt), onClose)
        // 7.7 (E2): one row a part, category tile and name on the left, the amount in a grey box on the right; dashed Add a part.
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            parts.forEachIndexed { i, p ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECEEF2)))
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val c = p.cat
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { picking = p }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (c != null) catSoft(c) else Color(0xFFF1F2F4)), contentAlignment = Alignment.Center) {
                            Icon(if (c != null) iconVector(Catalog.icon(c)) else L.Add, null, tint = if (c != null) catColor(c) else C.ink, modifier = Modifier.size(18.dp)) }
                        T(if (c == null) "Pick a category" else if (filled(p)) Catalog.label(c, p.sub) else Catalog.categoryName(c) + " › pick one", 15, 600, if (c == null) Color(0xFF5A6271) else C.ink, maxLines = 2, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.height(44.dp).widthIn(min = 96.dp, max = 130.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEAECEF)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                        T("₹", 16, 500, Color(0xFF5A6271), modifier = Modifier.padding(end = 3.dp))
                        BasicTextField(p.amount, { v -> p.amount = v.filter { it.isDigit() || it == '.' } }, singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(app.expenseslog.ui.l2.L2.orange), modifier = Modifier.widthIn(min = 16.dp),
                            textStyle = TextStyle(fontFamily = Geist, fontSize = 16.sp, fontWeight = FontWeight(600), color = C.ink, fontFeatureSettings = TNUM, textAlign = androidx.compose.ui.text.style.TextAlign.End), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    if (parts.size > 2) Box(Modifier.size(32.dp).clip(CircleShape).clickable { parts.remove(p) }, contentAlignment = Alignment.Center) {
                        Icon(L.Close, "Remove part", tint = Color(0xFF5A6271), modifier = Modifier.size(16.dp)) }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECEEF2)))
            Row(Modifier.fillMaxWidth().clickable { parts.add(Part(if (left > 0) (left / 100).toString() else "", null, null)) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(38.dp).then(Modifier.drawBehind { drawRoundRect(Color(0xFFB1B8C3), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))) }), contentAlignment = Alignment.Center) {
                    Icon(L.Add, null, tint = C.ink, modifier = Modifier.size(18.dp)) }
                T("Add a part", 15, 600)
            }
        }
        // ₹0 left in green, otherwise amber; the bar fills as parts are assigned.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (g) Color(0xFFE7F4EC) else Color(0xFFFBF1D6)).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth()) {
                T(if (left < 0) Money.format(-left) + " too much" else Money.format(left) + " left to assign", 14, 600, if (g) Color(0xFF0E6A33) else Color(0xFF7A5500), modifier = Modifier.weight(1f), maxLines = 1)
                T(Money.format(assigned) + " of " + Money.format(total), 14, 400, if (g) Color(0xFF3F5E4B) else Color(0xFF6B5418), num = true, maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .7f))) {
                Box(Modifier.fillMaxWidth((assigned.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(if (g) Color(0xFF1E9E57) else if (left < 0) Color(0xFFDC3B2F) else Color(0xFFF2B705)))
            }
        }
        app.expenseslog.ui.l2.UnderKeyboard { CButton("Save split", ok) { onSave(parts.map { LedgerRepository.SplitPart(Money.parse(it.amount)!!, it.cat!!, it.sub) }) } }
    } } }
    picking?.let { p ->
        var making by remember { mutableStateOf(false) }
        val cats = (if (t.isCredit) Catalog.income() else Catalog.expense())
        KSheet({ picking = null }) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            CSheetHead("Category for " + Money.format(Money.parse(p.amount) ?: 0), null) { picking = null }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                CatPicker(cats, p.cat, p.sub, { if (it != p.cat) p.sub = null; p.cat = it }, { p.sub = it }, onNew = if (t.isCredit) null else ({ making = true }))
            }
            CButton("Done", filled(p)) { picking = null }
        } } }
        if (making) app.expenseslog.ui.settings.NewCategoryHere({ making = false }) { p.cat = it; p.sub = null; making = false }
    }
}

/** 7.8 Not a spend. */
@Composable
fun NotSpendingSheet(t: TransactionEntity, onClose: () -> Unit, onSave: (NotSpending, Boolean) -> Unit) {
    var kind by remember { mutableStateOf<NotSpending?>(null) }
    var always by remember { mutableStateOf(false) }
    // E2 (board NotExpense): icon rows with the ring on the right, nothing picked at first, Save once one is.
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CSheetHead("This isn’t spending", "It stays in search but leaves your totals.", onClose)
        Column {
            listOf(
                Triple(NotSpending.OWN_ACCOUNT, L.SwapHoriz, "Transfer to my own account" to "Moving money between your accounts"),
                Triple(NotSpending.CARD_BILL, L.CreditCard, "Card bill payment" to "Paying off a card you already track"),
                Triple(NotSpending.REFUND, L.CallReceived, "Refund" to "Money back for something you bought"),
                Triple(NotSpending.NOT_EXPENSE, L.CircleSlash, "Something else" to "Anything that shouldn’t count"),
            ).forEachIndexed { i, (k, icon, text) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECEEF2)))
                Row(Modifier.fillMaxWidth().clickable { kind = k }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFF1F2F4)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = C.ink, modifier = Modifier.size(19.dp)) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T(text.first, 15, 600); T(text.second, 13, 400, C.t3) }
                    app.expenseslog.ui.l2.RadioMark(kind == k)
                }
            }
        }
        if (t.payeeKey != null) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFF1F2F4)).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T("Do this for " + Ledger.title(t) + " from now on", 15, 600)
                T("Saves a rule you can change in Settings", 13, 400, C.t3)
            }
            CSwitch(always) { always = it }
        }
        if (kind == null) T("Pick what it was to save.", 13, 400, C.t3, align = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
        CButton("Save", enabled = kind != null) { kind?.let { onSave(it, always) } }
    } } }
}
