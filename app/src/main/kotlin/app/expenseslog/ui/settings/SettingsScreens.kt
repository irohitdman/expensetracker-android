package app.expenseslog.ui.settings

import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.layout.heightIn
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
    rulesLabel: String? = null,
) {
    var soon by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var reminderSheet by remember { mutableStateOf(false) }
    val appPrefs = (LocalContext.current.applicationContext as app.expenseslog.ExpensesApp).prefs
    val reminderLabel = app.expenseslog.ui.settings.timeLabel(appPrefs.reminderMinutes)
    val eveningReminder = appPrefs.eveningReminder
    // Settings option C (picked 20 Dec): grey #F6F7F9 r20 panels of rows with white circle icons, title and
    // subtitle, chevrons and hairlines on the text part only. Backup is a row in Your data.
    val backedUp = backupLabel.startsWith("Last")
    val lockSub = when (state.lockLabel) { "Fingerprint" -> "Fingerprint, falls back to your PIN"; "PIN" -> "Your PIN"; else -> "Off" }
    app.expenseslog.ui.canvas.CanvasSized { LazyColumn(Modifier.fillMaxSize().background(Color.White), contentPadding = contentPadding) {
        item {
            Column(Modifier.statusBarsPadding().padding(start = 18.dp, end = 18.dp, top = 22.dp), verticalArrangement = Arrangement.spacedBy(30.dp)) {
                app.expenseslog.ui.canvas.T("Settings", 30, 600, ls = -0.03f, lh = 1.1f, modifier = Modifier.padding(horizontal = 4.dp))
                PanelGroup("Tracking") {
                    PRow(if (manual) SI.manual else SI.sms, "How you add spends",
                        if (manual) "Added by you · SMS reading is off" else if (state.smsOn) "From bank SMS · ${state.monthsImported} month" + (if (state.monthsImported == 1) "" else "s") + " imported · ${state.banks} bank" + (if (state.banks == 1) "" else "s") else "SMS reading is off", first = true, onClick = onSms)
                    if (manual) PRow(SI.alarm, "Daily reminder", if (dailyReminder) "Every day at $reminderLabel, if nothing was added" else "Off") { reminderSheet = true }
                    else PRow(SI.bell, "New spends", (if (state.newSpends.startsWith("Ask only")) "Ask only when unsure" else "Ask each time") + (if (eveningReminder) " · reminder at $reminderLabel" else ""), onClick = onAlerts)
                }
                PanelGroup("Sorting") {
                    PRow(SI.grid, "Categories", "$categoryCount categor" + (if (categoryCount == 1) "y" else "ies") + " · $subCount subcategor" + (if (subCount == 1) "y" else "ies"), first = true, onClick = onCategories)
                    PRow(SI.wallet, "Payment modes", paymentModesLabel, onClick = onPaymentModes)
                    PRow(SI.wand, "Rules", rulesLabel ?: ("$ruleCount rule" + if (ruleCount == 1) "" else "s"), onClick = onRules)
                }
                PanelGroup("Privacy") { PRow(SI.lock, "App lock", lockSub, first = true) { onLock(true) } }
                PanelGroup("Your data", if (backedUp) "On this phone, with a copy on Google Drive." else "On this phone only. Google Drive backup is off.") {
                    PRow(SI.export, "Export", "Excel, CSV or PDF report", first = true, onClick = onExport)
                    PRow(SI.import, "Import", "A Kharcha Excel file, or another app's data", onClick = onImport)
                    PRow(SI.cloud, "Google Drive backup", if (backedUp) backupLabel else "Off", onClick = onBackup)
                    PRow(SI.trash, "Delete all my data", "Wipes every spend, rule and setting from this phone", danger = true) { confirmDelete = true }
                }
                Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    app.expenseslog.ui.l2.KharchaMark(34.dp)
                    app.expenseslog.ui.canvas.T("Kharcha", 22, 600, ls = -0.03f)
                    app.expenseslog.ui.canvas.T("Version " + app.expenseslog.BuildConfig.VERSION_NAME + " (" + app.expenseslog.BuildConfig.VERSION_CODE + ")", 12, 400, Color(0xFF6B7280))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("Privacy" to "privacy", "Terms" to "terms", "Delete your data" to "delete").forEachIndexed { i, (l, k) ->
                            if (i > 0) app.expenseslog.ui.canvas.T("·", 12, 400, Color(0xFF8E95A2))
                            app.expenseslog.ui.canvas.T(l, 12, 500, Color(0xFF5A6271), modifier = Modifier.clip(CircleShape).clickable { onLegal(k) }.padding(horizontal = 4.dp, vertical = 8.dp))
                        }
                    }
                }
            }
            VGap(130.dp)
        }
    } }
    if (reminderSheet) ReminderTimeSheet({ reminderSheet = false }) { reminderSheet = false }
    // 12.12
    if (confirmDelete) KSheet({ confirmDelete = false }) { app.expenseslog.ui.canvas.CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val X = app.expenseslog.ui.l2.L2
        app.expenseslog.ui.canvas.T("Delete all your data?", 22, 600, X.ink, ls = -0.02f)
        app.expenseslog.ui.canvas.T("Every spend, category, budget, rule and setting on this phone is wiped. Kharcha starts again from Welcome.", 15, 400, X.t2, lh = 1.5f)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(X.over.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            app.expenseslog.ui.canvas.T("This can’t be undone", 15, 600, X.over.fg)
            app.expenseslog.ui.canvas.T(if (backedUp) "Your last backup isn’t touched, but anything added since is gone." else "Google Drive backup is off, so there is no copy to restore from. Export first if you want one.", 14, 400, X.t2, lh = 1.45f)
        }
        Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(56.dp).clip(CircleShape).background(X.over.fg).clickable { confirmDelete = false; onDeleteAll() }, contentAlignment = Alignment.Center) { app.expenseslog.ui.canvas.T("Delete everything", 16, 600, Color.White) }
        app.expenseslog.ui.l2.L2Button("Cancel", app.expenseslog.ui.l2.L2Btn.TEXT, 48) { confirmDelete = false }
    } } }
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

/** Settings C group: 14/600 grey heading (and optional sub line), then a #F6F7F9 r20 panel of rows. */
@Composable
internal fun PanelGroup(title: String, sub: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            app.expenseslog.ui.canvas.T(title, 14, 600, Color(0xFF5A6271))
            if (sub != null) app.expenseslog.ui.canvas.T(sub, 13, 400, Color(0xFF6B7280), lh = 1.4f)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF6F7F9))) { content() }
    }
}

/** Settings C row: 40 dp white circle icon, 16/600 title, 13 grey subtitle, chevron; the hairline sits on the text part only. */
@Composable
internal fun PRow(icon: ImageVector, title: String, sub: String?, first: Boolean = false, danger: Boolean = false, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)?) {
    val red = Color(0xFFB42318)
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.padding(vertical = 13.dp).size(40.dp).clip(CircleShape).background(if (danger) Color(0xFFFCE9E6) else Color.White), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (danger) red else Color(0xFF14171C), modifier = Modifier.size(19.dp))
        }
        Box(Modifier.weight(1f)) {
            if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE6E8EC)))
            Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    app.expenseslog.ui.canvas.T(title, 16, 600, if (danger) red else Color(0xFF14171C), lh = 1.3f)
                    if (sub != null) app.expenseslog.ui.canvas.T(sub, 13, 400, Color(0xFF6B7280), lh = 1.4f)
                }
                if (trailing != null) trailing() else if (onClick != null && !danger) Icon(app.expenseslog.ui.l2.L2I.chev, null, tint = Color(0xFF8E95A2), modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** "14 rules · 2 people, 12 shops" for the Settings Rules row. */
fun rulesLabel(rules: List<CategoryRuleEntity>): String {
    val people = rules.count { it.match == RuleMatch.NAME.name || it.pattern.substringAfter('@', "") in personalHandles }
    val shops = rules.size - people
    if (rules.isEmpty()) return "No rules yet"
    return "${rules.size} rule" + (if (rules.size == 1) "" else "s") + " · $people " + (if (people == 1) "person" else "people") + ", $shops shop" + (if (shops == 1) "" else "s")
}

/** B13 row: 22 dp grey line icon, 16/500 title, value on the right in 14 #6B7280; min 52 high, no dividers. */
@Composable
private fun CRow(icon: ImageVector, title: String, value: String?, onClick: () -> Unit) = CRow(icon, title, value, Color(0xFF14171C), onClick)

@Composable
private fun CRow(icon: ImageVector, title: String, value: String?, color: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = if (color == Color(0xFF14171C)) Color(0xFF5A6271) else color, modifier = Modifier.size(22.dp))
        app.expenseslog.ui.canvas.T(title, 16, 500, color, maxLines = 1, modifier = Modifier.weight(1f))
        if (value != null) app.expenseslog.ui.canvas.T(value, 14, 400, Color(0xFF6B7280), maxLines = 1)
    }
}

/** B13 Settings icons (11.1c): one line set, stroke 1.8, 24 grid. */
private object SI {
    private fun i(n: String, d: String) = app.expenseslog.ui.kit.lucide("set_$n", d, stroke = 1.8f)
    val sms by lazy { i("sms", "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2zM8 8h8M8 12h5") }
    val manual by lazy { i("manual", "M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7M18.4 2.6a2.1 2.1 0 0 1 3 3L12 15l-4 1 1-4z") }
    val bell by lazy { i("bell", "M10.3 21a2 2 0 0 0 3.4 0M3.3 15.3A1 1 0 0 0 4 17h16a1 1 0 0 0 .7-1.7C19.4 14 18 12.5 18 8A6 6 0 0 0 6 8c0 4.5-1.4 6-2.7 7.3") }
    val alarm by lazy { i("alarm", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 9v4l2 2M5 3 2 6M22 6l-3-3M6.4 18.9 4 21M17.6 18.9 20 21") }
    val grid by lazy { i("grid", "M5 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM15 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM5 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2zM15 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z") }
    val wallet by lazy { i("wallet", "M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4") }
    val wand by lazy { i("wand", "M15 4V2M15 16v-2M8 9h2M20 9h2M17.8 11.8 19 13M17.8 6.2 19 5M3 21l9-9M12.2 6.2 11 5") }
    val lock by lazy { i("lock", "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2zM7 11V7a5 5 0 0 1 10 0v4M12 15v3") }
    val export by lazy { i("export", "M12 15V3M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5") }
    val import by lazy { i("import", "M12 3v12M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M17 8l-5-5-5 5") }
    val cloud by lazy { i("cloud", "M12 13v8M4 14.9A7 7 0 1 1 15.7 8h1.8a4.5 4.5 0 0 1 2.5 8.2M8 17l4-4 4 4") }
    val trash by lazy { i("trash", "M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2M10 11v6M14 11v6") }
}

@Composable
private fun SoonTag() = Text("Soon", style = KType.tiny.copy(fontSize = 12.sp), color = K.text2, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(K.ground).padding(horizontal = 8.dp, vertical = 3.dp))

/** L2 settings group: a small grey heading (and optional line), then rows straight on the white page. */
@Composable
private fun Group(title: String, sub: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

/** Rules made by "this and future" / "always use this", grouped into people and merchants. */
@Composable
fun RulesScreen(vm: KharchaViewModel, rules: List<CategoryRuleEntity>, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<CategoryRuleEntity?>(null) }
    val people = rules.filter { it.match == RuleMatch.NAME.name || it.pattern.substringAfter('@', "").let { d -> d in personalHandles } }
    val merchants = rules - people.toSet()
    // 10.6 rebuilt to the L2 board (0.10.1): To check header with counts, rows read as a sentence.
    val X = app.expenseslog.ui.l2.L2
    app.expenseslog.ui.canvas.CanvasSized { LazyColumn(Modifier.fillMaxSize().background(Color.White), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 48.dp)) {
        item {
            Box(Modifier.statusBarsPadding().padding(top = 12.dp)) {
                app.expenseslog.ui.l2.L2Header("Rules", "${rules.size} rule" + (if (rules.size == 1) "" else "s") + " · ${people.size} " + (if (people.size == 1) "person" else "people") + ", ${merchants.size} shop" + (if (merchants.size == 1) "" else "s"), close = false, onBack = onBack)
            }
            Spacer(Modifier.height(16.dp))
            app.expenseslog.ui.canvas.T("Made when you turn on “Always use this”. It starts on for shops and apps, and off for people, since you pay them for different things. Tap one to change or delete it.", 14, 400, X.t2, lh = 1.5f)
            if (rules.isEmpty()) Box(Modifier.padding(top = 22.dp)) { app.expenseslog.ui.home.EmptyCard(app.expenseslog.ui.l2.L2I.sliders, "No rules yet", "Approve a spend from a shop, and Kharcha files that shop the same way every time.", null, null) {} }
        }
        listOf("People" to people, "Shops" to merchants).forEach { (title, list) ->
            if (list.isNotEmpty()) item {
                app.expenseslog.ui.canvas.T("$title · ${list.size}" + if (title == "People") " · you turned these on" else "", 13, 600, X.t2, modifier = Modifier.padding(top = 22.dp, bottom = 4.dp))
                list.forEachIndexed { i, r ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(X.line))
                    Row(Modifier.fillMaxWidth().clickable { editing = r }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val name = displayName(r)
                        if (title == "People") Box(Modifier.size(40.dp).clip(CircleShape).background(X.grey), contentAlignment = Alignment.Center) {
                            app.expenseslog.ui.canvas.T(name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }, 14, 600, X.ink)
                        } else Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(app.expenseslog.ui.kit.catSoft(r.categoryKey)), contentAlignment = Alignment.Center) {
                            Icon(iconVector(Catalog.icon(r.categoryKey)), null, tint = app.expenseslog.ui.kit.catInk(r.categoryKey), modifier = Modifier.size(18.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            app.expenseslog.ui.canvas.T(name, 16, 600, X.ink, maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                app.expenseslog.ui.canvas.T(if (title == "People") "Person" else "Shop", 13, 400, X.t3)
                                Icon(app.expenseslog.ui.l2.L2I.swipe, null, tint = X.t3, modifier = Modifier.padding(horizontal = 6.dp).size(12.dp).graphicsLayer { rotationZ = 180f })
                                app.expenseslog.ui.canvas.T(if (r.categoryKey == LedgerRepository.EXCLUDED) "Not a spend" else Catalog.label(r.categoryKey, r.subcategoryKey), 13, 500, X.ink, maxLines = 1)
                            }
                        }
                        Icon(app.expenseslog.ui.l2.L2I.chev, null, tint = X.t4, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    } }
    editing?.let { r ->
        var cat by remember(r.id) { mutableStateOf(r.categoryKey.takeIf { it != LedgerRepository.EXCLUDED }) }
        var sub by remember(r.id) { mutableStateOf(r.subcategoryKey) }
        var making by remember { mutableStateOf(false) }
        if (making) NewCategoryHere({ making = false }) { cat = it; sub = null; making = false }
        // 10.6 edit (M8): the rule's sheet on L2, the category picker, then Delete rule and Save side by side.
        KSheet({ editing = null }) { app.expenseslog.ui.canvas.CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            app.expenseslog.ui.l2.L2SheetHead(displayName(r), "New payments from here go to the category you pick.") { editing = null }
            Column(Modifier.verticalScroll(rememberScrollState()).weight(1f, fill = false)) {
                app.expenseslog.ui.tocheck.CatPicker(Catalog.expense() + Catalog.income(), cat, sub, { if (it != cat) sub = null; cat = it }, { sub = it }, onNew = { making = true })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                app.expenseslog.ui.l2.L2Button("Delete rule", app.expenseslog.ui.l2.L2Btn.GREY, modifier = Modifier.weight(1f)) { vm.deleteRule(r.id); editing = null }
                app.expenseslog.ui.l2.L2Button("Save", enabled = cat != null && (sub != null || Catalog.subs(cat!!).isEmpty()), modifier = Modifier.weight(1f)) { cat?.let { vm.setRuleCategory(r.id, it, sub) }; editing = null }
            }
        } } }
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
    // E1: the outlined option card, ring on the left.
    @Composable fun Opt(title: String, body: String, on: Boolean, click: () -> Unit) = Box(Modifier.padding(vertical = 4.dp)) { app.expenseslog.ui.l2.OptionCard(title, body, on, onClick = click) }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { CircleButton(L.KeyboardArrowLeft, "Back", onBack); T("New spends", 22, 600) }
        T("When a spend is detected", 14, 600, g, Modifier.padding(start = 24.dp))
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Opt("Ask for every spend", "Each spend gets a notification with Approve, Not a spend and Change. Recommended while Kharcha learns your merchants.", mode == "ALL") { mode = "ALL"; prefs.askMode = "ALL" }
            Opt("Ask only when unsure", "Merchants you approve often save on their own with a quiet note you can undo. New or unclear spends still ask.", mode == "UNSURE") { mode = "UNSURE"; prefs.askMode = "UNSURE" }
        }
        if (mode == "UNSURE") Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF6F7F9)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("Save on its own after", 16, 600)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(2, 3, 5).forEach { n -> val on = after == n
                Box(Modifier.weight(1f).height(44.dp).clip(CircleShape).background(if (on) C.ink else Color.White).clickable { after = n; prefs.autoSaveAfter = n }, contentAlignment = Alignment.Center) { T("$n approvals", 14, 600, if (on) C.white else C.ink) } } }
            T("Approvals for the same merchant or person, in the same category.", 13, 400, g)
        }
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF6F7F9)).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { T("Daily reminder", 16, 600); T("Only if something is left to check", 14, 400, g) }
                app.expenseslog.ui.canvas.CSwitch(reminder) { reminder = it; prefs.eveningReminder = it }
            }
            if (reminder) { Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE6E8EC)))
                Row(Modifier.fillMaxWidth().clickable { sheet = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    T("Remind me at", 16, 600)
                    Row(Modifier.height(36.dp).clip(CircleShape).background(Color.White).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { T(timeLabel(time), 14, 600); Icon(L.KeyboardArrowRight, null, tint = C.ink, modifier = Modifier.size(14.dp)) }
                } }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE6E8EC)))
            Row(Modifier.fillMaxWidth().clickable { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { T("Notifications", 16, 600); T(if (allowed) "Allowed" else "Off: spends wait in To check", 13, 400, if (allowed) C.downFg else C.upFg) }
                T("Android settings", 14, 500); Spacer(Modifier.width(8.dp)); Icon(L.ExternalLink, null, tint = C.ink, modifier = Modifier.size(16.dp))
            }
        }
        T("Swiped-away spends wait for you behind the bell on Home.", 13, 400, g, Modifier.padding(horizontal = 24.dp))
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
