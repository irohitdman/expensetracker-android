package app.expenseslog.ui.data

import app.expenseslog.ui.kit.pushPop
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.app
import app.expenseslog.data.CategoryEntity
import app.expenseslog.export.Importer
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Dates
import app.expenseslog.ui.Money
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.KCard
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.L
import app.expenseslog.ui.kit.PillButton
import app.expenseslog.ui.kit.PillStyle
import app.expenseslog.ui.kit.RadioDot
import app.expenseslog.ui.kit.TopBar
import app.expenseslog.ui.kit.VGap
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KShape
import app.expenseslog.ui.theme.KType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Row 13 Import: pick a file; a Kharcha file comes back by ID, anything else goes through smart import. */
@Composable
fun ImportScreen(onBack: () -> Unit, onActivity: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf("start") }
    var error by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<Importer.FileData?>(null) }
    var kfile by remember { mutableStateOf<Importer.KharchaFile?>(null) }
    var reading by remember { mutableStateOf<Importer.Reading?>(null) }
    var matches by remember { mutableStateOf<List<Importer.CatMatch>>(emptyList()) }
    var plan by remember { mutableStateOf<Importer.Plan?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<String?>(null) }
    var replace by remember { mutableStateOf(false) }
    var cats by remember { mutableStateOf<List<CategoryEntity>>(emptyList()) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        error = null
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val f = Importer.read(context, uri)
                    val existing = app.database.transactions().all()
                    cats = app.database.categories().all()
                    if (Importer.isKharcha(f)) f to Importer.kharchaFile(f, existing)
                    else f to (Importer.findTable(f)?.let { Importer.readRows(it) } ?: error("No table with dates and amounts found in this file."))
                }
            }
            r.onSuccess { (f, x) ->
                file = f
                when (x) {
                    is Importer.KharchaFile -> { kfile = x; step = "kharcha" }
                    is Importer.Reading -> { reading = x; step = "reading" }
                }
            }.onFailure { error = it.message ?: "Couldn't read this file." }
        }
    }

    fun runImport() {
        step = "importing"; progress = 0
        scope.launch {
            val start = System.currentTimeMillis() - 1000
            val n = withContext(Dispatchers.IO) {
                runCatching {
                    kfile?.let { k -> total = if (replace) k.rows.size else k.newRows.size; Importer.applyKharcha(app.database, k, replace) { progress = it } }
                        ?: plan!!.let { p -> total = p.toAdd.size; Importer.apply(app.database, p) { progress = it }; p.toAdd.size }
                }
            }
            n.onSuccess {
                app.prefs.lastImportFrom = start; app.prefs.lastImportTo = System.currentTimeMillis() + 1000
                result = "$it"; step = "done"
            }.onFailure { error = "The import stopped, so nothing was saved. " + (it.message ?: ""); step = "start" }
        }
    }

    // System back steps back through the import instead of leaving it.
    androidx.activity.compose.BackHandler(enabled = step != "start" && step != "done") {
        if (step != "importing") step = when (step) { "categories" -> "reading"; "check" -> if (matches.isEmpty()) "reading" else "categories"; else -> "start" }
    }
    Column(Modifier.fillMaxSize().background(K.ground).navigationBarsPadding()) {
        TopBar("Import", if (step == "importing") null else ({ if (step == "start" || step == "done") onBack() else step = "start" }))
        val n = when (step) { "reading" -> 1; "categories" -> 2; "check" -> 3; else -> 0 }
        if (n > 0) Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i -> Box(Modifier.weight(1f).height(4.dp).clip(KShape.pill).background(if (i < n) K.ink else K.barZero)) }
        }
        val stepOrder = listOf("start", "kharcha", "reading", "categories", "check", "importing", "done")
        androidx.compose.animation.AnimatedContent(step, Modifier.weight(1f), label = "importStep",
            transitionSpec = { pushPop(stepOrder.indexOf(targetState) >= stepOrder.indexOf(initialState)) }) { current ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            when (current) {
                "start" -> { StartStep(error) { pick.launch(arrayOf("*/*")) }; LastImport() }
                "kharcha" -> kfile?.let { k -> KharchaStep(file!!.name, k, replace) { replace = it } }
                "reading" -> reading?.let { r -> ReadingStep(file!!.name, r) { mode -> reading = Importer.readRows(r.table, mode) } }
                "categories" -> CategoriesStep(matches, cats) { matches = it.toList() }
                "check" -> plan?.let { CheckStep(it) }
                "importing" -> ImportingStep(progress, total)
                "done" -> DoneStep(result ?: "0", plan, kfile != null, onUndo = {
                    scope.launch { withContext(Dispatchers.IO) { Importer.undo(app.database, app.prefs.lastImportFrom, app.prefs.lastImportTo) }; onBack() }
                })
            }
            VGap(24.dp)
        }
        }
        Column(Modifier.padding(20.dp)) {
            when (step) {
                "start" -> PillButton("Choose a file", { pick.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), height = 54.dp)
                "kharcha" -> kfile?.let { k ->
                    PillButton(if (replace) "Replace and add ${k.rows.size}" else "Add ${k.newRows.size}" + if (k.edited.isNotEmpty()) " and update ${k.edited.size}" else "",
                        { runImport() }, Modifier.fillMaxWidth(), style = if (replace) PillStyle.DANGER else PillStyle.DARK, height = 54.dp, enabled = replace || k.newRows.isNotEmpty() || k.edited.isNotEmpty())
                }
                "reading" -> PillButton("Looks right", {
                    scope.launch {
                        matches = withContext(Dispatchers.IO) { Importer.matchCategories(reading!!.rows, cats, app.database.rules().all()) }
                        if (matches.isEmpty()) {
                            plan = withContext(Dispatchers.IO) { Importer.plan(reading!!, matches, app.database.transactions().all(), app.database.rules().all()) }
                            step = "check"
                        } else step = "categories"
                    }
                }, Modifier.fillMaxWidth(), height = 54.dp)
                "categories" -> PillButton("Next", {
                    scope.launch {
                        plan = withContext(Dispatchers.IO) { Importer.plan(reading!!, matches, app.database.transactions().all(), app.database.rules().all()) }
                        step = "check"
                    }
                }, Modifier.fillMaxWidth(), height = 54.dp, enabled = matches.none { it.categoryKey == null })
                "check" -> plan?.let { p -> PillButton("Import ${p.toAdd.size} transaction" + if (p.toAdd.size == 1) "" else "s", { runImport() }, Modifier.fillMaxWidth(), height = 54.dp, enabled = p.toAdd.isNotEmpty()) }
                "importing" -> PillButton("Keep using Kharcha", onBack, Modifier.fillMaxWidth(), style = PillStyle.LIGHT, height = 54.dp)
                "done" -> {
                    PillButton("See them in Search", onActivity, Modifier.fillMaxWidth(), style = PillStyle.OUTLINE, height = 54.dp)
                    VGap(10.dp)
                    PillButton("Done", onBack, Modifier.fillMaxWidth(), height = 54.dp)
                }
            }
        }
    }
}

@Composable
private fun Heading(step: String?, title: String, body: String?) {
    if (step != null) Text(step, style = KType.chip, color = K.accentText)
    Text(title, style = KType.title.copy(fontSize = 26.sp, lineHeight = 31.sp), color = K.ink)
    if (body != null) { VGap(6.dp); Text(body, style = KType.body, color = K.text2) }
    VGap(18.dp)
}

/** 13.1 */
/** 13.1: the last import, which can be undone for 30 days. */
@Composable
private fun LastImport() {
    val kapp = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val at = kapp.prefs.lastImportTo
    val until = at + 30L * 24 * 60 * 60 * 1000
    var n by remember { mutableIntStateOf(0) }
    var sure by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(at) { n = withContext(Dispatchers.IO) { Importer.undoable(kapp.database, kapp.prefs.lastImportFrom, at) } }
    if (n == 0 || System.currentTimeMillis() > until) return
    val L2 = app.expenseslog.ui.l2.L2
    fun day(m: Long) = app.expenseslog.ui.Dates.dayMonth(app.expenseslog.ui.Dates.date(m))
    app.expenseslog.ui.canvas.CanvasSized { Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
        app.expenseslog.ui.canvas.T("Last import", 14, 600, L2.t2)
        Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                app.expenseslog.ui.canvas.T("$n transaction" + (if (n == 1) "" else "s") + " · " + day(at), 16, 600, L2.ink)
                app.expenseslog.ui.canvas.T("You can undo it until " + day(until) + ".", 13, 400, L2.t3)
            }
            Box(Modifier.height(40.dp).clip(KShape.pill).background(L2.grey).clickable { sure = true }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { app.expenseslog.ui.canvas.T("Undo import", 14, 600, L2.ink) }
        }
    } }
    if (sure) app.expenseslog.ui.kit.KSheet({ sure = false }) { app.expenseslog.ui.canvas.CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        app.expenseslog.ui.l2.L2SheetHead("Undo this import?", "The $n transaction" + (if (n == 1) "" else "s") + " it added are removed. Your own spends aren’t touched.") { sure = false }
        app.expenseslog.ui.l2.L2Button("Undo import") { sure = false
            scope.launch { withContext(Dispatchers.IO) { Importer.undo(kapp.database, kapp.prefs.lastImportFrom, kapp.prefs.lastImportTo) }; n = 0; app.expenseslog.ui.kit.AppToast.show("Import undone") } }
        app.expenseslog.ui.l2.L2Button("Keep it", app.expenseslog.ui.l2.L2Btn.TEXT, 48) { sure = false }
    } } }
}

@Composable
private fun StartStep(error: String?, onPick: () -> Unit) {
    Heading(null, "Bring in your spends", "Pick an Excel or CSV file. Kharcha reads it on this phone and shows you everything before it saves a thing.")
    Text("What are you importing?", style = KType.chip, color = K.text2)
    VGap(10.dp)
    listOf(
        Triple(L.History, "A Kharcha Excel file", "One you exported earlier. Comes back exactly as it was."),
        Triple(L.Smartphone, "From another expense app", "Its export, in Excel or CSV"),
        Triple(L.Landmark, "A bank or card statement", "The Excel or CSV download, not the PDF"),
    ).forEach { (icon, title, sub) ->
        KCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable(onClick = onPick), padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tile(icon)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = KType.rowMedium, color = K.ink)
                    Text(sub, style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
                }
                Icon(L.KeyboardArrowRight, null, tint = K.text2)
            }
        }
    }
    Text("Not sure? Pick any file. Kharcha works out what it is and how its columns line up.", style = KType.meta.copy(fontSize = 13.sp), color = K.text2)
    VGap(8.dp)
    Text("Excel (.xlsx) or CSV. PDF statements aren’t supported yet.", style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
    if (error != null) { VGap(12.dp); Note(error, K.danger, K.upBg) }
}

@Composable
private fun Tile(icon: ImageVector, bg: Color = K.ground, fg: Color = K.tileIcon) =
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp)) }

@Composable
private fun Note(text: String, fg: Color, bg: Color) =
    Text(text, style = KType.meta.copy(fontSize = 13.sp, lineHeight = 18.sp), color = fg, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).padding(14.dp))

@Composable
private fun Big(modifier: Modifier, n: Int, label: String) = Column(modifier.clip(RoundedCornerShape(18.dp)).background(K.card).padding(14.dp)) {
    Text("$n", style = KType.amount.copy(fontSize = 24.sp, lineHeight = 30.sp), color = K.ink)
    Text(label, style = KType.meta, color = K.text3)
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, sub: String, n: Int?, divider: Boolean = true) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Tile(icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = KType.rowMedium, color = K.ink)
                Text(sub, style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
            }
            if (n != null) Text("$n", style = KType.amount, color = K.ink)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
    }
}

/** 13.2 */
@Composable
private fun KharchaStep(name: String, k: Importer.KharchaFile, replace: Boolean, onReplace: (Boolean) -> Unit) {
    Heading(null, name, "Kharcha file · Restorable · nothing to match")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Big(Modifier.weight(1f), k.rows.size, "transactions")
        Big(Modifier.weight(1f), k.categories.count { it.getOrNull(2).isNullOrBlank() }.takeIf { it > 0 } ?: Catalog.expense().size, "categories")
        Big(Modifier.weight(1f), k.rules.size, "rules")
    }
    VGap(18.dp)
    Text("Compared with this phone", style = KType.chip, color = K.text2)
    VGap(8.dp)
    KCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        InfoRow(L.Check, "${k.already} already here", "Same Kharcha ID. Skipped, so nothing doubles.", k.already)
        InfoRow(L.Add, "${k.newRows.size} not on this phone", "Will be added", k.newRows.size)
        InfoRow(L.Pencil, "${k.edited.size} edited in Excel", "Category or note changed in the file", k.edited.size, divider = false)
    }
    VGap(18.dp)
    Text("How to bring it in", style = KType.chip, color = K.text2)
    VGap(8.dp)
    KCard(Modifier.fillMaxWidth(), padding = 4.dp) {
        Choice("Add what’s missing", "Adds ${k.newRows.size}" + (if (k.edited.isNotEmpty()) " and the ${k.edited.size} edits" else "") + ". Keeps the rest", !replace) { onReplace(false) }
        Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
        Choice("Replace this phone’s data", "For a new phone. Clears this phone’s spends first", replace) { onReplace(true) }
    }
}

@Composable
private fun Choice(title: String, sub: String, on: Boolean, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.Top) {
        RadioDot(on)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = KType.rowMedium, color = K.ink)
            Text(sub, style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
        }
    }

/** 13.3 */
@Composable
private fun ReadingStep(name: String, r: Importer.Reading, onMoneyIn: (Importer.MoneyIn) -> Unit) {
    val first = r.rows.minOfOrNull { it.date }; val last = r.rows.maxOfOrNull { it.date }
    Heading("Step 1 of 3 · Your file", name, "${r.rows.size} rows" + (if (first != null && last != null) " · " + Dates.monthYear(first) + " to " + Dates.monthYear(last) else ""))
    val found = r.table.cols.keys.map { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }
    Note(found.joinToString(", ").replace(Regex(", ([^,]*)$"), " and $1") + " found", K.downFg, K.downBg)
    VGap(16.dp)
    Text("This is how ${minOf(3, r.rows.size)} of them will look", style = KType.chip, color = K.text2)
    VGap(8.dp)
    KCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        r.rows.take(3).forEachIndexed { i, row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.payee, style = KType.rowMedium, color = K.ink, maxLines = 1)
                    Text(Dates.dayMonth(row.date) + " " + row.date.year + (row.theirCategory?.let { " · $it" } ?: "") + (row.account?.let { " · $it" } ?: ""), style = KType.meta, color = K.text3, maxLines = 1)
                }
                Text((if (row.credit) "+" else "−") + Money.whole(row.paise), style = KType.amount, color = if (row.credit) K.credit else K.debit)
            }
            if (i < 2) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
        }
    }
    if (r.askMoneyIn || r.moneyIn == Importer.MoneyIn.ALL_SPENDS) {
        VGap(18.dp)
        Text("One question · our best guess is picked", style = KType.chip, color = K.text2)
        VGap(8.dp)
        KCard(Modifier.fillMaxWidth(), padding = 4.dp) {
            Text("How does this file show money coming in?", style = KType.row, color = K.ink, modifier = Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp))
            Text("Every amount is positive and there’s no Income or Expense column.", style = KType.meta.copy(fontSize = 13.sp), color = K.text3, modifier = Modifier.padding(horizontal = 12.dp))
            Choice("Category “Salary” or “Income”", "Those rows come in as money in", r.moneyIn == Importer.MoneyIn.INCOME_CATEGORY) { onMoneyIn(Importer.MoneyIn.INCOME_CATEGORY) }
            Choice("It doesn’t. They’re all spends", "Every row is a spend", r.moneyIn == Importer.MoneyIn.ALL_SPENDS) { onMoneyIn(Importer.MoneyIn.ALL_SPENDS) }
        }
    }
}

/** 13.4 and the 13.5 picker */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoriesStep(matches: List<Importer.CatMatch>, cats: List<CategoryEntity>, onChange: (List<Importer.CatMatch>) -> Unit) {
    var picking by remember { mutableStateOf<Importer.CatMatch?>(null) }
    val need = matches.count { it.categoryKey == null }
    val matched = matches.size - matches.count { it.sure == Importer.Sure.NEEDS_YOU }
    Heading("Step 2 of 3 · Categories", "${matches.size} categories in their file",
        "Kharcha matched $matched from the names and payees." + if (need > 0) " $need need" + (if (need == 1) "s" else "") + " you." else "")
    val tabs = listOf(Importer.Sure.NEEDS_YOU to "Needs you", Importer.Sure.CHECK to "Check", Importer.Sure.SURE to "Sure")
    var tab by remember { mutableStateOf(tabs.firstOrNull { (s, _) -> matches.any { it.sure == s } }?.first ?: Importer.Sure.SURE) }
    Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { tabs.forEach { (s, l) -> val on = s == tab
        Text("$l · ${matches.count { it.sure == s }}", style = KType.chip.copy(fontSize = 14.sp), color = if (on) Color.White else K.ink, modifier = Modifier.clip(KShape.pill).background(if (on) K.ink else K.card).clickable { tab = s }.padding(horizontal = 14.dp, vertical = 9.dp)) } }
    tabs.filter { it.first == tab }.forEach { (sure, _) ->
        val list = matches.filter { it.sure == sure }
        KCard(Modifier.fillMaxWidth().padding(bottom = 12.dp), padding = 16.dp) {
            list.forEachIndexed { i, m ->
                Row(Modifier.fillMaxWidth().clickable { picking = m }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("“${m.theirs}” · ${m.rows} row" + (if (m.rows == 1) "" else "s"), style = KType.rowMedium, color = K.ink)
                        Text(m.categoryKey?.let { Catalog.categoryName(it) + (m.subKey?.let { s -> " › " + (Catalog.subName(s) ?: "") } ?: m.newSub?.let { n -> " › $n (new)" } ?: "") } ?: "Choose a category",
                            style = KType.meta.copy(fontSize = 13.sp), color = if (m.categoryKey == null) K.accentText else K.text3)
                    }
                    Text(if (m.categoryKey == null) "Pick" else if (sure == Importer.Sure.SURE) "Change" else "Guess", style = KType.chip, color = K.accentText,
                        modifier = Modifier.clip(KShape.pill).background(K.accentSoft).padding(horizontal = 12.dp, vertical = 6.dp))
                }
                if (i < list.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
            }
        }
    }
    Note("Rows with no category get one from the payee, like SMS spends do: Zomato goes to Food, Uber to Transport.", K.text2, K.card)
    picking?.let { m ->
        KSheet({ picking = null }) {
            Text("“${m.theirs}” · ${m.rows} row" + (if (m.rows == 1) "" else "s"), style = KType.chip, color = K.text2, modifier = Modifier.padding(top = 8.dp))
            Text("Where should these go?", style = KType.section, color = K.ink)
            if (m.topPayees.isNotEmpty()) Text("Top payees in it: " + m.topPayees.joinToString(", ") { "${it.first} (${it.second})" }, style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
            VGap(14.dp)
            var pick by remember(m) { mutableStateOf(m.categoryKey) }
            (Catalog.expense() + Catalog.income()).chunked(2).forEach { row ->
                Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { c -> val on = pick == c.key
                        Row(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(16.dp)).background(if (on) K.ink else K.ground).clickable { pick = c.key }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            CatIcon(c.key, 32.dp); Spacer(Modifier.width(10.dp)); Text(c.name, style = KType.chip.copy(fontSize = 15.sp), color = if (on) Color.White else K.ink, maxLines = 1)
                        } }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            VGap(8.dp)
            PillButton(pick?.let { "Use " + Catalog.categoryName(it) } ?: "Pick a category", { pick?.let { c -> onChange(matches.map { x -> if (x === m) Importer.CatMatch(x.theirs, x.rows, c, null, x.sure, x.topPayees) else x }); picking = null } }, Modifier.fillMaxWidth(), enabled = pick != null, height = 54.dp)
            VGap(8.dp)
        }
    }
}

/** 13.6 */
@Composable
private fun CheckStep(p: Importer.Plan) {
    Heading("Step 3 of 3 · Check", "${p.toAdd.size}", "new transactions will be added")
    Text("Kharcha took care of these", style = KType.chip, color = K.text2)
    VGap(8.dp)
    KCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        InfoRow(L.Check, "${p.duplicates} already in Kharcha", "Same amount, same day, same payee. Mostly from your bank SMS. Skipped.", null)
        InfoRow(L.SwapHoriz, "${p.transfers} transfers", "Card bills and self transfers. Added as Not spending.", null)
        InfoRow(L.Block, "${p.leftOut} row" + (if (p.leftOut == 1) "" else "s") + " left out", "Totals, balances and blank lines", null, divider = p.rulesLearned.isNotEmpty())
        if (p.rulesLearned.isNotEmpty()) InfoRow(L.Sort, "${p.rulesLearned.size} rule" + (if (p.rulesLearned.size == 1) "" else "s") + " learned", "Payees that always had one category also sort future SMS spends", null, divider = false)
    }
    VGap(12.dp)
    Note("Two identical spends in your file, like two ₹40 chais on one day, both come in. Only rows already in Kharcha are skipped.", K.text2, K.card)
}

/** 13.7 */
@Composable
private fun ImportingStep(progress: Int, total: Int) {
    Heading(null, "Adding your spends", "Big files take a few seconds. You can leave, it keeps going.")
    KCard(Modifier.fillMaxWidth(), padding = 18.dp) {
        Text("$progress", style = KType.hero.copy(fontSize = 40.sp, lineHeight = 46.sp), color = K.ink)
        Text("of $total", style = KType.body, color = K.text2)
        VGap(12.dp)
        LinearProgressIndicator(progress = { if (total > 0) progress.toFloat() / total else 0f }, Modifier.fillMaxWidth().height(8.dp).clip(KShape.pill), color = K.ink, trackColor = androidx.compose.ui.graphics.Color(0x1414171C))
    }
    VGap(12.dp)
    Note("Nothing is half-saved: if something stops it, the whole import is undone.", K.text2, K.card)
}

/** 13.8 */
@Composable
private fun DoneStep(n: String, p: Importer.Plan?, kharcha: Boolean, onUndo: () -> Unit) {
    Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(K.downBg), contentAlignment = Alignment.Center) { Icon(L.Check, null, tint = K.downFg, modifier = Modifier.size(30.dp)) }
    VGap(12.dp)
    Heading(null, "$n transaction" + (if (n == "1") "" else "s") + " added", "Spending, budgets and Search now include them.")
    if (p != null) KCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        InfoRow(L.Check, "${p.duplicates} skipped as already here", "From your bank SMS", null)
        InfoRow(L.Sort, "${p.rulesLearned.size} new rule" + (if (p.rulesLearned.size == 1) "" else "s") + " learned", "Their categories now sort future SMS spends too", null, divider = false)
    }
    VGap(12.dp)
    KCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        Text("Changed your mind?", style = KType.row, color = K.ink)
        Text("Undo this import in one tap. Your own spends aren’t touched.", style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
        VGap(10.dp)
        PillButton("Undo this import", onUndo, Modifier.fillMaxWidth(), style = PillStyle.LIGHT, height = 48.dp)
    }
    @Suppress("UNUSED_EXPRESSION") kharcha
}

@Suppress("unused") private val keepFw = FontWeight.Medium
@Suppress("unused") private fun ColumnScope.keep() = Unit
@Suppress("unused") private val keepBorder = Modifier.border(0.dp, Color.Transparent)
