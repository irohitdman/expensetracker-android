package app.expenseslog.ui.payment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.withStyle
import app.expenseslog.data.InstrumentEntity
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Dates
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.kit.KCard
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.KSwitch
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.PillButton
import app.expenseslog.ui.kit.PillStyle
import app.expenseslog.ui.kit.RadioDot
import app.expenseslog.ui.kit.SheetHeader
import app.expenseslog.ui.kit.TopBar
import app.expenseslog.ui.kit.VGap
import app.expenseslog.ui.kit.modeIconVector
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KShape
import app.expenseslog.ui.theme.KType

/*
 * Payment mode screens (approved spec, 2026-10-31): picking = B (one "Paid with" row that opens
 * a sheet), rows = B (badge on the category icon). Modes are always neutral: ink or ground.
 */

/** Neutral chip: mode icon and "UPI · HDFC ••1234". */
@Composable
fun PaidWithChip(modeKey: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier.height(32.dp).clip(KShape.pill).background(K.ground).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(modeIconVector(PaymentModes.byKey(modeKey).icon), null, tint = K.ink, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = KType.chip.copy(fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)), color = K.ink)
    }
}

/** Accounts the sheet offers for [modeKey]: cards for Card, bank accounts for UPI / Bank / Auto-debit. */
fun accountsFor(modeKey: String, all: List<InstrumentEntity>): List<InstrumentEntity> = all.filter { !it.hidden }.filter {
    when (modeKey) {
        PaymentModes.CARD -> it.type == "CREDIT_CARD" || it.type == "DEBIT_CARD"
        PaymentModes.WALLET -> it.type == "WALLET"
        PaymentModes.UPI, PaymentModes.BANK, PaymentModes.AUTO_DEBIT -> it.type == "ACCOUNT" || it.type == "UNKNOWN" || it.type == "UPI_LITE"
        else -> false
    }
}

/**
 * Add expense › Paid with: Cash first, then accounts grouped by UPI / Cards / Bank and wallets /
 * Your own, each with a radio. "Add a mode or account" at the bottom.
 */
@Composable
fun PaidWithSheet(vm: KharchaViewModel, mode0: String, account0: Long?, onPick: (String, Long?) -> Unit, onClose: () -> Unit) {
    // 6.3 (0.10.1): a tap picks a row; Done at the bottom confirms, as on the board.
    var mode by remember { mutableStateOf(mode0) }
    var account by remember { mutableStateOf(account0) }
    val pick: (String, Long?) -> Unit = { m, a -> mode = m; account = a }
    val instruments by vm.instruments.collectAsState()
    val custom by vm.paymentModes.collectAsState()
    var adding by remember { mutableStateOf(false) }
    KSheet(onClose) {
        app.expenseslog.ui.canvas.CanvasSized { app.expenseslog.ui.l2.L2SheetHead("Paid with", null, onClose) }
        VGap(8.dp)
        Column(Modifier.verticalScroll(rememberScrollState()).weight(1f, fill = false)) {
            PickRow(PaymentModes.CASH, "Cash", "Last used for spends you add", mode == PaymentModes.CASH) { pick(PaymentModes.CASH, null) }
            val banks = accountsFor(PaymentModes.BANK, instruments)
            val cards = accountsFor(PaymentModes.CARD, instruments)
            val wallets = accountsFor(PaymentModes.WALLET, instruments)
            if (banks.isNotEmpty()) {
                GroupTitle("UPI apps")
                banks.forEach { i -> PickRow(PaymentModes.UPI, "UPI · " + vm.accountLabel(i), null, mode == PaymentModes.UPI && account == i.id) { pick(PaymentModes.UPI, i.id) } }
            }
            if (cards.isNotEmpty()) {
                GroupTitle("Cards and accounts")
                cards.forEach { i ->
                    PickRow(PaymentModes.CARD, vm.accountLabel(i), if (i.type == "CREDIT_CARD") "Credit card" else "Debit card",
                        mode == PaymentModes.CARD && account == i.id) { pick(PaymentModes.CARD, i.id) }
                }
            }
            GroupTitle("Bank and wallets")
            banks.forEach { i -> PickRow(PaymentModes.BANK, "Bank transfer · " + vm.accountLabel(i), null, mode == PaymentModes.BANK && account == i.id) { pick(PaymentModes.BANK, i.id) } }
            if (banks.isEmpty()) PickRow(PaymentModes.BANK, "Bank transfer", null, mode == PaymentModes.BANK && account == null) { pick(PaymentModes.BANK, null) }
            wallets.forEach { i -> PickRow(PaymentModes.WALLET, vm.accountLabel(i), "Wallet", mode == PaymentModes.WALLET && account == i.id) { pick(PaymentModes.WALLET, i.id) } }
            if (wallets.isEmpty()) PickRow(PaymentModes.WALLET, "Wallet", null, mode == PaymentModes.WALLET && account == null) { pick(PaymentModes.WALLET, null) }
            if (banks.isEmpty()) {
                PickRow(PaymentModes.UPI, "UPI", null, mode == PaymentModes.UPI && account == null) { pick(PaymentModes.UPI, null) }
            }
            if (cards.isEmpty()) PickRow(PaymentModes.CARD, "Card", null, mode == PaymentModes.CARD && account == null) { pick(PaymentModes.CARD, null) }
            val own = custom.filter { !it.hidden }
            if (own.isNotEmpty()) {
                GroupTitle("Your own")
                own.forEach { m -> PickRow(m.key, m.name, null, mode == m.key) { pick(m.key, null) } }
            }
            VGap(8.dp)
            Row(
                Modifier.fillMaxWidth().clip(KShape.field).clickable { adding = true }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(K.ground), contentAlignment = Alignment.Center) {
                    Icon(L.Add, null, tint = K.ink, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text("Add a mode or account", style = KType.rowMedium, color = K.ink)
            }
        }
        VGap(12.dp)
        app.expenseslog.ui.canvas.CanvasSized { app.expenseslog.ui.l2.L2Button("Done") { onPick(mode, account) } }
    }
    if (adding) AddModeOrAccountSheet(vm, onClose = { adding = false })
}

@Composable
private fun GroupTitle(text: String) =
    app.expenseslog.ui.canvas.T(text, 13, 600, Color(0xFF5A6271), modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))

@Composable
private fun PickRow(modeKey: String, title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(Color(0xFFF3F4F7)), contentAlignment = Alignment.Center) {
            Icon(modeIconVector(PaymentModes.byKey(modeKey).icon), null, tint = Color(0xFF14171C), modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            app.expenseslog.ui.canvas.T(title, 16, 600, Color(0xFF14171C))
            if (subtitle != null) app.expenseslog.ui.canvas.T(subtitle, 13, 400, Color(0xFF6B7280))
        }
        RadioDot(selected)
    }
}

/** Change how it was paid: 6 mode chips (3×2), then accounts for the chosen mode. This spend only. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangeModeSheet(vm: KharchaViewModel, t: TransactionEntity, onClose: () -> Unit) {
    val instruments by vm.instruments.collectAsState()
    val custom by vm.paymentModes.collectAsState()
    var mode by remember(t.id) { mutableStateOf(PaymentModes.keyOf(t)) }
    var account by remember(t.id) { mutableStateOf(t.instrumentId) }
    val sub = if (t.source == app.expenseslog.data.TxnSource.SMS && t.paymentMode == null) {
        val acct = instruments.firstOrNull { it.id == t.instrumentId }?.let { vm.accountLabel(it) }
        "The SMS said " + PaymentModes.of(t).name + (if (acct != null) " from $acct." else ".")
    } else Money.format(t.amountPaise) + " · " + Ledger.title(t)
    KSheet(onClose) { app.expenseslog.ui.canvas.CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        app.expenseslog.ui.canvas.CSheetHead("How was it paid?", sub, onClose)
        val modes = PaymentModes.BUILT_IN + custom.filter { !it.hidden }.map { PaymentModes.Mode(it.key, it.name, it.icon, false) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { modes.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { m ->
                    val on = m.key == mode
                    Row(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(if (on) K.ink else app.expenseslog.ui.canvas.C.line2)
                        .clickable { mode = m.key; if (accountsFor(m.key, instruments).none { it.id == account }) account = null },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                        Icon(modeIconVector(m.icon), null, tint = if (on) Color.White else K.ink, modifier = Modifier.size(16.dp))
                        app.expenseslog.ui.canvas.T(if (m.key == PaymentModes.BANK) "Bank" else m.name, 14, 600, if (on) Color.White else K.ink, maxLines = 1)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        } }
        val accts = accountsFor(mode, instruments)
        if (accts.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(app.expenseslog.ui.canvas.C.line2).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            app.expenseslog.ui.canvas.T((if (mode == PaymentModes.BANK) "Bank" else PaymentModes.byKey(mode).name) + " from", 13, 600, Color(0xFF5A6271))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accts.forEach { i ->
                    val on = account == i.id
                    Box(Modifier.height(32.dp).clip(KShape.pill).background(if (on) K.ink else Color.White).then(if (on) Modifier else Modifier.border(1.dp, app.expenseslog.ui.canvas.C.ring, KShape.pill)).clickable { account = i.id }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        app.expenseslog.ui.canvas.T(vm.accountLabel(i), 13, 500, if (on) Color.White else K.ink, maxLines = 1)
                    }
                }
            }
        }
        app.expenseslog.ui.canvas.T("This changes only this spend.", 13, 400, app.expenseslog.ui.canvas.C.t3)
        app.expenseslog.ui.canvas.CButton("Save", height = 52) { vm.setPaymentMode(t.id, mode, account); onClose() }
    } } }
}

/** "Add a mode or account": a card or bank account (bank + last 4), or your own mode. */
@Composable
fun AddModeOrAccountSheet(vm: KharchaViewModel, onClose: () -> Unit, startWithMode: Boolean = false) {
    var ownMode by remember { mutableStateOf(startWithMode) }
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("ACCOUNT") }
    var icon by remember { mutableStateOf(PaymentModes.USER_ICONS[6]) }
    KSheet(onClose) {
        SheetHeader(if (ownMode) "Your own mode" else "Add an account", if (ownMode) "For things like a meal card. Only set by hand." else "Only the last 4 digits are kept.", onClose)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Seg("Account", !ownMode) { ownMode = false }
            Seg("Your own mode", ownMode) { ownMode = true }
        }
        VGap(14.dp)
        if (ownMode) {
            Field("Name, like Meal card", name, { name = it })
            VGap(14.dp)
            Text("Icon", style = KType.chip, color = K.text2)
            VGap(8.dp)
            PaymentModes.USER_ICONS.chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { ic ->
                        Box(
                            Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (ic == icon) K.ink else K.ground).clickable { icon = ic },
                            contentAlignment = Alignment.Center,
                        ) { Icon(modeIconVector(ic), ic, tint = if (ic == icon) Color.White else K.ink, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
            VGap(10.dp)
            app.expenseslog.ui.l2.UnderKeyboard { PillButton("Add mode", { vm.addPaymentMode(name.trim(), icon); onClose() }, Modifier.fillMaxWidth(), enabled = name.isNotBlank()) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Seg("Bank account", type == "ACCOUNT") { type = "ACCOUNT" }
                Seg("Debit card", type == "DEBIT_CARD") { type = "DEBIT_CARD" }
                Seg("Credit card", type == "CREDIT_CARD") { type = "CREDIT_CARD" }
            }
            VGap(12.dp)
            Field("Bank, like HDFC", bank, { bank = it })
            VGap(10.dp)
            Field("Last 4 digits", last4, { v -> last4 = v.filter { it.isDigit() }.take(4) }, KeyboardType.Number)
            VGap(14.dp)
            app.expenseslog.ui.l2.UnderKeyboard { PillButton("Add account", { vm.addAccount(bank.trim().uppercase(), type, last4, null); onClose() }, Modifier.fillMaxWidth(),
                enabled = bank.isNotBlank() && last4.length == 4) }
        }
    }
}

@Composable
private fun Seg(text: String, on: Boolean, onClick: () -> Unit) =
    Text(text, style = KType.chip, color = if (on) Color.White else K.ink,
        modifier = Modifier.clip(KShape.pill).background(if (on) K.ink else K.ground).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp))

@Composable
private fun Field(hint: String, value: String, onChange: (String) -> Unit, type: KeyboardType = KeyboardType.Text) =
    app.expenseslog.ui.canvas.CanvasSized { app.expenseslog.ui.l2.L2Field(value, onChange, hint, keyboardType = type, modifier = Modifier.fillMaxWidth()) }

/** Settings › Payment modes: modes with their accounts, tagged SMS / NAMED / YOURS. */
@Composable
fun PaymentModesScreen(vm: KharchaViewModel, onBack: () -> Unit) {
    val instruments by vm.instruments.collectAsState()
    val custom by vm.paymentModes.collectAsState()
    var editing by remember { mutableStateOf<InstrumentEntity?>(null) }
    var adding by remember { mutableStateOf<Boolean?>(null) }
    editing?.let { i -> androidx.activity.compose.BackHandler { editing = null }; AccountEditScreen(vm, i) { editing = null }; return }
    if (adding == true) { androidx.activity.compose.BackHandler { adding = null }; NewModeScreen(vm) { adding = null }; return }
    Column(Modifier.fillMaxSize().background(K.ground)) {
        TopBar("Payment modes", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Read from each SMS. Spends you add yourself start as Cash.", style = KType.meta.copy(fontSize = 14.sp), color = K.text2)
            VGap(12.dp)
            val groups = listOf(
                PaymentModes.BUILT_IN[0] to emptyList(),
                PaymentModes.BUILT_IN[1] to accountsFor(PaymentModes.UPI, instruments + instruments.filter { it.hidden }),
                PaymentModes.BUILT_IN[2] to instruments.filter { it.type == "CREDIT_CARD" || it.type == "DEBIT_CARD" },
                PaymentModes.BUILT_IN[3] to emptyList(),
                PaymentModes.BUILT_IN[4] to instruments.filter { it.type == "WALLET" },
                PaymentModes.BUILT_IN[5] to emptyList(),
            )
            groups.forEach { (m, accts) ->
                KCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(K.ground), contentAlignment = Alignment.Center) {
                            Icon(modeIconVector(m.icon), null, tint = K.tileIcon, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name, style = KType.rowMedium, color = K.ink)
                            Text(when (m.key) {
                                PaymentModes.CASH -> "Default for spends you add"
                                PaymentModes.BANK, PaymentModes.AUTO_DEBIT -> "Uses your bank accounts"
                                else -> if (accts.isEmpty()) "None found yet" else "${accts.size} account" + if (accts.size == 1) "" else "s"
                            }, style = KType.meta, color = K.text3)
                        }
                    }
                    accts.distinctBy { it.id }.forEach { i ->
                        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(K.line))
                        Row(Modifier.fillMaxWidth().clickable { editing = i }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(52.dp))
                            Column(Modifier.weight(1f)) {
                                Text(vm.accountLabel(i), style = KType.row, color = if (i.hidden) K.hint else K.ink)
                                Text(listOfNotNull(i.bank, if (i.type == "CREDIT_CARD") "Credit" else if (i.type == "DEBIT_CARD") "Debit" else null,
                                    if (i.hidden) "Hidden" else null).joinToString(" · "), style = KType.meta, color = K.text3)
                            }
                            Tag(if (i.nickname != null) "NAMED" else "SMS")
                        }
                    }
                }
            }
            if (custom.isNotEmpty()) {
                Text("Your own", style = KType.chip, color = K.text2, modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp))
                KCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    custom.forEachIndexed { idx, m ->
                        if (idx > 0) Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(K.line))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(K.ground), contentAlignment = Alignment.Center) {
                                Icon(modeIconVector(m.icon), null, tint = K.tileIcon, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(m.name, style = KType.rowMedium, color = K.ink, modifier = Modifier.weight(1f))
                            Tag("YOURS")
                        }
                    }
                }
            }
            VGap(16.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Account", { adding = false }, Modifier.weight(1f), style = PillStyle.LIGHT, leading = L.Add, height = 48.dp)
                PillButton("Your own mode", { adding = true }, Modifier.weight(1.3f), style = PillStyle.LIGHT, leading = L.Add, height = 48.dp)
            }
            VGap(40.dp)
        }
    }
    if (adding == false) AddModeOrAccountSheet(vm, onClose = { adding = null }, startWithMode = false)
}

@Composable
private fun Tag(text: String) = Text(text, style = KType.tiny.copy(fontSize = 11.sp), color = K.text2,
    modifier = Modifier.clip(RoundedCornerShape(6.dp)).border(1.dp, K.ring, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))

/** Account edit: name, credit/debit, bank and last 4, date found, "Hide this card". */
/** 10.8 Name an account. */
@Composable
private fun AccountEditScreen(vm: KharchaViewModel, i: InstrumentEntity, onClose: () -> Unit) = app.expenseslog.ui.canvas.CanvasSized {
    val C = app.expenseslog.ui.canvas.C; val g = Color(0xFF5A6271)
    var name by remember(i.id) { mutableStateOf(i.nickname ?: "") }
    var type by remember(i.id) { mutableStateOf(i.type) }
    val card = i.type == "CREDIT_CARD" || i.type == "DEBIT_CARD"
    val txns by vm.txns.collectAsState()
    val ym = java.time.YearMonth.now()
    val month = txns.filter { it.instrumentId == i.id && Ledger.isSpend(it) && java.time.YearMonth.from(Ledger.day(it)) == ym }.sumOf { it.amountPaise }
    val first = txns.filter { it.instrumentId == i.id }.minOfOrNull { it.occurredAt }
    val noun = if (card) "card" else "account"
    @Composable fun T(s: String, z: Int, w: Int = 400, c: Color = C.ink, m: Modifier = Modifier) = app.expenseslog.ui.canvas.T(s, z, w, c, maxLines = 2, modifier = m)
    @Composable fun Line(k: String, div: Boolean = true, v: @Composable () -> Unit) { Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { T(k, 15, 400, g); v() }; if (div) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line)) }
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().navigationBarsPadding().padding(top = 8.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) { Box(Modifier.align(Alignment.CenterStart)) { app.expenseslog.ui.kit.CircleButton(L.KeyboardArrowLeft, "Back", onClose) }; T(if (card) "Card" else "Account", 17, 600) }
        Column(Modifier.weight(1f).padding(top = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(24.dp)).background(C.ink).padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { T(i.bank + if (card) " · " + (if (type == "CREDIT_CARD") "Credit" else "Debit") else "", 13, 400, Color(0xFFCFC8C0)); Icon(modeIconVector(if (card) "credit-card" else "landmark"), null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                T(name.ifBlank { vm.accountLabel(i) }, 24, 600, C.white)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { T("•••• " + i.last4, 14, 500, C.white); T(Money.whole(month) + " this month", 13, 400, Color(0xFFCFC8C0)) }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.white).padding(horizontal = 16.dp, vertical = 2.dp)) {
                Line("Name") { BasicTextField(name, { name = it }, singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(app.expenseslog.ui.l2.L2.orange), textStyle = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(600), color = C.ink, textAlign = androidx.compose.ui.text.style.TextAlign.End), modifier = Modifier.width(200.dp)) }
                Line("Mode") { T(if (card) "Card" else "Bank", 15, 600) }
                if (card) Line("Type") { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf("CREDIT_CARD" to "Credit", "DEBIT_CARD" to "Debit").forEach { (v, l) -> val on = type == v
                    Box(Modifier.height(32.dp).clip(CircleShape).background(if (on) C.ink else C.line2).clickable { type = v }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(l, 13, 500, if (on) C.white else C.ink) } } } }
                Line("Bank and last 4") { T(i.bank + " ••" + i.last4, 15, 600) }
                Line("Found", div = false) { T(first?.let { "From SMS · " + Dates.dayMonth(Dates.date(it)) } ?: "Added by you", 15, 600) }
            }
            if (card) T("Paying this card’s bill goes to Transfers, so the spends aren’t counted twice.", 13, 400, C.t3)
        }
        app.expenseslog.ui.canvas.CButton("Save") { vm.updateAccount(i.id, name, type, i.hidden); onClose() }
        T(if (i.hidden) "Show this $noun" else "Hide this $noun", 14, 600, g, Modifier.fillMaxWidth().clickable { vm.updateAccount(i.id, name, type, !i.hidden); onClose() }.padding(14.dp).wrapContentWidth())
    }
}

/** 10.9 New mode. */
@Composable
private fun NewModeScreen(vm: KharchaViewModel, onClose: () -> Unit) = app.expenseslog.ui.canvas.CanvasSized {
    val C = app.expenseslog.ui.canvas.C
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(PaymentModes.USER_ICONS[6]) }
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding().navigationBarsPadding().padding(top = 8.dp, start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) { Box(Modifier.align(Alignment.CenterStart)) { app.expenseslog.ui.kit.CircleButton(L.Close, "Close", onClose) }; app.expenseslog.ui.canvas.T("New mode", 17, 600) }
        Box(Modifier.align(Alignment.CenterHorizontally).size(72.dp).clip(RoundedCornerShape(22.dp)).background(C.ink), contentAlignment = Alignment.Center) { Icon(modeIconVector(icon), null, tint = C.white, modifier = Modifier.size(30.dp)) }
        Row(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(20.dp)).background(C.white).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            app.expenseslog.ui.canvas.T("Name", 15, 400, Color(0xFF5A6271))
            Box(Modifier.width(220.dp), contentAlignment = Alignment.CenterEnd) { if (name.isEmpty()) app.expenseslog.ui.canvas.T("Meal card", 15, 400, Color(0xFF8E95A2))
                BasicTextField(name, { name = it }, singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(app.expenseslog.ui.l2.L2.orange), textStyle = androidx.compose.ui.text.TextStyle(fontFamily = app.expenseslog.ui.theme.Geist, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(600), color = C.ink, textAlign = androidx.compose.ui.text.style.TextAlign.End), modifier = Modifier.fillMaxWidth()) }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.white).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            app.expenseslog.ui.canvas.T("Icon", 13, 600, Color(0xFF5A6271))
            PaymentModes.USER_ICONS.chunked(5).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { ic -> Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(16.dp)).background(if (ic == icon) C.ink else C.line2).clickable { icon = ic }, contentAlignment = Alignment.Center) { Icon(modeIconVector(ic), ic, tint = if (ic == icon) C.white else C.ink, modifier = Modifier.size(20.dp)) } }; repeat(5 - row.size) { Spacer(Modifier.weight(1f)) } } }
        }
        app.expenseslog.ui.canvas.T("Your own modes are only picked by hand, for spends that never send an SMS. Examples: a meal card, the office card, money a friend paid for you.", 13, 400, C.t3, lh = 1.4f, modifier = Modifier.weight(1f))
        app.expenseslog.ui.canvas.CButton("Add mode", name.isNotBlank()) { vm.addPaymentMode(name.trim(), icon); onClose() }
    }
}

/** Spending › How you paid: a stacked bar in ink shades, then a row per mode. */
@Composable
fun HowYouPaidCard(spends: List<TransactionEntity>, onMode: (String) -> Unit) {
    if (spends.isEmpty()) return
    val total = spends.sumOf { it.amountPaise }.coerceAtLeast(1)
    val byMode = spends.groupBy { PaymentModes.keyOf(it) }.map { (k, v) -> Triple(k, v.size, v.sumOf { it.amountPaise }) }.sortedByDescending { it.third }
    val shades = listOf(Color(0xFF161412), Color(0xFF4A443F), Color(0xFF7A736C), Color(0xFFA59E97), Color(0xFFCFC8C0), Color(0xFFE4DED7))
    KCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), padding = 18.dp) {
        Text("How you paid", style = KType.cardTitle, color = K.ink)
        VGap(12.dp)
        Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            byMode.forEachIndexed { i, (_, _, amt) -> Box(Modifier.weight(amt.toFloat().coerceAtLeast(1f)).height(10.dp).clip(KShape.pill).background(shades[i.coerceAtMost(shades.size - 1)])) }
        }
        VGap(8.dp)
        byMode.forEachIndexed { i, (k, n, amt) ->
            val m = PaymentModes.byKey(k)
            Row(Modifier.fillMaxWidth().clickable { onMode(k) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(shades[i.coerceAtMost(shades.size - 1)]))
                Spacer(Modifier.width(10.dp))
                Icon(modeIconVector(m.icon), null, tint = K.ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = KType.rowMedium, color = K.ink)
                    Text("${amt * 100 / total}% · $n spend" + if (n == 1) "" else "s", style = KType.meta, color = K.text3)
                }
                Text(Money.whole(amt), style = KType.amount, color = K.ink)
                Icon(L.KeyboardArrowRight, null, tint = K.text2, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Activity › Paid with filter: multi-select of modes with count and amount, cards under Card. */
@Composable
fun PaidWithFilterSheet(vm: KharchaViewModel, txns: List<TransactionEntity>, selected: Set<String>, onApply: (Set<String>) -> Unit, onClose: () -> Unit) {
    val instruments by vm.instruments.collectAsState()
    var picked by remember { mutableStateOf(selected) }
    val spends = txns.filter { Ledger.isSpend(it) }
    fun countOf(f: (TransactionEntity) -> Boolean) = spends.filter(f).let { it.size to it.sumOf { t -> t.amountPaise } }
    fun matches(t: TransactionEntity, set: Set<String>) = set.isEmpty() || PaymentModes.keyOf(t) in set || "acct:${t.instrumentId}" in set
    KSheet(onClose) {
        SheetHeader("Paid with", "Pick one or more", onClose)
        Column(Modifier.verticalScroll(rememberScrollState()).weight(1f, fill = false)) {
            PaymentModes.all().forEach { m ->
                val (n, amt) = countOf { PaymentModes.keyOf(it) == m.key }
                FilterRow(m.icon, m.name, "$n · " + Money.whole(amt), m.key in picked, indent = false) {
                    picked = if (m.key in picked) picked - m.key else picked + m.key
                }
                if (m.key == PaymentModes.CARD) instruments.filter { it.type == "CREDIT_CARD" || it.type == "DEBIT_CARD" }.forEach { i ->
                    val key = "acct:${i.id}"
                    val (cn, ca) = countOf { it.instrumentId == i.id }
                    FilterRow("credit-card", vm.accountLabel(i), "$cn · " + Money.whole(ca), key in picked, indent = true) {
                        picked = if (key in picked) picked - key else picked + key
                    }
                }
            }
        }
        VGap(12.dp)
        val n = spends.count { matches(it, picked) }
        PillButton("Show $n spend" + if (n == 1) "" else "s", { onApply(picked) }, Modifier.fillMaxWidth())
    }
}

/** True when [t] passes the Paid with filter. */
fun paidWithMatches(t: TransactionEntity, set: Set<String>) = set.isEmpty() || PaymentModes.keyOf(t) in set || "acct:${t.instrumentId}" in set

@Composable
private fun FilterRow(icon: String, title: String, meta: String, on: Boolean, indent: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = if (indent) 44.dp else 0.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(modeIconVector(icon), null, tint = K.ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = KType.rowMedium, color = K.ink)
            Text(meta, style = KType.meta, color = K.text3)
        }
        app.expenseslog.ui.kit.CheckBox(on)
    }
}

/** The SMS with the words that gave the mode away highlighted. */
@Composable
fun SmsWithEvidence(body: String, modeKey: String) {
    val range = PaymentModes.evidence(modeKey, body)
    val text = androidx.compose.ui.text.buildAnnotatedString {
        if (range == null) append(body) else {
            append(body.substring(0, range.first))
            withStyle(androidx.compose.ui.text.SpanStyle(background = Color(0xFFFFE2CC), color = K.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) {
                append(body.substring(range.first, range.last + 1))
            }
            append(body.substring(range.last + 1))
        }
    }
    Text(text, style = KType.meta.copy(fontSize = 14.sp, lineHeight = 20.sp), color = K.text2)
}

/** Note under the Paid with row on a transaction. */
fun paidWithNote(t: TransactionEntity, body: String?): String = when {
    t.paymentMode != null -> "Set by you. Tap to change."
    t.source != app.expenseslog.data.TxnSource.SMS -> "Added by you. Tap to change."
    PaymentModes.guessed(t) -> "Guessed: the SMS doesn't say. Tap to change."
    else -> {
        val r = body?.let { PaymentModes.evidence(PaymentModes.keyOf(t), it) }
        if (r != null) "Read from “" + body.substring(r.first, r.last + 1) + "” in the SMS. Tap to change." else "Read from the SMS. Tap to change."
    }
}

@Suppress("unused") private fun dateFound(t: Long) = Dates.dayMonth(Dates.date(t))
