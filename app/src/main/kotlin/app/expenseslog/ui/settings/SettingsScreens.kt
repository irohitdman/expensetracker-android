package app.expenseslog.ui.settings

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import app.expenseslog.ui.kit.L
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.Legal
import app.expenseslog.categorizer.RuleMatch
import app.expenseslog.data.CategoryColors
import app.expenseslog.data.CategoryRuleEntity
import app.expenseslog.data.LedgerRepository
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.KharchaViewModel
import app.expenseslog.ui.kit.CatIcon
import app.expenseslog.ui.kit.CategoryChip
import app.expenseslog.ui.kit.Chip
import app.expenseslog.ui.kit.CircleButton
import app.expenseslog.ui.kit.IconChoices
import app.expenseslog.ui.kit.KCard
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.KSwitch
import app.expenseslog.ui.kit.PillButton
import app.expenseslog.ui.kit.PillStyle
import app.expenseslog.ui.kit.SheetHeader
import app.expenseslog.ui.kit.TopBar
import app.expenseslog.ui.kit.VGap
import app.expenseslog.ui.kit.iconVector
import app.expenseslog.ui.kit.softOf
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KShape
import app.expenseslog.ui.theme.KType
import app.expenseslog.ui.txn.CategoryGrid

data class SettingsState(
    val smsOn: Boolean,
    val monthsImported: Int,
    val banks: Int,
    val newSpends: String,
    val lockLabel: String?,
)

@Composable
fun SettingsScreen(
    state: SettingsState,
    categoryCount: Int,
    subCount: Int,
    ruleCount: Int,
    contentPadding: PaddingValues,
    onCategories: () -> Unit,
    onRules: () -> Unit,
    onSms: () -> Unit,
    onAlerts: () -> Unit,
    onLock: (Boolean) -> Unit,
    onYourData: () -> Unit,
    budgetLabel: String = "Not set",
    onBudgets: () -> Unit = {},
    backupLabel: String = "No backup yet",
    onExport: () -> Unit = {},
    onBackup: () -> Unit = {},
    manual: Boolean = false,
    dailyReminder: Boolean = true,
    onDailyReminder: (Boolean) -> Unit = {},
    paymentModesLabel: String = "6 modes",
    onPaymentModes: () -> Unit = {},
    onLegal: (String) -> Unit = {},
    onDeleteAll: () -> Unit = {},
    onImport: () -> Unit = {},
) {
    var soon by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var reminderSheet by remember { mutableStateOf(false) }
    val reminderLabel = app.expenseslog.ui.settings.timeLabel(LocalContext.current.let { (it.applicationContext as app.expenseslog.ExpensesApp).prefs.reminderMinutes })
    app.expenseslog.ui.canvas.CanvasSized { LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            app.expenseslog.ui.canvas.T("Settings", 30, 600, ls = -0.03f, modifier = Modifier.statusBarsPadding().padding(start = 22.dp, top = 22.dp, bottom = 6.dp))
            if (!manual) Group("Tracking") {
                SettingRow(app.expenseslog.ui.l2.L2I.msg, "How you add spends", if (state.smsOn) "From bank SMS · ${state.monthsImported} months imported · ${state.banks} bank" + (if (state.banks == 1) "" else "s") else "SMS access not allowed", onClick = onSms)
                SettingRow(app.expenseslog.ui.l2.L2I.bell, "New spends", state.newSpends + " · reminder at $reminderLabel", divider = false, onClick = onAlerts)
            }
            if (manual) Group("Tracking") {
                SettingRow(L.Pencil, "How you add spends", "Myself · SMS tracking off", onClick = onSms)
                SettingRow(L.NotificationsNone, "Daily reminder", if (dailyReminder) "$reminderLabel · “Anything to add for today?”" else "Off", divider = false, onClick = { reminderSheet = true }, trailing = { app.expenseslog.ui.canvas.CSwitch(dailyReminder, onDailyReminder) })
            }
            Group("Sorting") {
                SettingRow(L.Restaurant, "Categories", "$categoryCount categories · $subCount subcategories", onClick = onCategories)
                SettingRow(L.Wallet, "Payment modes", paymentModesLabel, onClick = onPaymentModes)
                SettingRow(L.Sort, "Rules", if (manual) "Used when you type a name you’ve used before" else "$ruleCount merchants and people", divider = false, onClick = onRules)
            }
            Group("Money") { SettingRow(L.ChartPie, "Budgets", budgetLabel, divider = false, onClick = onBudgets) }

            Group("Privacy") {
                SettingRow(L.Lock, "App lock", state.lockLabel ?: "Off", trailing = { app.expenseslog.ui.canvas.CSwitch(state.lockLabel != null, onLock) })
                SettingRow(L.Shield, "Your data", if (backupLabel.startsWith("Last") || backupLabel.contains("Drive")) "Everything stays on this phone" else "On this phone only. Google Drive backup is off.", onClick = onYourData)
                SettingRow(L.Close, "Delete all my data", "Wipes every spend, rule and setting from this phone", divider = false, onClick = { confirmDelete = true })
            }
            Group("Your data", if (backupLabel.startsWith("Last") || backupLabel.contains("Drive")) "On this phone, backed up to your Google Drive." else "On this phone only. Google Drive backup is off.") {
                SettingRow(L.Download, "Export", "Excel, CSV or PDF report", onClick = onExport)
                SettingRow(L.Upload, "Import", "A Kharcha Excel file, or another app's data", onClick = onImport)
                SettingRow(L.Cloud, "Google Drive backup", backupLabel, divider = false, onClick = onBackup)
            }
            Group("About") {
                SettingRow(L.PrivacyTip, "Privacy policy", null, onClick = { onLegal("privacy") })
                SettingRow(L.Description, "Terms of use", null, onClick = { onLegal("terms") })
                SettingRow(L.Info, "How to delete your data", null, divider = false, onClick = { onLegal("delete") })
            }
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color.White), contentAlignment = Alignment.Center) { app.expenseslog.ui.l2.KharchaMark(30.dp) }
                app.expenseslog.ui.canvas.T("Kharcha", 14, 600)
                app.expenseslog.ui.canvas.T("Version " + app.expenseslog.BuildConfig.VERSION_NAME + " (" + app.expenseslog.BuildConfig.VERSION_CODE + ")", 12, 400, app.expenseslog.ui.canvas.C.t3)
            }
            VGap(130.dp)
        }
    } }
    if (reminderSheet) ReminderTimeSheet({ reminderSheet = false }) { reminderSheet = false }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all your data?", style = KType.cardTitle) },
            text = { Text("Every spend, rule, budget and setting is wiped from this phone and Kharcha starts fresh. Backup files you saved elsewhere are not touched. This can’t be undone.", style = KType.body, color = K.text2) },
            dismissButton = { PillButton("Cancel", { confirmDelete = false }, style = PillStyle.LIGHT, height = 44.dp) },
            confirmButton = { PillButton("Delete", { confirmDelete = false; onDeleteAll() }, style = PillStyle.DANGER, height = 44.dp) },
            containerColor = K.card,
        )
    }
    soon?.let {
        AlertDialog(
            onDismissRequest = { soon = null },
            confirmButton = { TextButton({ soon = null }) { Text("OK", color = K.ink) } },
            title = { Text("$it is coming soon", style = KType.cardTitle) },
            text = { Text("It will stay opt-in and on your phone, like everything else in Kharcha.", style = KType.body, color = K.text2) },
            containerColor = K.card,
        )
    }
}

@Composable
private fun SoonTag() = Text("Soon", style = KType.tiny.copy(fontSize = 12.sp), color = K.text2, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(K.ground).padding(horizontal = 8.dp, vertical = 3.dp))

/** L2 settings group: a small grey heading (and optional line), then rows straight on the white page. */
@Composable
private fun Group(title: String, sub: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        app.expenseslog.ui.canvas.T(title, 13, 600, Color(0xFF5A6271))
        if (sub != null) app.expenseslog.ui.canvas.T(sub, 13, 400, Color(0xFF6B7280))
    }
    Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth()) { content() }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String?, divider: Boolean = true, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF3F4F7)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color(0xFF14171C), modifier = Modifier.size(19.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                app.expenseslog.ui.canvas.T(title, 16, 600, Color(0xFF14171C))
                if (subtitle != null) app.expenseslog.ui.canvas.T(subtitle, 13, 400, Color(0xFF6B7280), lh = 1.4f)
            }
            if (trailing != null) trailing() else if (onClick != null) Icon(app.expenseslog.ui.l2.L2I.chev, null, tint = Color(0xFF8E95A2), modifier = Modifier.size(16.dp))
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECEEF2)))
    }
}

/** Manage categories: reorder, hide, open one, or add a new one. */
@Composable
fun CategoriesScreen(vm: KharchaViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    val cats = Catalog.expense(includeHidden = true) + Catalog.system(includeHidden = true).filter { it.key == "uncategorized" }
    Column(Modifier.fillMaxSize().background(K.ground)) {
        TopBar("Categories", onBack, action = { PillButton("New", { creating = true }, height = 44.dp, leading = L.Add) })
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Drag to reorder. Hidden categories stay on old transactions but aren't offered for new ones.",
                style = KType.meta.copy(fontSize = 14.sp), color = K.text2, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            VGap(10.dp)
            KCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), padding = 12.dp) {
                cats.forEachIndexed { i, c ->
                    ReorderRow(
                        title = c.name,
                        subtitle = if (c.hidden) "Hidden" else "${Catalog.subs(c.key).size} subcategories",
                        hidden = c.hidden,
                        leading = { CatIcon(c.key, 40.dp) },
                        onMove = { up -> vm.move(c.key, up) },
                        onToggle = { vm.setHidden(c.key, !c.hidden) },
                        onClick = { if (c.key != "uncategorized") onOpen(c.key) },
                        divider = i < cats.size - 1,
                    )
                }
            }
            VGap(40.dp)
        }
    }
    if (creating) NewCategorySheet(onClose = { creating = false }) { name, icon, color, subs -> vm.createCategory(name, icon, color, subs); creating = false }
}

@Composable
private fun ReorderRow(
    title: String, subtitle: String?, hidden: Boolean, leading: (@Composable () -> Unit)?,
    onMove: (Boolean) -> Unit, onToggle: () -> Unit, onClick: () -> Unit, divider: Boolean,
) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() }
                var dragged by remember { mutableStateOf(0f) }
                val move by androidx.compose.runtime.rememberUpdatedState(onMove)
                // Drag the handle: each row's height moves it one place. Tap still offers Move up / down.
                Icon(L.DragIndicator, "Move", tint = K.ring, modifier = Modifier.size(32.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(onDragEnd = { dragged = 0f }) { c, dy -> c.consume(); dragged += dy
                        while (dragged <= -rowPx) { dragged += rowPx; move(true) }
                        while (dragged >= rowPx) { dragged -= rowPx; move(false) } }
                }.clickable { menu = true }.padding(4.dp))
                DropdownMenu(menu, { menu = false }, containerColor = K.card) {
                    DropdownMenuItem({ Text("Move up", style = KType.body) }, { menu = false; onMove(true) })
                    DropdownMenuItem({ Text("Move down", style = KType.body) }, { menu = false; onMove(false) })
                }
            }
            Spacer(Modifier.width(6.dp))
            if (leading != null) { leading(); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(title, style = KType.rowMedium, color = if (hidden) K.hint else K.ink)
                if (subtitle != null) Text(subtitle, style = KType.meta, color = K.text3)
            }
            Icon(if (hidden) L.VisibilityOff else L.Visibility, if (hidden) "Show" else "Hide",
                tint = K.text2, modifier = Modifier.size(40.dp).clickable(onClick = onToggle).padding(10.dp))
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
    }
}

/** A category's subcategories: rename it, reorder/hide subcategories, add one. */
@Composable
fun CategoryEditScreen(vm: KharchaViewModel, key: String, onBack: () -> Unit) {
    val cat = Catalog.get(key) ?: return
    val subs = Catalog.subs(key, includeHidden = true)
    var renaming by remember { mutableStateOf(false) }
    var newSub by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(K.ground)) {
        TopBar(cat.name, onBack, action = { CircleButton(L.Edit, "Rename", { renaming = true }) })
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CatIcon(key, 56.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(cat.name, style = KType.section, color = K.ink)
                    Text("${subs.size} subcategories" + subs.count { it.hidden }.let { if (it > 0) " · $it hidden" else "" }, style = KType.meta.copy(fontSize = 14.sp), color = K.text2)
                }
            }
            VGap(10.dp)
            KCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), padding = 12.dp) {
                subs.forEachIndexed { i, s ->
                    ReorderRow(s.name, null, s.hidden, null, { up -> vm.move(s.key, up) }, { vm.setHidden(s.key, !s.hidden) }, {}, divider = i < subs.size - 1)
                }
            }
            VGap(12.dp)
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(56.dp).clip(KShape.card).background(K.card).border(1.dp, K.ring, KShape.card).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(L.Add, null, tint = K.text2, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (newSub.isEmpty()) Text("Add a subcategory, e.g. Snacks at work", style = KType.body, color = K.hint)
                    BasicTextField(newSub, { newSub = it }, singleLine = true, textStyle = KType.body.copy(color = K.ink), modifier = Modifier.fillMaxWidth())
                }
                if (newSub.isNotBlank()) Text("Add", style = KType.button, color = K.accentText, modifier = Modifier.clickable { vm.addSubcategory(key, newSub); newSub = "" }.padding(6.dp))
            }
            VGap(40.dp)
        }
    }
    if (renaming) {
        var name by remember { mutableStateOf(cat.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename category", style = KType.cardTitle) },
            text = { BasicTextField(name, { name = it }, singleLine = true, textStyle = KType.row.copy(color = K.ink), modifier = Modifier.fillMaxWidth().clip(KShape.field).background(K.ground).padding(14.dp)) },
            confirmButton = { TextButton({ if (name.isNotBlank()) vm.renameCategory(key, name); renaming = false }) { Text("Save", color = K.ink) } },
            dismissButton = { TextButton({ renaming = false }) { Text("Cancel", color = K.text2) } },
            containerColor = K.card,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewCategorySheet(onClose: () -> Unit, onCreate: (String, String, Long, List<String>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(IconChoices.first()) }
    var color by remember { mutableStateOf(0xFFD23A73) }
    val subs = remember { mutableStateListOf<String>() }
    var subInput by remember { mutableStateOf("") }
    KSheet(onClose) {
        SheetHeader("New category", null, onClose)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(softOf(Color(color))), contentAlignment = Alignment.Center) {
                Icon(iconVector(icon), null, tint = Color(color), modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Name", style = KType.chip, color = K.ink2)
                VGap(6.dp)
                Box(Modifier.fillMaxWidth().height(48.dp).clip(KShape.field).background(K.ground).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Text("e.g. Pets", style = KType.row, color = K.hint)
                    BasicTextField(name, { name = it }, singleLine = true, textStyle = KType.row.copy(color = K.ink, fontWeight = FontWeight.Medium), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        VGap(16.dp)
        Text("Icon", style = KType.chip, color = K.ink2)
        VGap(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconChoices.forEach { ic ->
                Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).background(if (ic == icon) K.ink else K.ground).clickable { icon = ic }, contentAlignment = Alignment.Center) {
                    Icon(iconVector(ic), null, tint = if (ic == icon) Color.White else K.ink, modifier = Modifier.size(20.dp))
                }
            }
        }
        VGap(16.dp)
        Text("Colour", style = KType.chip, color = K.ink2)
        VGap(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CategoryColors.palette.forEach { c ->
                Box(Modifier.weight(1f).size(36.dp).clip(CircleShape).background(Color(c))
                    .then(if (c == CategoryColors.display(color)) Modifier.border(3.dp, K.ink, CircleShape).padding(3.dp) else Modifier).clickable { color = c })
            }
        }
        VGap(16.dp)
        Text("Subcategories · add at least one", style = KType.chip, color = K.ink2)
        VGap(8.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            subs.forEach { s -> Chip(s, { subs.remove(s) }, bg = K.card, ringColor = K.ring) }
            Row(Modifier.height(36.dp).clip(KShape.pill).border(1.5.dp, K.ring, KShape.pill).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(L.Add, null, tint = K.text2, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Box(Modifier.width(90.dp)) {
                    if (subInput.isEmpty()) Text("Add", style = KType.chip, color = K.text2)
                    BasicTextField(subInput, { v -> if (v.endsWith("\n") || v.endsWith(",")) { v.trim(',', '\n', ' ').takeIf { it.isNotBlank() }?.let { subs.add(it) }; subInput = "" } else subInput = v },
                        singleLine = true, textStyle = KType.chip.copy(color = K.ink), modifier = Modifier.fillMaxWidth(),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { subInput.trim().takeIf { it.isNotBlank() }?.let { subs.add(it) }; subInput = "" }))
                }
            }
        }
        VGap(18.dp)
        PillButton("Create category", { onCreate(name, icon, color, subs + listOfNotNull(subInput.trim().takeIf { it.isNotBlank() })) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank() && (subs.isNotEmpty() || subInput.isNotBlank()))
    }
}

/** Rules made by "this and future" / "always use this", grouped into people and merchants. */
@Composable
fun RulesScreen(vm: KharchaViewModel, rules: List<CategoryRuleEntity>, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<CategoryRuleEntity?>(null) }
    val people = rules.filter { it.match == RuleMatch.NAME.name || it.pattern.substringAfter('@', "").let { d -> d in personalHandles } }
    val merchants = rules - people.toSet()
    LazyColumn(Modifier.fillMaxSize().background(K.ground)) {
        item {
            TopBar("Rules", onBack)
            Text("Made when you pick \"this and future\" or \"always use this\". Tap one to change or delete it.",
                style = KType.meta.copy(fontSize = 14.sp), color = K.text2, modifier = Modifier.padding(horizontal = 24.dp))
            if (rules.isEmpty()) Text("No rules yet.", style = KType.body, color = K.text3, modifier = Modifier.padding(24.dp))
        }
        listOf("People" to people, "Merchants" to merchants).forEach { (title, list) ->
            if (list.isNotEmpty()) item {
                Row(Modifier.padding(start = 24.dp, top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
                    Text(title, style = KType.section, color = K.ink)
                    Text(" · ${list.size}", style = KType.body, color = K.text3)
                }
                KCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), padding = 16.dp) {
                    list.forEachIndexed { i, r ->
                        Column(Modifier.fillMaxWidth().clickable { editing = r }) {
                            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(displayName(r), style = KType.row, color = K.ink)
                                    VGap(4.dp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (title == "People") "Person" else "Merchant", style = KType.meta, color = K.text3)
                                        Icon(L.ArrowForward, null, tint = K.text3, modifier = Modifier.padding(horizontal = 6.dp).size(13.dp))
                                        if (r.categoryKey == LedgerRepository.EXCLUDED) Text("Not an expense", style = KType.chip, color = K.text2)
                                        else CategoryChip(r.categoryKey, r.subcategoryKey) { editing = r }
                                    }
                                }
                                Icon(L.KeyboardArrowRight, null, tint = K.text2)
                            }
                            if (i < list.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
                        }
                    }
                }
            }
        }
        item { VGap(48.dp) }
    }
    editing?.let { r ->
        var cat by remember(r.id) { mutableStateOf(r.categoryKey.takeIf { it != LedgerRepository.EXCLUDED }) }
        var sub by remember(r.id) { mutableStateOf(r.subcategoryKey) }
        KSheet({ editing = null }) {
            SheetHeader(displayName(r), "New payments from here go to the category you pick.") { editing = null }
            Column(Modifier.verticalScroll(rememberScrollState()).weight(1f, fill = false)) {
                app.expenseslog.ui.canvas.CanvasSized { app.expenseslog.ui.tocheck.CatPicker(Catalog.expense() + Catalog.income(), cat, sub, { if (it != cat) sub = null; cat = it }, { sub = it }) }
            }
            VGap(14.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Delete rule", { vm.deleteRule(r.id); editing = null }, Modifier.weight(1f), style = PillStyle.LIGHT)
                PillButton("Save", { cat?.let { vm.setRuleCategory(r.id, it, sub) }; editing = null }, Modifier.weight(1f), enabled = cat != null && (sub != null || Catalog.subs(cat!!).isEmpty()))
            }
        }
    }
}

private val personalHandles = setOf("okaxis", "okicici", "oksbi", "okhdfcbank", "ybl", "ibl", "axl", "apl")

private fun displayName(r: CategoryRuleEntity): String =
    if (r.match == RuleMatch.VPA.name) {
        r.pattern.substringBefore('@').replace(Regex("""[._\-\d]+"""), " ").trim()
            .split(' ').filter { it.isNotEmpty() }.joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }.ifEmpty { r.pattern }
    } else r.pattern


fun timeLabel(m: Int): String { val h = m / 60; return "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, m % 60, if (h < 12) "AM" else "PM") }

/** 10.2 / 10.2b New transaction alerts. */
@Composable
fun NewSpendsScreen(prefs: app.expenseslog.AppPrefs, onBack: () -> Unit) = app.expenseslog.ui.canvas.CanvasSized {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(prefs.askMode) }
    var after by remember { mutableStateOf(prefs.autoSaveAfter) }
    var reminder by remember { mutableStateOf(prefs.eveningReminder) }
    var time by remember { mutableStateOf(prefs.reminderMinutes) }
    var sheet by remember { mutableStateOf(false) }
    val allowed = app.expenseslog.notify.Notifications.allowed(context)
    val C = app.expenseslog.ui.canvas.C; val g = Color(0xFF5A6271)
    @Composable fun T(t: String, s: Int, w: Int = 400, c: Color = C.ink, mod: Modifier = Modifier) = app.expenseslog.ui.canvas.T(t, s, w, c, lh = if (s <= 15) 1.4f else null, modifier = mod)
    @Composable fun Opt(title: String, body: String, on: Boolean, click: () -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (on) C.soft.copy(alpha = .6f) else Color.Transparent).clickable(onClick = click).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(top = 2.dp).size(22.dp).clip(CircleShape).background(if (on) C.ink else C.white).then(if (on) Modifier else Modifier.border(2.dp, Color(0xFFC5CAD3), CircleShape)), contentAlignment = Alignment.Center) { if (on) Box(Modifier.size(8.dp).clip(CircleShape).background(C.white)) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { T(title, 16, 600); T(body, 14, 400, g) }
    }
    Column(Modifier.fillMaxSize().background(C.ground).verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 8.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { CircleButton(L.KeyboardArrowLeft, "Back", onBack); T("New spends", 22, 600) }
        T("When a spend is detected", 14, 600, g, Modifier.padding(start = 24.dp))
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.white).padding(6.dp)) {
            Opt("Ask for every spend", "Each spend gets a notification with Approve, Not a spend and Change. Recommended while Kharcha learns your merchants.", mode == "ALL") { mode = "ALL"; prefs.askMode = "ALL" }
            Opt("Ask only when unsure", "Merchants you approve often save on their own with a quiet note you can undo. New or unclear spends still ask.", mode == "UNSURE") { mode = "UNSURE"; prefs.askMode = "UNSURE" }
        }
        if (mode == "UNSURE") Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.white).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("Save on its own after", 16, 600)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(2, 3, 5).forEach { n -> val on = after == n
                Box(Modifier.weight(1f).height(44.dp).clip(CircleShape).background(if (on) C.ink else C.line2).clickable { after = n; prefs.autoSaveAfter = n }, contentAlignment = Alignment.Center) { T("$n approvals", 14, 600, if (on) C.white else C.ink) } } }
            T("Approvals for the same merchant or person, in the same category.", 13, 400, g)
        }
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.white).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T("Daily reminder", 16, 600); T("Only if something is left to check", 14, 400, g) }
                app.expenseslog.ui.canvas.CSwitch(reminder) { reminder = it; prefs.eveningReminder = it }
            }
            if (reminder) { Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                Row(Modifier.fillMaxWidth().clickable { sheet = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    T("Remind me at", 16, 600)
                    Row(Modifier.height(36.dp).clip(CircleShape).background(C.line2).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { T(timeLabel(time), 14, 600); Icon(L.KeyboardArrowRight, null, tint = C.ink, modifier = Modifier.size(14.dp)) }
                } }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
            Row(Modifier.fillMaxWidth().clickable { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { T("Notifications", 16, 600); T(if (allowed) "Allowed" else "Off: spends wait in To check", 13, 400, if (allowed) C.downFg else C.upFg) }
                T("Android settings", 14, 500); Spacer(Modifier.width(8.dp)); Icon(L.ExternalLink, null, tint = C.ink, modifier = Modifier.size(16.dp))
            }
        }
        T("Swiped-away spends always wait on Home under To check.", 13, 400, g, Modifier.padding(horizontal = 24.dp))
    }
    if (sheet) ReminderTimeSheet({ sheet = false }) { time = it; sheet = false }
}

/** 10.2c / 2.6b / 3.1b The one reminder-time sheet: hour, minute and AM/PM wheels on a grey band; the button names the time. */
@Composable
fun ReminderTimeSheet(onClose: () -> Unit, sub: String = "Only if something is left to check.", onPicked: (Int) -> Unit) {
    val ctx = LocalContext.current
    val prefs = (ctx.applicationContext as app.expenseslog.ExpensesApp).prefs
    var m by remember { mutableStateOf(prefs.reminderMinutes - prefs.reminderMinutes % 15) }
    val X = app.expenseslog.ui.l2.L2
    KSheet(onClose) { app.expenseslog.ui.canvas.CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                app.expenseslog.ui.canvas.T("Daily reminder time", 22, 600, X.ink, ls = -0.02f)
                app.expenseslog.ui.canvas.T(sub, 13, 400, X.t2, lh = 1.4f)
            }
            app.expenseslog.ui.l2.L2RoundButton(app.expenseslog.ui.l2.L2I.close, "Close", X.grey, onClick = onClose)
        }
        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(X.grey))
            Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val h12 = (m / 60).let { if (it % 12 == 0) 12 else it % 12 }
                fun to24(h: Int, pm: Boolean) = (h % 12) + if (pm) 12 else 0
                Wheel((1..12).map { "$it" }, h12 - 1, Modifier.weight(1f)) { i -> m = to24(i + 1, m >= 720) * 60 + m % 60 }
                app.expenseslog.ui.canvas.T(":", 22, 600, X.ink)
                Wheel(listOf("00", "15", "30", "45"), (m % 60) / 15, Modifier.weight(1f)) { i -> m = m / 60 * 60 + i * 15 }
                Wheel(listOf("AM", "PM"), if (m >= 720) 1 else 0, Modifier.weight(1f)) { i -> m = to24((m / 60).let { if (it % 12 == 0) 12 else it % 12 }, i == 1) * 60 + m % 60 }
            }
        }
        app.expenseslog.ui.l2.L2Button("Remind me at " + timeLabel(m)) { prefs.reminderMinutes = m; app.expenseslog.notify.ReminderWorker.schedule(ctx, replace = true); onPicked(m) }
    } } }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun Wheel(items: List<String>, selected: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    val state = androidx.compose.foundation.lazy.rememberLazyListState(selected)
    val pick by androidx.compose.runtime.rememberUpdatedState(onPick)
    val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { 44.dp.toPx() }
    val cur by remember { androidx.compose.runtime.derivedStateOf { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0 } }
    androidx.compose.runtime.LaunchedEffect(selected) { if (!state.isScrollInProgress && cur != selected) state.animateScrollToItem(selected) }
    androidx.compose.runtime.LaunchedEffect(state.isScrollInProgress) { if (!state.isScrollInProgress && cur != selected && cur in items.indices) pick(cur) }
    LazyColumn(modifier.height(220.dp), state = state, contentPadding = PaddingValues(vertical = 88.dp), flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state)) {
        items(items.size) { i -> Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) { app.expenseslog.ui.canvas.T(items[i], if (i == cur) 22 else 19, if (i == cur) 600 else 400, if (i == cur) app.expenseslog.ui.l2.L2.ink else if (kotlin.math.abs(i - cur) == 1) app.expenseslog.ui.l2.L2.t3 else app.expenseslog.ui.l2.L2.dotOff) } }
    }
}
