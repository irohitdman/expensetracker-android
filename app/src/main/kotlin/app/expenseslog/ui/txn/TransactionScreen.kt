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
    val spend = Catalog.expense()
    val tiles = if (other) Catalog.income() + spend.drop(8) else spend.take(8)
    val done = cat != null && (sub != null || Catalog.subs(cat!!).isEmpty())
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CSheetHead("Change category", Ledger.title(t).substringBefore(" · ") + " · " + Money.format(t.amountPaise) + " · now " + Catalog.label(t.categoryKey, t.subcategoryKey), onClose)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            CatPicker(tiles, cat, sub, { if (it != cat) sub = null; cat = it }, { sub = it })
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallChip(if (other) "Spending" else "Other", L.MoreHoriz, false) { other = !other; cat = null; sub = null }
                SmallChip("Transfer", L.SwapHoriz, cat == "transfers") { cat = "transfers"; sub = "transfers.own_account" }
                SmallChip("Not a spend", L.Block, false) { onSave("__not_spending", null) }
            }
        }
        CButton("Done", done) { cat?.let { onSave(it, sub) } }
    } } }
}

@Composable
private fun SmallChip(text: String, icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Row(Modifier.height(34.dp).clip(CircleShape).background(if (on) C.ink else C.white).then(if (on) Modifier else Modifier.border(1.dp, C.ring, CircleShape)).clickable(onClick = onClick).padding(horizontal = 12.dp),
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
        CSheetHead("Use $label for $name?", "You have $others other $name payment" + if (others == 1) "." else "s.", onClose)
        Column {
            CRadio("Only this one", "The rest stay as they are", choice == ApplyTo.ONLY_THIS, { choice = ApplyTo.ONLY_THIS })
            CRadio("This and future $name payments", "New $name SMS go straight to $label", choice == ApplyTo.THIS_AND_FUTURE, { choice = ApplyTo.THIS_AND_FUTURE })
            CRadio("All past and future", "Also changes the $others earlier payment" + if (others == 1) "" else "s", choice == ApplyTo.ALL_PAST_AND_FUTURE, { choice = ApplyTo.ALL_PAST_AND_FUTURE }, divider = false)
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
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            parts.forEach { p ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(16.dp)).background(C.line2).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        T("₹", 18, 600, Color(0xFF5A6271))
                        BasicTextField(p.amount, { v -> p.amount = v.filter { it.isDigit() || it == '.' } }, singleLine = true,
                            textStyle = TextStyle(fontFamily = Geist, fontSize = 18.sp, fontWeight = FontWeight(600), color = C.ink, fontFeatureSettings = TNUM), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    val c = p.cat
                    if (c != null) Row(Modifier.height(40.dp).widthIn(max = 200.dp).clip(CircleShape).background(catSoft(c)).clickable { picking = p }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(iconVector(Catalog.icon(c)), null, tint = catColor(c), modifier = Modifier.size(16.dp))
                        T(if (filled(p)) Catalog.label(c, p.sub) else Catalog.categoryName(c) + " › pick one", 14, 600, catColor(c), maxLines = 1)
                    } else Box(Modifier.height(40.dp).clip(CircleShape).background(C.white).border(1.dp, C.ring, CircleShape).clickable { picking = p }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T("Pick category", 14, 600, maxLines = 1) }
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = parts.size > 2) { parts.remove(p) }, contentAlignment = Alignment.Center) {
                        Icon(L.Close, "Remove part", tint = if (parts.size > 2) Color(0xFF5A6271) else C.disabled, modifier = Modifier.size(18.dp))
                    }
                }
            }
            val r = RoundedCornerShape(16.dp)
            Row(Modifier.fillMaxWidth().height(48.dp).clip(r).border(1.5.dp, Color(0xFFC9C1B9), r).clickable { parts.add(Part(if (left > 0) (left / 100).toString() else "", null, null)) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                Icon(L.Add, null, tint = C.ink, modifier = Modifier.size(18.dp)); T("Add a part", 15, 600)
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (g) C.downBg else C.soft).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (g) { Icon(L.Check, null, tint = C.downFg, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
            T(if (left < 0) Money.format(-left) + " too much" else Money.format(left) + " left to assign", 15, 600, if (g) C.downFg else C.rust, modifier = Modifier.weight(1f), maxLines = 1)
            T(Money.format(assigned) + " of " + Money.format(total), 15, 600, if (g) C.downFg else C.rust, num = true, maxLines = 1)
        }
        CButton("Save split", ok) { onSave(parts.map { LedgerRepository.SplitPart(Money.parse(it.amount)!!, it.cat!!, it.sub) }) }
    } } }
    picking?.let { p ->
        val cats = (if (t.isCredit) Catalog.income() else Catalog.expense()).take(8)
        KSheet({ picking = null }) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            CSheetHead("Category for " + Money.format(Money.parse(p.amount) ?: 0), null) { picking = null }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                CatPicker(cats, p.cat, p.sub, { if (it != p.cat) p.sub = null; p.cat = it }, { p.sub = it })
            }
            CButton("Done", filled(p)) { picking = null }
        } } }
    }
}

/** 7.8 Not a spend. */
@Composable
fun NotSpendingSheet(t: TransactionEntity, onClose: () -> Unit, onSave: (NotSpending, Boolean) -> Unit) {
    var kind by remember { mutableStateOf(NotSpending.OWN_ACCOUNT) }
    var always by remember { mutableStateOf(false) }
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CSheetHead("This isn’t spending", "It still shows in Search but won’t count in your totals.", onClose)
        Column {
            CRadio("Transfer to my own account", "Moving money between your accounts", kind == NotSpending.OWN_ACCOUNT, { kind = NotSpending.OWN_ACCOUNT })
            CRadio("Card bill payment", "Paying off a credit card you already track", kind == NotSpending.CARD_BILL, { kind = NotSpending.CARD_BILL })
            CRadio("Refund", "Money coming back for something you bought", kind == NotSpending.REFUND, { kind = NotSpending.REFUND })
            CRadio("Not a spend", "Anything else that shouldn’t count", kind == NotSpending.NOT_EXPENSE, { kind = NotSpending.NOT_EXPENSE }, divider = false)
        }
        if (t.payeeKey != null) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.line2).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T("Do this for " + Ledger.title(t) + " from now on", 15, 500)
                T("Saves a rule you can change in Settings", 13, 400, C.t3)
            }
            CSwitch(always) { always = it }
        }
        CButton("Save") { onSave(kind, always) }
    } } }
}
