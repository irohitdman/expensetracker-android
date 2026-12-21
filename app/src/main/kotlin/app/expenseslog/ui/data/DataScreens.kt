package app.expenseslog.ui.data

import androidx.compose.foundation.border
import app.expenseslog.ui.l2.L2Button
import app.expenseslog.ui.l2.UnderKeyboard
import app.expenseslog.ui.l2.L2RoundButton
import app.expenseslog.ui.canvas.T
import app.expenseslog.ui.l2.L2
import app.expenseslog.ui.l2.L2Btn
import app.expenseslog.ui.l2.L2Button
import app.expenseslog.ui.l2.L2Header
import app.expenseslog.ui.l2.L2Switch
import app.expenseslog.ui.theme.Geist
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import app.expenseslog.ui.l2.L2I
import app.expenseslog.ui.onboarding.LocalOnbBack
import app.expenseslog.ui.onboarding.LocalOnbProgress
import app.expenseslog.ui.onboarding.FactRow
import app.expenseslog.ui.onboarding.OnbCard
import app.expenseslog.ui.onboarding.OnbStep
import androidx.compose.ui.focus.onFocusChanged
import app.expenseslog.ui.kit.AppToast
import app.expenseslog.data.DriveBackup
import androidx.compose.foundation.layout.navigationBarsPadding

import app.expenseslog.ui.kit.L
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.canvas.CanvasSized
import app.expenseslog.ui.canvas.CSheetHead
import app.expenseslog.ui.canvas.CRadio
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.expenseslog.app
import app.expenseslog.data.Backup
import app.expenseslog.data.BudgetEntity
import app.expenseslog.data.InstrumentEntity
import app.expenseslog.data.TransactionEntity
import app.expenseslog.export.ExportOptions
import app.expenseslog.export.Exporter
import app.expenseslog.sms.BackfillWorker
import app.expenseslog.ui.Dates
import app.expenseslog.ui.Money
import app.expenseslog.ui.kit.CheckBox
import app.expenseslog.ui.kit.Chip
import app.expenseslog.ui.kit.KCard
import app.expenseslog.ui.kit.KSheet
import app.expenseslog.ui.kit.KSwitch
import app.expenseslog.ui.kit.PillButton
import app.expenseslog.ui.kit.PillStyle
import app.expenseslog.ui.kit.TopBar
import app.expenseslog.ui.kit.VGap
import app.expenseslog.ui.theme.K
import app.expenseslog.ui.theme.KShape
import app.expenseslog.ui.theme.KType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

// Export ------------------------------------------------------------------------------------

private enum class Period(val label: String) { THIS_MONTH("This month"), LAST_MONTH("Last month"), THREE("Last 3 months"), YEAR("This year"), ALL("All time"), CUSTOM("Custom") }

/** Flow 5 Export: spreadsheet or PDF report for a period, saved where the user picks. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    txns: List<TransactionEntity>,
    instruments: List<InstrumentEntity>,
    budgets: List<BudgetEntity>,
    today: LocalDate,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 12.2: one Export screen with Excel, CSV and PDF report tabs.
    var format by remember { mutableStateOf(0) } // 0 Excel, 1 CSV, 2 PDF
    var period by remember { mutableStateOf(Period.THREE) }
    var custom by remember { mutableStateOf(today.withDayOfMonth(1) to today) }
    var picking by remember { mutableStateOf(false) }
    var moneyIn by remember { mutableStateOf(true) }
    var notSpending by remember { mutableStateOf(false) }
    var sms by remember { mutableStateOf(false) }
    var restorable by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val prefs = context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    var dest by remember { mutableStateOf(prefs.getString("export_dest", "drive") ?: "drive") }
    var chooseDest by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<ExportDone?>(null) }

    val earliest = txns.minOfOrNull { it.occurredAt }?.let { Dates.date(it) } ?: today
    val (from, to) = when (period) {
        Period.THIS_MONTH -> today.withDayOfMonth(1) to today
        Period.LAST_MONTH -> YearMonth.from(today).minusMonths(1).let { it.atDay(1) to it.atEndOfMonth() }
        Period.THREE -> YearMonth.from(today).minusMonths(2).atDay(1) to today
        Period.YEAR -> today.withDayOfYear(1) to today
        Period.ALL -> earliest to today
        Period.CUSTOM -> custom
    }
    val pdf = format == 2
    val options = ExportOptions(from, to, moneyIn, notSpending, sms && !pdf)
    val rows = remember(txns, options) { Exporter.select(txns, options) }
    val ext = when (format) { 0 -> ".xlsx"; 1 -> ".csv"; else -> ".pdf" }
    val mime = when (format) { 0 -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; 1 -> "text/csv"; else -> "application/pdf" }
    val fileName = "Kharcha " + Dates.dayMonth(from) + (if (from.year != to.year) " " + from.year else "") + "–" + Dates.dayMonth(to) + " " + to.year + ext

    suspend fun writeTo(out: java.io.OutputStream): Int = withContext(Dispatchers.IO) {
        val db = context.app.database
        val bodies = if (options.smsText) rows.mapNotNull { t -> t.rawSmsId?.let { id -> db.rawSms().get(id)?.let { id to it.body } } }.toMap() else emptyMap()
        when (format) {
            0 -> Exporter.writeXlsx(rows, instruments, { bodies[it] }, restorable, db.categories().all(), db.rules().all(), budgets, out)
            1 -> { Exporter.writeCsv(rows, instruments, { bodies[it] }, out); 1 }
            else -> { Exporter.writePdf(context, txns, options, budgets, out); 1 }
        }
    }
    fun finish(where: String, uri: Uri?, sheets: Int, size: Long) {
        busy = false
        done = ExportDone(fileName, where, uri, sheets, size, rows.size, format == 0 && restorable, Catalog.expense().size.toString() + " + " + Catalog.expense().sumOf { Catalog.subs(it.key).size } + " subcategories", vmRuleCount(context), budgets.map { it.category }.distinct().size)
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri: Uri? ->
        if (uri == null) { busy = false; return@rememberLauncherForActivityResult }
        scope.launch {
            val sheets = runCatching { context.contentResolver.openOutputStream(uri)!!.use { writeTo(it) } }.getOrNull()
            if (sheets == null) { busy = false; AppToast.show("Couldn't save the file. Try another place.", long = true); return@launch }
            val size = runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L }.getOrDefault(0L)
            finish(whereLabel(uri), uri, sheets, size)
        }
    }
    fun export() {
        busy = true
        when (dest) {
            "phone" -> scope.launch {
                // This phone: straight into Downloads, no picker.
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            val values = android.content.ContentValues().apply {
                                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                                put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
                            }
                            val uri = context.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
                            val n = context.contentResolver.openOutputStream(uri)!!.use { writeTo(it) }
                            Triple(uri, n, context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L)
                        } else null
                    }
                }.getOrNull()
                if (result == null) save.launch(fileName) else finish("This phone · Downloads", result.first, result.second, result.third)
            }
            "share" -> scope.launch {
                val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                val f = java.io.File(dir, fileName)
                val n = runCatching { f.outputStream().use { writeTo(it) } }.getOrNull()
                busy = false
                if (n == null) { AppToast.show("Couldn't make the file.", long = true); return@launch }
                val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", f)
                context.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime)
                    .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "Send $fileName"))
            }
            else -> save.launch(fileName) // Google Drive (or anywhere) through the system picker.
        }
    }

    done?.let { d -> ExportDoneScreen(d, onShare = {
        d.uri?.let { u -> context.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime)
            .putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share")) }
    }, onOpen = {
        d.uri?.let { u -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)) } }
    }, onDone = onBack); return }

    Column(Modifier.fillMaxSize().background(K.ground)) {
        TopBar("Export", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Segmented(Modifier.padding(horizontal = 20.dp), listOf(L.TableChart to "Excel", L.Description to "CSV", L.PictureAsPdf to "PDF report"), format) { format = it }
            Text(
                when (format) {
                    0 -> "A real Excel file (.xlsx) that opens in Excel, Google Sheets and Numbers. Kharcha can read it back later."
                    1 -> "A plain CSV file. One row per transaction, opens anywhere."
                    else -> "A short report: totals, where it went, budgets and every transaction. Good for printing or sharing."
                },
                style = KType.meta.copy(fontSize = 14.sp), color = K.text2, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
            Label("Period")
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Period.entries.forEach { p ->
                    val on = period == p
                    Text(p.label, style = KType.chip.copy(fontSize = 14.sp), color = if (on) Color.White else K.ink,
                        modifier = Modifier.height(38.dp).clip(KShape.pill).background(if (on) K.ink else K.card)
                            .clickable { period = p; if (p == Period.CUSTOM) picking = true }.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            }
            Text(Dates.dayMonth(from) + " " + from.year + " to " + Dates.dayMonth(to) + " " + to.year + " · ${rows.size} transaction" + if (rows.size == 1) "" else "s",
                style = KType.meta, color = K.text3, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
            Label("In the file")
            KCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), padding = 16.dp) {
                ToggleRow(L.CallReceived, K.tileIcon, K.ground, "Money in", "Salary, refunds, cashback", moneyIn) { moneyIn = it }
                ToggleRow(L.SwapHoriz, K.tileIcon, K.ground, "Transfers and not spending", "Self transfers, card bills", notSpending, divider = !pdf) { notSpending = it }
                if (!pdf) ToggleRow(L.Description, K.tileIcon, K.ground, "SMS text", "Adds the original SMS to each row", sms, divider = format == 0) { sms = it }
                if (format == 0) ToggleRow(L.History, K.tileIcon, K.ground, "Make it restorable", "Adds categories, rules and budgets so Kharcha can rebuild from this file", restorable, divider = false) { restorable = it }
            }
            VGap(12.dp)
            KCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable { chooseDest = true }, padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DestIcon(dest)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Save to", style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
                        Text(destTitle(dest), style = KType.rowMedium, color = K.ink)
                    }
                    Text("Change", style = KType.body.copy(fontSize = 14.sp), color = K.text2)
                    Icon(L.KeyboardArrowRight, null, tint = K.text2, modifier = Modifier.size(16.dp))
                }
            }
            VGap(14.dp)
            PillButton(
                if (busy) "Saving…" else "Export ${rows.size} transaction" + if (rows.size == 1) "" else "s",
                { export() }, Modifier.padding(horizontal = 20.dp).fillMaxWidth(), enabled = !busy && rows.isNotEmpty(), height = 54.dp,
            )
        }
    }

    if (chooseDest) SaveToSheet(dest, onClose = { chooseDest = false }) { d -> dest = d; prefs.edit().putString("export_dest", d).apply(); chooseDest = false }

    if (picking) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = custom.first.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            initialSelectedEndDateMillis = custom.second.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    val s = state.selectedStartDateMillis; val e = state.selectedEndDateMillis ?: s
                    if (s != null && e != null) custom = Instant.ofEpochMilli(s).atZone(ZoneOffset.UTC).toLocalDate() to Instant.ofEpochMilli(e).atZone(ZoneOffset.UTC).toLocalDate()
                    picking = false
                }) { Text("Done", color = K.ink) }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel", color = K.text2) } },
        ) { DateRangePicker(state, Modifier.height(480.dp), title = null, showModeToggle = false) }
    }
}

// Backup and restore ------------------------------------------------------------------------

/** Flow 5 Backup and restore: one password-locked file, saved and opened through the system picker. */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    var now by remember { mutableStateOf<Backup.Summary?>(null) }
    var lastAt by remember { mutableStateOf(app.prefs.lastBackupMillis) }
    var lastWhere by remember { mutableStateOf(app.prefs.lastBackupWhere) }
    var reminder by remember { mutableStateOf(app.prefs.backupReminder) }
    var askPassword by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf<CharArray?>(null) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(lastAt) { now = withContext(Dispatchers.IO) { Backup.summaryOf(app.database) } }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val pw = password; password = null
        if (uri == null || pw == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)!!.use { Backup.write(app.database, carriedPrefs(app.prefs), pw, it) } }
            }
            pw.fill(' ')
            busy = false
            result.onSuccess {
                app.prefs.lastBackupMillis = System.currentTimeMillis()
                app.prefs.lastBackupWhere = whereLabel(uri)
                lastAt = app.prefs.lastBackupMillis; lastWhere = app.prefs.lastBackupWhere
                AppToast.show("Backed up ${it.transactions} transactions", long = true)
            }.onFailure { AppToast.show("Couldn't save the backup. Try another place.", long = true) }
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> if (uri != null) restoreUri = uri }
    var pendingToken by remember { mutableStateOf<(suspend (String) -> Unit)?>(null) }
    var pendingDrive by remember { mutableStateOf(false) }
    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val block = pendingToken; pendingToken = null
        val token = runCatching { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(res.data).accessToken }.getOrNull()
        if (token != null && block != null) scope.launch { block(token) } else { pendingDrive = false; AppToast.show("Google Drive wasn't allowed.", long = true) }
    }

    // Google Drive backup (12.7–12.11).
    var drive by remember { mutableStateOf(app.prefs.driveBackup) }
    var wifiOnly by remember { mutableStateOf(app.prefs.driveWifiOnly) }
    var drivePassword by remember { mutableStateOf(false) }
    var restoreChoice by remember { mutableStateOf(false) }
    fun driveToast(msg: String) = AppToast.show(msg, long = true)
    suspend fun driveUpload(token: String) {
        val pw = DriveBackup.Passphrase.get(context) ?: return
        busy = true
        val r = runCatching { DriveBackup.upload(context, token, pw) }
        pw.fill(' '); busy = false
        r.onSuccess { lastAt = app.prefs.lastBackupMillis; lastWhere = app.prefs.lastBackupWhere; driveToast("Backed up to Google Drive") }
            .onFailure { driveToast("Couldn't reach Google Drive. It will try again later.") }
    }
    fun withToken(block: suspend (String) -> Unit) = scope.launch {
        val auth = runCatching { DriveBackup.authorize(context) }.getOrElse { driveToast("Google sign-in isn't available on this phone."); return@launch }
        val token = auth.accessToken
        if (token != null) block(token)
        else auth.pendingIntent?.let { pendingToken = block; authLauncher.launch(androidx.activity.result.IntentSenderRequest.Builder(it.intentSender).build()) }
    }

    // E2 (12.7 / G1 off, 12.10 / K1 on): L2 page, the state in one big card, plain rows under 14/600 headings.
    val X = L2
    Column(Modifier.fillMaxSize().background(Color.White)) {
        CanvasSized { Box(Modifier.statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp)) {
            L2Header("Backup and restore", if (drive) "Google Drive backup is on" else "Google Drive backup is off", close = false, onBack = onBack)
        } }
        CanvasSized { Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 30.dp)) {
            if (!drive) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(X.grey).padding(horizontal = 20.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(L2I.cloud, null, tint = X.ink, modifier = Modifier.size(22.dp)) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        T("Back up to your Google Drive", 26, 600, X.ink, ls = -0.03f, lh = 1.15f)
                        T("Off until you turn it on. If you change or lose your phone, you get every spend back.", 15, 400, X.t2, lh = 1.5f)
                    }
                    listOf(
                        Triple(L.Lock, "Locked with your passphrase", "Encrypted on this phone before it leaves. Google can’t read it, and neither can we."),
                        Triple(L.VisibilityOff, "Hidden in your Drive", "Kept in a private Kharcha folder. It doesn’t show up in your files."),
                        Triple(L.Shield, "No Kharcha account", "We have no servers. Your Google account is the only key."),
                    ).forEach { (icon, t, sub) ->
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE1E4E9)))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(icon, null, tint = X.ink, modifier = Modifier.size(18.dp)) }
                            Column(Modifier.padding(top = 1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { T(t, 15, 600, X.ink); T(sub, 13, 400, X.t2, lh = 1.45f) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.Center) {
                    T("Already have a backup file? ", 14, 400, X.t2)
                    Text("Restore it", Modifier.clickable(enabled = !busy) { pick.launch(arrayOf("*/*")) }, color = X.ink,
                        style = TextStyle(fontFamily = Geist, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline))
                }
                if (lastAt > 0) T("Last backup file: " + ago(lastAt) + (lastWhere?.let { " · $it" } ?: ""), 13, 400, X.t3, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            } else {
                DriveOn(now, lastAt, busy, wifiOnly, { withToken { driveUpload(it) } }, { wifiOnly = it; app.prefs.driveWifiOnly = it; DriveBackup.schedule(context, it) }, { drivePassword = true }, { restoreChoice = true }, { askPassword = true }) {
                    drive = false; app.prefs.driveBackup = false; DriveBackup.cancel(context); DriveBackup.Passphrase.set(context, null)
                }
            }
        } }
        if (!drive) CanvasSized { Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            L2Button("Back up to Google Drive", enabled = !busy) { withToken { pendingDrive = true; drivePassword = true } }
            L2Button(if (busy) "Working…" else "Save a backup file instead", L2Btn.GREY, enabled = !busy) { askPassword = true }
        } }
    }

    if (restoreChoice) KSheet({ restoreChoice = false }) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CSheetHead("Restore", "Your passphrase opens it. Nothing changes until you confirm.") { restoreChoice = false }
        CRadio("From Google Drive", "Your latest Drive backup", false, { restoreChoice = false; withToken { token -> val r = DriveBackup.latest(token); if (r == null) driveToast("No backup in your Drive yet.") else restoreUri = android.net.Uri.fromFile(DriveBackup.download(context, token, r)) } })
        CRadio("From a file", "A .kharcha backup you saved", false, { restoreChoice = false; pick.launch(arrayOf("*/*")) }, divider = false)
    } } }
    if (drivePassword) {
        NewPasswordSheet(drive = true, onClose = { drivePassword = false; pendingDrive = false }) { pw ->
            drivePassword = false
            DriveBackup.Passphrase.set(context, pw)
            if (pendingDrive) { pendingDrive = false; drive = true; app.prefs.driveBackup = true; DriveBackup.schedule(context, wifiOnly) }
            withToken { driveUpload(it) }
        }
    }
    if (askPassword) {
        NewPasswordSheet(drive = false, onClose = { askPassword = false }) { pw ->
            askPassword = false
            password = pw
            save.launch("Kharcha-" + LocalDate.now() + ".kharcha")
        }
    }
    restoreUri?.let { uri ->
        RestoreSheet(uri, now, onClose = { restoreUri = null }) {
            restoreUri = null
            lastAt = app.prefs.lastBackupMillis + 1 // refresh counts
            AppToast.show("Restored. Newer bank SMS are being added back.", long = true)
        }
    }
}

/** Settings that make the restored data behave the same; the app lock and PIN stay per phone. */
private fun carriedPrefs(p: app.expenseslog.AppPrefs) = JSONObject()
    .put("historyStartMillis", p.historyStartMillis)
    .put("backfillMonths", p.backfillMonths)
    .put("askMode", p.askMode)
    .put("autoSaveAfter", p.autoSaveAfter)

private fun whereLabel(uri: Uri): String = when {
    uri.authority?.contains("google.android.apps.docs") == true -> "Google Drive"
    uri.authority?.startsWith("com.android.externalstorage") == true || uri.authority?.contains("downloads") == true -> "This phone"
    else -> "Saved file"
}

private fun ago(millis: Long): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(Dates.date(millis), LocalDate.now())
    return when (days) { 0L -> "today"; 1L -> "yesterday"; else -> "$days days ago" }
}

/** 12.9 Set a backup passphrase. */
/** 2.9c / 12.9 Set a backup passphrase. The can't-be-recovered warning is amber (a caution), the tick box ink. */
@Composable
private fun NewPasswordSheet(drive: Boolean, onClose: () -> Unit, onDone: (CharArray) -> Unit) {
    var pw by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    val mismatch = again.isNotEmpty() && again != pw
    val X = L2
    KSheet(onClose) { CanvasSized { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            T("Set a backup passphrase", 22, 600, X.ink, ls = -0.02f, modifier = Modifier.weight(1f).padding(top = 8.dp))
            L2RoundButton(L2I.close, "Close", X.grey, onClick = onClose)
        }
        T("Your backup is encrypted with this before it leaves your phone. You’ll type it to restore on a new phone.", 14, 400, X.t2, lh = 1.5f)
        Column { PasswordField("Passphrase", pw, { pw = it }, hint = "At least 8 characters. A few unrelated words work well.") }
        Column { PasswordField("Type it again", again, { again = it }, hint = if (mismatch) "Doesn't match" else null, error = mismatch) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(X.near.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            T("If you forget it, the backup is gone.", 14, 600, X.ink)
            T("Only you hold this passphrase. Kharcha and Google can’t reset it or open the backup for you.", 13, 400, X.near.t2, lh = 1.45f)
            VGap(6.dp)
            Row(Modifier.fillMaxWidth().clickable { saved = !saved }, verticalAlignment = Alignment.CenterVertically) { CheckBox(saved); Spacer(Modifier.width(10.dp)); T("I’ve written this passphrase down somewhere safe.", 13, 500, X.ink) }
        }
        UnderKeyboard { L2Button(if (drive) "Turn on backup" else "Choose where to save", enabled = pw.length >= 8 && pw == again && saved) { onDone(pw.toCharArray()) } }
    } } }
}

@Composable
private fun DriveOn(now: Backup.Summary?, lastAt: Long, busy: Boolean, wifi: Boolean, onBackup: () -> Unit, onWifi: (Boolean) -> Unit, onPass: () -> Unit, onRestore: () -> Unit, onFile: () -> Unit, onOff: () -> Unit) {
    val X = L2; val g = L2.track
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(g.bg).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon(L.VerifiedUser, null, tint = g.fg, modifier = Modifier.size(20.dp)) }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) { T(if (lastAt > 0) "Backed up " + ago(lastAt) else "No backup yet", 18, 600, X.ink); T("Google Drive · encrypted", 13, 400, g.t2) }
        }
        Column { Box(Modifier.fillMaxWidth().height(1.dp).background(g.t2.copy(alpha = .16f))); Row(Modifier.fillMaxWidth().padding(top = 14.dp).height(IntrinsicSize.Min)) {
            listOf(now?.transactions to "transactions", now?.rules to "rules", now?.budgets to "budgets").forEachIndexed { i, (v, label) ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(g.t2.copy(alpha = .16f)))
                Column(Modifier.weight(1f).padding(start = if (i == 0) 0.dp else 12.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    T(v?.let { Money.group(it.toLong()) } ?: "–", 22, 600, X.ink, ls = -0.02f, num = true); T(label, 12, 400, g.t2) }
            }
        } }
        L2Button(if (busy) "Working…" else "Back up now", L2Btn.GREY, height = 48, enabled = !busy, modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Color.White), onClick = onBackup)
    }
    T("Google Drive backup", 14, 600, X.t2, modifier = Modifier.padding(top = 26.dp, bottom = 8.dp))
    PlainRow("Back up", "Daily, at 2:00 AM when charging", false, right = { Box(Modifier.height(32.dp).clip(CircleShape).background(X.grey).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T("Daily", 13, 600, X.ink) } })
    PlainRow("Use Wi-Fi only", "Never uses mobile data", true, onClick = { onWifi(!wifi) }, right = { L2Switch(wifi, onWifi) })
    PlainRow("Change backup passphrase", "Re-encrypts your next backup", true, onClick = onPass, right = { Icon(L2I.chev, null, tint = X.t4, modifier = Modifier.size(16.dp)) })
    T("Restore and files", 14, 600, X.t2, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
    IconNavRow(L.Upload, "Restore", "From Google Drive or a file", false, onRestore)
    IconNavRow(L.Download, "Save a backup file", "Keep a copy anywhere you like", true, onFile)
    Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp).clickable(onClick = onOff), contentAlignment = Alignment.Center) { T("Turn off Drive backup", 15, 600, Color(0xFFB42318)) }
}

/** K1 rows: title 15/600 and a 12.5 line, a hairline above all but the first, something on the right. */
@Composable
private fun PlainRow(title: String, sub: String, top: Boolean, onClick: (() -> Unit)? = null, right: @Composable () -> Unit) {
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T(title, 15, 600, L2.ink); T(sub, 13, 400, L2.t3, lh = 1.45f) }
        right()
    }
}

@Composable
private fun IconNavRow(icon: ImageVector, title: String, sub: String, top: Boolean, onClick: () -> Unit) {
    if (top) Box(Modifier.fillMaxWidth().height(1.dp).background(L2.line))
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(L2.grey), contentAlignment = Alignment.Center) { Icon(icon, null, tint = L2.ink, modifier = Modifier.size(18.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) { T(title, 16, 600, L2.ink); T(sub, 13, 400, L2.t3) }
        Icon(app.expenseslog.ui.l2.L2I.chev, null, tint = L2.t4, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, sub: String, onClick: (() -> Unit)?, divider: Boolean = true) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, K.accentText, K.ground); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(title, style = KType.rowMedium, color = K.ink); Text(sub, style = KType.meta, color = K.text3) }
            if (onClick != null) Icon(L.KeyboardArrowRight, null, tint = K.text2)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
    }
}

@Composable
private fun RestoreSheet(uri: Uri, current: Backup.Summary?, onClose: () -> Unit, onRestored: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    var pw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf<Backup.Snapshot?>(null) }
    var busy by remember { mutableStateOf(false) }
    val name = remember(uri) {
        runCatching { context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() ?: "Backup file"
    }
    KSheet(onClose) {
        VGap(12.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(L.Upload, K.ink, K.ground)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(if (snapshot == null) "Open this backup" else "Restore this backup?", style = KType.section, color = K.ink)
                Text(name, style = KType.meta, color = K.text3)
            }
        }
        VGap(16.dp)
        val snap = snapshot
        if (snap == null) {
            PasswordField("Backup passphrase", pw, { pw = it; error = null }, hint = error, error = error != null)
            VGap(18.dp)
            UnderKeyboard { PillButton(if (busy) "Unlocking…" else "Unlock", {
                busy = true
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)!!.use { Backup.open(it, pw.toCharArray()) } } }
                    busy = false
                    r.onSuccess { snapshot = it }.onFailure {
                        error = when (it) { is Backup.WrongPassword -> "Wrong passphrase. Try again."; is Backup.NotABackup -> it.message; else -> "Couldn't read this file." }
                    }
                }
            }, Modifier.fillMaxWidth(), enabled = pw.isNotEmpty() && !busy) }
        } else {
            val s = snap.summary
            val phone = current?.transactions ?: 0
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Mini(Modifier.weight(1f), s.transactions, "in the backup", K.ground, K.ink)
                Mini(Modifier.weight(1f), phone, "on this phone", K.ground, K.ink)
                if (phone > s.transactions) Mini(Modifier.weight(1f), phone - s.transactions, "only on phone", K.accentSoft, K.accentText)
            }
            VGap(14.dp)
            // 12.11: "Add what's missing" is the default; "Replace everything" is for a new phone.
            var replace by remember { mutableStateOf(false) }
            val onlyPhone = ((current?.transactions ?: 0) - s.transactions).coerceAtLeast(0)
            KCard(Modifier.fillMaxWidth(), padding = 4.dp) {
                RadioOption("Add what’s missing", "Brings back spends that are in the backup but not here. Keeps everything newer and your edits.", !replace) { replace = false }
                Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
                RadioOption("Replace everything", "This phone becomes the backup." + if (onlyPhone > 0) " About $onlyPhone newer spends here would go." else "", replace) { replace = true }
            }
            VGap(18.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Cancel", onClose, Modifier.weight(1f), style = PillStyle.LIGHT, height = 54.dp)
                PillButton(if (busy) "Restoring…" else "Restore", {
                    busy = true
                    scope.launch {
                        val r = withContext(Dispatchers.IO) {
                            runCatching {
                                Backup.restore(app.database, snap, replace)
                                val p = snap.prefs
                                if (p.has("historyStartMillis")) app.prefs.historyStartMillis = p.getLong("historyStartMillis")
                                if (p.has("backfillMonths")) app.prefs.backfillMonths = p.getInt("backfillMonths")
                                if (p.has("askMode")) app.prefs.askMode = p.getString("askMode")
                                if (p.has("autoSaveAfter")) app.prefs.autoSaveAfter = p.getInt("autoSaveAfter")
                                // Re-read the inbox: SMS already in the backup are skipped, newer ones come back.
                                app.prefs.backfillDone = false
                                BackfillWorker.enqueue(context)
                            }
                        }
                        busy = false
                        r.onSuccess { onRestored() }.onFailure { error = it.message ?: "Couldn't restore."; snapshot = null }
                    }
                }, Modifier.weight(1.4f), style = if (replace) PillStyle.DANGER else PillStyle.DARK, enabled = !busy, height = 54.dp)
            }
        }
    }
}

@Composable
private fun Mini(modifier: Modifier, n: Int, label: String, bg: Color, fg: Color) =
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(12.dp)) { Text(Money.group(n.toLong()), style = KType.row, color = fg); Text(label, style = KType.meta.copy(fontSize = 12.sp), color = fg) }

@Suppress("unused") @Composable
private fun Compare(modifier: Modifier, label: String, count: Int, last: Long?) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(K.ground).padding(12.dp)) {
        Text(label, style = KType.meta.copy(fontSize = 12.sp), color = K.text3)
        Text(Money.group(count.toLong()) + " transactions", style = KType.row, color = K.ink)
        Text(last?.let { "up to " + Dates.dayMonth(Dates.date(it)) } ?: "none yet", style = KType.meta.copy(fontSize = 12.sp), color = K.text3)
    }
}

// Shared bits -------------------------------------------------------------------------------

@Composable
private fun Label(text: String) =
    Text(text, style = KType.chip, color = K.text2, modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 8.dp))

@Composable
private fun Stat(modifier: Modifier, value: Int?, label: String) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(K.ground).padding(10.dp)) {
        Text(value?.let { Money.group(it.toLong()) } ?: "–", style = KType.row, color = K.ink)
        Text(label, style = KType.meta.copy(fontSize = 12.sp), color = K.text3)
    }
}

@Composable
private fun IconTile(icon: ImageVector, fg: Color, bg: Color) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, fg: Color, bg: Color, title: String, sub: String?, checked: Boolean, divider: Boolean = true, onChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, fg, bg)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = KType.rowMedium, color = K.ink)
                if (sub != null) Text(sub, style = KType.meta, color = K.text3)
            }
            KSwitch(checked, onChange)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
    }
}

@Composable
private fun Segmented(modifier: Modifier, options: List<Pair<ImageVector, String>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(K.barZero).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { i, (icon, label) ->
            val on = i == selected
            Row(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(if (on) K.card else Color.Transparent).clickable { onSelect(i) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = if (on) K.ink else K.text2, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = KType.button.copy(fontSize = 15.sp), color = if (on) K.ink else K.text2)
            }
        }
    }
}

@Composable
private fun PasswordField(label: String, value: String, onChange: (String) -> Unit, hint: String? = null, error: Boolean = false) {
    var show by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val X = L2
    // E6 tone: no outline; the fill and the label carry the state.
    val tone = app.expenseslog.ui.l2.Tone
    T(label, 13, if (focused || error) 600 else 500, if (error) tone.errorText else if (focused) X.ink else tone.label, modifier = Modifier.padding(horizontal = 4.dp))
    VGap(6.dp)
    Row(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp)).background(if (error) tone.error else if (focused) tone.focused else tone.rest)
        .padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = KType.body.copy(fontSize = 18.sp, color = X.ink, letterSpacing = if (show) 0.sp else 3.sp),
            cursorBrush = SolidColor(X.orange),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
        )
        Icon(if (show) L.VisibilityOff else L.Visibility, if (show) "Hide" else "Show", tint = X.t4,
            modifier = Modifier.size(20.dp).clickable { show = !show })
    }
    if (hint != null) { VGap(6.dp); T(hint, 13, 400, if (error) tone.errorText else X.t3, modifier = Modifier.padding(horizontal = 4.dp)) }
}

class ExportDone(val name: String, val where: String, val uri: Uri?, val sheets: Int, val size: Long, val rows: Int, val restorable: Boolean, val cats: String = "", val rules: Int = 0, val budgets: Int = 0)

private fun destTitle(d: String) = when (d) { "phone" -> "This phone · Downloads"; "share" -> "Send to an app"; else -> "Google Drive › Kharcha" }

@Composable
private fun DestIcon(d: String) = Box(
    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (d == "drive") K.downBg else K.ground), contentAlignment = Alignment.Center,
) { Icon(when (d) { "phone" -> L.Smartphone; "share" -> L.ExternalLink; else -> L.Cloud }, null, tint = if (d == "drive") K.downFg else K.tileIcon, modifier = Modifier.size(20.dp)) }

/** 12.3 Where should it go? Remembered for next time. */
@Composable
private fun SaveToSheet(current: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    var pick by remember { mutableStateOf(current) }
    app.expenseslog.ui.kit.KSheet(onClose) {
        Text("Where should it go?", style = KType.section.copy(fontSize = 22.sp), color = K.ink, modifier = Modifier.padding(top = 8.dp))
        Text("Kharcha remembers your choice for next time.", style = KType.body.copy(fontSize = 14.sp), color = K.text3)
        VGap(16.dp)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF7F5F2)).padding(horizontal = 14.dp, vertical = 4.dp)) {
            listOf(
                Triple("drive", "Google Drive", "Pick My Drive › Kharcha in the next screen"),
                Triple("phone", "This phone", "Downloads folder"),
                Triple("share", "Send to an app", "WhatsApp, Gmail, or anywhere else"),
            ).forEachIndexed { i, (k, t, sub) ->
                Row(Modifier.fillMaxWidth().clickable { pick = k }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    DestIcon(k)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t, style = KType.rowMedium, color = K.ink)
                        Text(sub, style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
                    }
                    app.expenseslog.ui.kit.RadioDot(pick == k)
                }
                if (i < 2) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFECE8E3)))
            }
        }
        VGap(12.dp)
        Row(verticalAlignment = Alignment.Top) {
            Icon(L.Info, null, tint = K.text2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("The file is a normal, readable file. Kharcha doesn't upload anything on its own; you pick the place every time.",
                style = KType.meta.copy(fontSize = 13.sp, lineHeight = 18.sp), color = K.text2)
        }
        VGap(14.dp)
        PillButton("Save here", { onPick(pick) }, Modifier.fillMaxWidth(), height = 54.dp)
        VGap(8.dp)
    }
}

/** 12.4 Saved: the file, what's in it, and Open / Share / Done. */
@Composable
private fun ExportDoneScreen(d: ExportDone, onShare: () -> Unit, onOpen: () -> Unit, onDone: () -> Unit) {
    if (d.name.endsWith(".pdf") && d.uri != null) { PdfPreview(d, onShare, onDone); return }
    Column(Modifier.fillMaxSize().background(K.ground).navigationBarsPadding()) {
        TopBar("Export", onDone)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(K.downBg), contentAlignment = Alignment.Center) {
                Icon(L.Check, null, tint = K.downFg, modifier = Modifier.size(30.dp))
            }
            VGap(12.dp)
            Text("Saved to " + d.where.substringBefore(" ·").substringBefore(" ›"), style = KType.title.copy(fontSize = 28.sp), color = K.ink)
            Text(d.where, style = KType.body, color = K.text2)
            VGap(16.dp)
            KCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(K.downBg), contentAlignment = Alignment.Center) {
                        Icon(L.TableChart, null, tint = K.downFg, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(d.name, style = KType.row, color = K.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text((if (d.size > 0) "${(d.size + 1023) / 1024} KB · " else "") + (if (d.sheets > 1) "${d.sheets} sheets · " else "") + "just now", style = KType.meta, color = K.text3)
                    }
                }
                VGap(12.dp)
                listOf(Triple(K.credit, "Transactions", "${d.rows} rows")).plus(if (d.sheets > 1) listOf(Triple(K.accent, "Summary", "by month and category"), Triple(K.text2, "Categories", d.cats), Triple(K.text2, "Rules", "${d.rules} rules"), Triple(K.text2, "Budgets", "${d.budgets} budgets")) else emptyList()).forEach { (c, a, b) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(c)); Spacer(Modifier.width(10.dp)); Text(a, style = KType.body.copy(fontSize = 14.sp), color = K.ink, modifier = Modifier.weight(1f)); Text(b, style = KType.body.copy(fontSize = 14.sp), color = K.text2) }
                }
            }
            if (d.restorable) {
                VGap(12.dp)
                Text("Because Make it restorable was on, you can import this file into Kharcha on any phone and get these spends back, categories and rules included.",
                    style = KType.meta.copy(fontSize = 13.sp, lineHeight = 18.sp), color = K.downFg,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(K.downBg).padding(14.dp))
            }
        }
        Column(Modifier.padding(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (d.uri != null) PillButton(if (d.name.endsWith(".xlsx")) "Open in Sheets" else "Open", onOpen, Modifier.weight(1f), style = app.expenseslog.ui.kit.PillStyle.OUTLINE, height = 54.dp)
                if (d.uri != null) PillButton("Share", onShare, Modifier.weight(1f), style = app.expenseslog.ui.kit.PillStyle.OUTLINE, height = 54.dp)
            }
            VGap(10.dp)
            PillButton("Done", onDone, Modifier.fillMaxWidth(), height = 54.dp)
        }
    }
}

@Composable
private fun RadioOption(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.Top) {
        app.expenseslog.ui.kit.RadioDot(on)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = KType.rowMedium, color = K.ink)
            Text(sub, style = KType.meta.copy(fontSize = 13.sp), color = K.text3)
        }
    }
}

/** 12.5 The report as it was saved, page by page. */
@Composable
private fun PdfPreview(d: ExportDone, onShare: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    var pages by remember { mutableStateOf<List<android.graphics.Bitmap>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(d.uri) {
        pages = withContext(Dispatchers.IO) { runCatching {
            context.contentResolver.openFileDescriptor(d.uri!!, "r")!!.use { fd -> android.graphics.pdf.PdfRenderer(fd).use { r -> (0 until r.pageCount).map { i -> r.openPage(i).use { p ->
                val b = android.graphics.Bitmap.createBitmap(p.width * 2, p.height * 2, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(android.graphics.Color.WHITE)
                p.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); b } } } }
        }.getOrDefault(emptyList()) }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF3A3531)).statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text(d.name, style = KType.body.copy(fontSize = 14.sp), color = Color.White, modifier = Modifier.weight(1f), maxLines = 1); Text("${pages.size} page" + if (pages.size == 1) "" else "s", style = KType.body.copy(fontSize = 14.sp), color = Color(0xFFCFC8C0)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            pages.forEach { androidx.compose.foundation.Image(it.asImageBitmap(), "Report page", Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))) }
        }
        VGap(14.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { PillButton("Done", onDone, Modifier.weight(1f), style = PillStyle.LIGHT, height = 54.dp); PillButton("Share", onShare, Modifier.weight(1f), height = 54.dp) }
    }
}

private fun vmRuleCount(context: android.content.Context): Int = runCatching { kotlinx.coroutines.runBlocking(Dispatchers.IO) { context.app.database.rules().all().size } }.getOrDefault(0)

/** 2.9 Keep a backup?, then the account picker and passphrase (2.9b, 2.9c). */
@Composable
fun OnbBackupScreen(onDone: () -> Unit) {
    val context = LocalContext.current; val app = context.app; val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf<String?>(null) }
    val auth = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        token = runCatching { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(res.data).accessToken }.getOrNull()
        if (token != null) sheet = true else AppToast.show("Google Drive wasn't allowed.", long = true)
    }
    val I = L2I
    OnbStep(I.cloud, "Keep a backup?", "If you change or lose this phone, a backup brings your spends back.",
        "Back up to Google Drive" to {
            scope.launch {
                val a = runCatching { DriveBackup.authorize(context) }.getOrElse { AppToast.show("Google sign-in isn't available on this phone.", long = true); return@launch }
                token = a.accessToken
                if (token != null) sheet = true else a.pendingIntent?.let { auth.launch(androidx.activity.result.IntentSenderRequest.Builder(it.intentSender).build()) }
            }
        }, "Not now" to onDone) {
        OnbCard {
            FactRow(I.cloud, "Every night, on Wi‑Fi", "To a hidden folder in your own Google Drive.", top = false)
            FactRow(I.key, "Locked with your passphrase", "You set it next. Google can’t read it, and neither can we.")
            FactRow(I.swap, "Change it anytime", "Turn backup on or off later in Settings.")
        }
    }
    if (sheet) NewPasswordSheet(drive = true, onClose = { sheet = false }) { pw ->
        sheet = false
        DriveBackup.Passphrase.set(context, pw); app.prefs.driveBackup = true; DriveBackup.schedule(context, app.prefs.driveWifiOnly)
        token?.let { t -> scope.launch { runCatching { DriveBackup.upload(context, t, pw) }; pw.fill(' ') } }
        onDone()
    }
}

/** 3.3 Welcome back: find the Drive backup and open it with the passphrase. */
@Composable
fun OnbRestoreScreen(onBack: () -> Unit, onRestored: () -> Unit) {
    val context = LocalContext.current; val app = context.app; val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf("looking") }
    var pw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var remote by remember { mutableStateOf<DriveBackup.Remote?>(null) }
    suspend fun look(t: String) { token = t; remote = runCatching { DriveBackup.latest(t) }.getOrNull(); state = if (remote != null) "found" else "none" }
    val auth = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val t = runCatching { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(res.data).accessToken }.getOrNull()
        if (t != null) scope.launch { look(t) } else state = "none"
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val a = runCatching { DriveBackup.authorize(context) }.getOrNull()
        when { a == null -> state = "none"; a.accessToken != null -> look(a.accessToken!!); a.pendingIntent != null -> auth.launch(androidx.activity.result.IntentSenderRequest.Builder(a.pendingIntent!!.intentSender).build()); else -> state = "none" }
    }
    androidx.activity.compose.BackHandler(onBack = onBack)
    val X = L2
    androidx.compose.runtime.CompositionLocalProvider(LocalOnbProgress provides null, LocalOnbBack provides onBack) {
    OnbStep(L2I.drive, "Welcome back", when (state) { "found" -> "We found a Kharcha backup in your Google Drive. Type its passphrase to bring everything back."; "none" -> "We couldn’t find a Kharcha backup in your Google Drive."; else -> "Looking in your Google Drive…" },
        (if (state == "found") (if (busy) "Restoring…" else "Restore") else "Start fresh") to {
            if (state != "found") onBack() else {
            busy = true; error = null
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching {
                    val remote = DriveBackup.latest(token!!)!!
                    val file = DriveBackup.download(context, token!!, remote)
                    val snap = file.inputStream().use { Backup.open(it, pw.toCharArray()) }
                    Backup.restore(app.database, snap, true)
                    val p = snap.prefs
                    if (p.has("historyStartMillis")) app.prefs.historyStartMillis = p.getLong("historyStartMillis")
                    if (p.has("askMode")) app.prefs.askMode = p.getString("askMode")
                    if (p.has("autoSaveAfter")) app.prefs.autoSaveAfter = p.getInt("autoSaveAfter")
                } }
                busy = false
                r.onSuccess { onRestored() }.onFailure { error = if (it is Backup.WrongPassword) "Wrong passphrase. Try again." else "Couldn’t restore this backup." }
            } }
        }, if (state == "found") ("Start fresh instead" to onBack) else null, primaryEnabled = state != "found" || (pw.isNotEmpty() && !busy)) {
        if (state == "found") {
            remote?.let { r -> OnbCard(padding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp)) {
                    T("Backup from", 12, 400, X.t2)
                    T(runCatching { java.time.Instant.parse(r.modified).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("d MMM, h:mm a", java.util.Locale.ENGLISH)) }.getOrDefault(r.modified), 16, 600, X.ink)
                }
            } }
            VGap(18.dp)
            PasswordField("Backup passphrase", pw, { pw = it; error = null }, hint = error, error = error != null)
            VGap(12.dp)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(X.near.bg).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(androidx.compose.ui.text.buildAnnotatedString { withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = X.ink)) { append("Forgot the passphrase? ") }; append("Then this backup can’t be opened. Nobody else holds the key. You can start fresh instead.") },
                    style = KType.meta.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = X.near.t2)
            }
        }
    }
    }
}


