package app.expenseslog.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import app.expenseslog.ui.l2.searchShared
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnStatus
import app.expenseslog.data.TxnType
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.Ledger
import app.expenseslog.ui.Money
import app.expenseslog.ui.canvas.*
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.catColor
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.kit.modeIconVector
import app.expenseslog.ui.theme.Geist
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JText
import java.util.Locale

private val T635 = Color(0xFF5A6271)
private val wd = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
enum class Kind { EXPENSES, INCOME, TRANSFERS }
private data class Filters(val kinds: Set<Kind> = emptySet(), val cats: Set<String> = emptySet(), val paid: Set<String> = emptySet(), val from: LocalDate? = null, val to: LocalDate? = null) {
    val any get() = kinds.isNotEmpty() || cats.isNotEmpty() || paid.isNotEmpty() || from != null
}

private fun notCounted(t: TransactionEntity) = t.status == TxnStatus.IGNORED || t.type == TxnType.TRANSFER
private fun matches(t: TransactionEntity, f: Filters): Boolean =
    (f.kinds.isEmpty() || (Kind.EXPENSES in f.kinds && t.type == TxnType.EXPENSE && t.status == TxnStatus.CONFIRMED) || (Kind.INCOME in f.kinds && t.type == TxnType.INCOME && t.status == TxnStatus.CONFIRMED) || (Kind.TRANSFERS in f.kinds && notCounted(t))) &&
        (f.cats.isEmpty() || t.categoryKey in f.cats || t.subcategoryKey in f.cats) && app.expenseslog.ui.payment.paidWithMatches(t, f.paid) &&
        (f.from == null || !Ledger.day(t).isBefore(f.from)) && (f.to == null || !Ledger.day(t).isAfter(f.to))
private fun textMatch(t: TransactionEntity, raw: String): Boolean {
    val q = raw.trim().removePrefix("₹").removePrefix("Rs").trim(); if (q.isEmpty()) return true
    val d = q.replace(",", "")
    if (d.isNotEmpty() && d.all { it.isDigit() || it == '.' } && (t.amountPaise / 100).toString().startsWith(d.substringBefore('.'))) return true
    return listOfNotNull(Ledger.title(t), t.counterparty, t.vpa, t.note, Catalog.label(t.categoryKey, t.subcategoryKey), Money.group(t.amountPaise / 100)).any { it.contains(q, ignoreCase = true) }
}

/** 7.1 Search (was Activity): a flow you step into, with recent searches, To check, then every transaction by day. */
@Composable
fun SearchScreen(txns: List<TransactionEntity>, pendingCount: Int, today: LocalDate, initialMode: String? = null, onBack: () -> Unit, onOpenTxn: (Long) -> Unit, onToCheck: () -> Unit, onAdd: () -> Unit) = CanvasSized {
    var query by rememberSaveable { mutableStateOf("") }
    var filters by remember { mutableStateOf(Filters(paid = setOfNotNull(initialMode))) }
    var sheet by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("search", 0) }
    var recents by remember { mutableStateOf(prefs.getString("recent", "").orEmpty().split('|').filter { it.isNotBlank() }) }
    fun remember_(q: String) { val v = q.trim(); if (v.length < 2) return; recents = (listOf(v) + recents.filter { !it.equals(v, true) }).take(8); prefs.edit().putString("recent", recents.joinToString("|")).apply() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initialMode == null) runCatching { focus.requestFocus() } }
    val q = query.trim()
    val searched = remember(txns, q) { txns.filter { (Ledger.isListed(it) || (q.isNotEmpty() && (it.status == TxnStatus.PENDING || it.status == TxnStatus.NEEDS_REVIEW))) && textMatch(it, q) }.sortedByDescending { it.occurredAt } }
    val shown = remember(searched, filters) { searched.filter { matches(it, filters) } }
    val open: (TransactionEntity) -> Unit = { if (q.isNotEmpty()) remember_(q); onOpenTxn(it.id) }
    val examples = remember(txns) {
        val l = txns.filter { Ledger.isListed(it) }
        fun top(p: (TransactionEntity) -> Boolean) = l.filter(p).groupingBy { Ledger.title(it).substringBefore(" · ") }.eachCount().maxByOrNull { it.value }?.key
        listOfNotNull(top { it.type == TxnType.EXPENSE }, "Food", top { it.vpa?.substringAfter('@') in setOf("okaxis", "okicici", "oksbi", "okhdfcbank", "ybl") }, l.firstOrNull()?.let { "₹" + Money.group(it.amountPaise / 100) }, "rent").distinct()
    }
    LazyColumn(Modifier.fillMaxSize().background(C.ground).imePadding(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 14.dp, end = 22.dp, top = 22.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.l2.L2I.back, "Back", tint = C.ink, modifier = Modifier.size(20.dp)) }
                var searchFocused by remember { mutableStateOf(false) }
                // E6 tone: #EAECEF at rest, #DFE2E7 while typing, no outline, orange caret; the placeholder fades.
                val sBg by androidx.compose.animation.animateColorAsState(if (searchFocused) app.expenseslog.ui.l2.Tone.focused else app.expenseslog.ui.l2.Tone.rest, androidx.compose.animation.core.tween(150), label = "sb")
                Row(Modifier.weight(1f).searchShared().height(48.dp).clip(CircleShape).background(sBg).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(L.Search, null, tint = T635, modifier = Modifier.size(18.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) T("Search spends", 16, 400, Color(0xFF8E95A2).copy(alpha = if (searchFocused) .6f else 1f), maxLines = 1)
                        BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(fontFamily = Geist, fontSize = 16.sp, color = C.ink), cursorBrush = SolidColor(C.orange), modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { searchFocused = it.isFocused },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search))
                    }
                    if (query.isNotEmpty()) Box(Modifier.size(44.dp).clip(CircleShape).clickable { query = "" }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(app.expenseslog.ui.l2.Tone.clear), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.l2.L2I.close, "Clear search", tint = Color.White, modifier = Modifier.size(12.dp)) }
                    }
                }
                Round(L.ListFilter, "Filters", filters.any) { sheet = true }
            }
            if (recents.isNotEmpty()) {
                if (q.isEmpty()) T("Recent", 15, 600, C.ink, modifier = Modifier.padding(start = 22.dp, bottom = 10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recents.forEach { r -> Row(Modifier.height(38.dp).clip(CircleShape).background(Color(0xFFF1F2F4)).clickable { query = r }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(L.History, null, tint = T635, modifier = Modifier.size(14.dp)); T(r, 14, 500, maxLines = 1)
                    } }
                }
            } else if (q.isEmpty()) {
                T("Search by merchant, person, note, category or amount. Try one:", 14, 400, T635, lh = 1.35f, modifier = Modifier.padding(horizontal = 24.dp))
                Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    examples.forEach { e -> Box(Modifier.height(38.dp).clip(CircleShape).background(Color(0xFFF1F2F4)).clickable { query = e }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(e, 14, 500, maxLines = 1) } }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (q.isEmpty() && pendingCount > 0) Row(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFFF1F2F4)).clickable(onClick = onToCheck).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconDisc(app.expenseslog.ui.l2.L2I.bell, C.white, C.ink, 40, 19)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T("To check", 16, 600); T("Found in SMS, waiting for you", 13, 400, T635) }
                Box(Modifier.size(24.dp).clip(CircleShape).background(C.orange), contentAlignment = Alignment.Center) { T("$pendingCount", 12, 700, C.white) }
                Icon(L.KeyboardArrowRight, null, tint = T635, modifier = Modifier.size(18.dp))
            }
            if (q.isNotEmpty() && shown.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                T("${shown.size} result" + (if (shown.size == 1) "" else "s") + " · " + Money.whole(shown.filter { !it.isCredit && !notCounted(it) }.sumOf { it.amountPaise }) + " in all", 13, 400, T635, num = true)
            }
            if (shown.isEmpty()) Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFF1F2F4)), contentAlignment = Alignment.Center) { Icon(L.Search, null, tint = T635, modifier = Modifier.size(26.dp)) }
                T(if (q.isEmpty()) "Nothing matches these filters" else "No spends match “$q”", 18, 600, align = TextAlign.Center)
                T("Search looks at the merchant, person, note, category and amount, across all your spends. Try fewer letters, or an amount like 450.", 14, 400, T635, align = TextAlign.Center, lh = 1.45f, modifier = Modifier.padding(horizontal = 12.dp))
                Column(Modifier.padding(top = 10.dp).fillMaxWidth().ccard(24, true).padding(horizontal = 16.dp, vertical = 4.dp)) {
                    if (q.length > 3) { Way("Try “${q.take(3)}”", null) { query = q.take(3) }; Box(Modifier.fillMaxWidth().height(1.dp).background(C.line)) }
                    Way("Add it yourself", "If Kharcha missed an SMS, add the spend by hand", onAdd)
                }
            }
        }
        if (q.isEmpty()) {
            val groups = shown.groupBy { Ledger.day(it) }.toList()
            groups.forEach { (day, list) -> item(key = day.toString()) {
                val total = list.filter { !notCounted(it) && it.status == TxnStatus.CONFIRMED }.sumOf { if (it.isCredit) it.amountPaise else -it.amountPaise }
                val spent = list.filter { !notCounted(it) && it.status == TxnStatus.CONFIRMED && !it.isCredit }.sumOf { it.amountPaise }
                Head(when (day) { today -> "Today"; today.minusDays(1) -> "Yesterday · " + day.format(wd); else -> day.format(wd) }, Money.whole(spent) + " spent")
                Card { list.forEachIndexed { i, t -> Row_(t, buildMeta(t, Dates.time(t.occurredAt)), "", i < list.lastIndex) { open(t) } } }
            } }
        } else {
            val months = shown.groupBy { YearMonth.from(Ledger.day(it)) }.toList()
            months.forEach { (ym, list) -> item(key = ym.toString()) {
                Head(ym.month.getDisplayName(JText.FULL, Locale.ENGLISH), "${list.size} " + (if (list.size == 1) "spend" else "spends") + " · " + Money.whole(list.filter { !it.isCredit && !notCounted(it) }.sumOf { it.amountPaise }))
                Card { list.forEachIndexed { i, t ->
                    val d = Ledger.day(t)
                    Row_(t, buildMeta(t, if (d == today) "Today, " + Dates.time(t.occurredAt) else d.format(wd)), q, i < list.lastIndex) { open(t) }
                } }
            } }
        }
    }
    if (sheet) FilterSheet(txns.filter { Ledger.isListed(it) }, searched, q, filters, today, { filters = it; sheet = false }) { sheet = false }
}

private fun buildMeta(t: TransactionEntity, lead: String): String = lead + " · " + when {
    notCounted(t) -> "Not counted"
    t.isCredit -> Catalog.subName(t.subcategoryKey)?.takeIf { it != "Other" } ?: "Money in"
    else -> Catalog.subName(t.subcategoryKey) ?: Catalog.categoryName(t.categoryKey)
}

@Composable private fun Round(icon: ImageVector, label: String, dot: Boolean, onClick: () -> Unit) =
    Box(Modifier.size(44.dp)) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFF3F4F7)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, label, tint = C.ink, modifier = Modifier.size(19.dp)) }
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(8.dp).clip(CircleShape).background(C.orange))
    }
/** L2 day heading: 15/600 with the total on the right, a line under it; rows sit on the white page. */
@Composable private fun Head(a: String, b: String) = Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp)) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) { T(a, 15, 600, C.ink); T(b, 13, 400, C.t3, num = true) }
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
}
@Composable private fun Card(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth(), content = content)
@Composable private fun Way(title: String, sub: String?, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T(title, 16, 500); if (sub != null) T(sub, 13, 400, T635) }
    Icon(L.KeyboardArrowRight, null, tint = C.t3, modifier = Modifier.size(18.dp))
}

@Composable
private fun Row_(t: TransactionEntity, meta: String, q: String, divider: Boolean, onClick: () -> Unit) {
    val dim = notCounted(t)
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (t.isCredit && !dim) IconDisc(L.CallReceived, Color(0xFFDCF3E5), C.credit, 38, 18, 12)
            else Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(app.expenseslog.ui.kit.catSoft(t.categoryKey)), contentAlignment = Alignment.Center) { Icon(app.expenseslog.ui.kit.iconVector(Catalog.icon(t.categoryKey)), null, tint = app.expenseslog.ui.kit.catColor(t.categoryKey), modifier = Modifier.size(18.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(highlight(Ledger.title(t), q), style = TextStyle(fontFamily = Geist, fontSize = 15.sp, fontWeight = FontWeight(500), color = if (dim) C.t3 else C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    T(meta, 13, 400, T635, maxLines = 1, modifier = Modifier.weight(1f, fill = false))

                }
            }
            T((if (t.isCredit && !dim) "+" else "") + Money.whole(t.amountPaise), 15, 600, if (dim) C.t3 else if (t.isCredit) C.credit else C.ink, num = true)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}

private fun highlight(text: String, q: String) = buildAnnotatedString {
    val i = if (q.isEmpty()) -1 else text.indexOf(q, ignoreCase = true)
    if (i < 0) { append(text); return@buildAnnotatedString }
    append(text.substring(0, i)); withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = C.ink)) { append(text.substring(i, i + q.length)) }; append(text.substring(i + q.length))
}

private fun <T> Set<T>.flip(v: T) = if (v in this) this - v else this + v

/** 7.2, 7.2b, 7.2c. Every section allows several picks; categories follow the type. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(all: List<TransactionEntity>, searched: List<TransactionEntity>, q: String, f0: Filters, today: LocalDate, onApply: (Filters) -> Unit, onClose: () -> Unit) {
    var f by remember { mutableStateOf(f0) }
    var picking by remember { mutableStateOf(false) }
    val thisM = today.withDayOfMonth(1) to today
    val lastM = today.minusMonths(1).withDayOfMonth(1).let { it to it.withDayOfMonth(it.lengthOfMonth()) }
    val last3 = today.minusMonths(2).withDayOfMonth(1) to today
    val base = if (q.isEmpty()) all else searched
    val n = base.count { matches(it, f) }
    val incomeOn = Kind.INCOME in f.kinds; val spendOn = Kind.EXPENSES in f.kinds || !incomeOn
    val range = f.from to f.to
    fun setRange(r: Pair<LocalDate, LocalDate>) { f = if (range == r) f.copy(from = null, to = null) else f.copy(from = r.first, to = r.second) }
    val modes = PaymentModes.all().sortedBy { listOf(PaymentModes.UPI, PaymentModes.CARD, PaymentModes.CASH, PaymentModes.BANK, PaymentModes.WALLET).indexOf(it.key).let { i -> if (i < 0) 9 else i } }.filter { m -> m.key != PaymentModes.AUTO_DEBIT || all.any { PaymentModes.keyOf(it) == m.key } }
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            T("Filters", 20, 600, ls = -0.02f); T("Clear all", 14, 600, C.rust, modifier = Modifier.clickable { f = Filters() }.padding(6.dp))
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (q.isNotEmpty()) Row(Modifier.height(30.dp).clip(CircleShape).background(C.line2).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(L.Search, null, tint = T635, modifier = Modifier.size(14.dp)); T("Within your search for “$q” · ${searched.size} result" + if (searched.size == 1) "" else "s", 13, 500, C.neutralFg, maxLines = 1)
            }
            Group("Type", null) {
                Fc("Expenses", L.ArrowUpRight, C.ink, Kind.EXPENSES in f.kinds) { f = f.copy(kinds = f.kinds.flip(Kind.EXPENSES)) }
                Fc("Income", L.CallReceived, C.ink, Kind.INCOME in f.kinds) { f = f.copy(kinds = f.kinds.flip(Kind.INCOME)) }
                Fc("Not a spend", L.SwapHoriz, C.ink, Kind.TRANSFERS in f.kinds) { f = f.copy(kinds = f.kinds.flip(Kind.TRANSFERS)) }
            }
            if (spendOn) Group("Category", "Spending categories") { Catalog.expense().forEach { c -> Fc(c.name, iconVector(Catalog.icon(c.key)), catColor(c.key), c.key in f.cats) { f = f.copy(cats = f.cats.flip(c.key)) } } }
            if (incomeOn) Group(if (spendOn) "" else "Category", "Money in categories") { Catalog.income().flatMap { Catalog.subs(it.key) }.forEach { s -> Fc(s.name, incomeIcon(s.name), C.t2, s.key in f.cats) { f = f.copy(cats = f.cats.flip(s.key)) } } }
            Group(if (incomeOn && !spendOn) "Received in" else "Paid with", null) { modes.forEach { m -> Fc(if (m.key == PaymentModes.BANK) "Net banking" else m.name, modeIconVector(m.icon), C.ink, m.key in f.paid) { f = f.copy(paid = f.paid.flip(m.key)) } } }
            Group("When", null) {
                Fc("This month", L.CalendarToday, C.ink, range == thisM) { setRange(thisM) }
                Fc("Last month", L.CalendarToday, C.ink, range == lastM) { setRange(lastM) }
                Fc("Last 3 months", L.CalendarToday, C.ink, range == last3) { setRange(last3) }
                val custom = f.from != null && range != thisM && range != lastM && range != last3
                Fc(if (custom) Dates.dayMonth(f.from!!) + " – " + Dates.dayMonth(f.to ?: f.from!!) else "Pick dates", L.CalendarToday, C.ink, custom) { picking = true }
            }
        }
        CButton(if (q.isEmpty()) "Show $n transaction" + (if (n == 1) "" else "s") else "Show $n of ${searched.size} result" + if (searched.size == 1) "" else "s") { onApply(f) }
    } } }
    if (picking) {
        val st = rememberDateRangePickerState(f.from?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli(), f.to?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli())
        fun d(m: Long?) = m?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
        DatePickerDialog(onDismissRequest = { picking = false }, confirmButton = { TextButton({ val a = d(st.selectedStartDateMillis); f = f.copy(from = a, to = d(st.selectedEndDateMillis) ?: a); picking = false }) { Text("Show", color = C.ink) } }) { DateRangePicker(st, Modifier.height(480.dp)) }
    }
}

private fun incomeIcon(name: String): ImageVector = when (name) { "Salary" -> modeIconVector("banknote"); "Refund", "Cashback" -> modeIconVector("repeat"); "Gift" -> modeIconVector("gift"); "Interest" -> modeIconVector("coins"); "Sold" -> iconVector("tag"); else -> L.MoreHoriz }

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Group(title: String, note: String?, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { T(title, 15, 600); if (note != null) T(note, 13, 400, C.t3) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

/** Picked chips turn dark, with no tick. */
@Composable private fun Fc(label: String, icon: ImageVector, tint: Color, on: Boolean, onClick: () -> Unit) =
    Row(Modifier.height(38.dp).clip(CircleShape).background(if (on) C.ink else C.line2).clickable(onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = if (on) C.white else tint, modifier = Modifier.size(16.dp)); T(label, 14, 500, if (on) C.white else C.ink, maxLines = 1)
    }
