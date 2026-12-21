package app.expenseslog

import app.expenseslog.notify.BudgetAlerts
import android.app.Application
import android.content.Context
import app.expenseslog.data.AppDatabase
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.LedgerRepository
import app.expenseslog.notify.Notifications
import app.expenseslog.notify.ReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import app.expenseslog.ui.Catalog

/**
 * Manual dependency container. The app is small enough that Hilt would add build time
 * and moving parts without paying for itself; swap in Hilt if the graph grows.
 */
class ExpensesApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.open(this) }
    val repository: LedgerRepository by lazy { LedgerRepository(database) }
    val prefs: AppPrefs by lazy { AppPrefs(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        BudgetAlerts.createChannel(this)
        repository.autoSaveAfter = { if (prefs.askMode == "UNSURE") prefs.autoSaveAfter else null }
        ReminderWorker.schedule(this)
        // Category names and colours for every screen and notification.
        appScope.launch {
            repository.seedCategoriesIfEmpty()
            repository.renameRefundOnce()
            database.categories().observeAll().collect { Catalog.all = it }
        }
        // The user's own payment modes, for labels in notifications and lists.
        appScope.launch {
            database.paymentModes().observeAll().collect { list ->
                PaymentModes.custom = list.map { PaymentModes.Mode(it.key, it.name, it.icon, builtIn = false) }
            }
        }
        Tracking.applyReceiver(this)
        // Budget alerts follow every change to spends or budgets (this month and last).
        appScope.launch {
            val since = java.time.LocalDate.now().minusMonths(1).withDayOfMonth(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            kotlinx.coroutines.flow.combine(database.budgets().observeAll(), database.transactions().observeSince(since)) { b, t -> b to t }
                .collect { (b, t) -> BudgetAlerts.check(this@ExpensesApp, b, t) }
        }
    }
}

val Context.app: ExpensesApp get() = applicationContext as ExpensesApp

/** Manual-only mode and "Delete all my data". */
object Tracking {
    /** The SMS receiver is switched off as a component in manual mode, so no SMS reaches Kharcha at all. */
    fun applyReceiver(context: Context) {
        val on = !context.app.prefs.manualMode
        context.packageManager.setComponentEnabledSetting(
            android.content.ComponentName(context, app.expenseslog.sms.SmsReceiver::class.java),
            if (on) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            android.content.pm.PackageManager.DONT_KILL_APP,
        )
    }

    fun setManual(context: Context, manual: Boolean) {
        val prefs = context.app.prefs
        prefs.trackingMode = if (manual) "manual" else "sms"
        if (manual && prefs.manualSince == 0L) prefs.manualSince = System.currentTimeMillis()
        if (!manual) prefs.manualSince = 0L
        applyReceiver(context)
    }

    /** Wipes every spend, rule, budget, category change and setting, then restarts the app at Welcome. */
    suspend fun deleteAll(context: Context) {
        val app = context.app
        kotlinx.coroutines.withContext(Dispatchers.IO) { app.database.clearAllTables() }
        androidx.work.WorkManager.getInstance(context).cancelAllWork()
        androidx.core.app.NotificationManagerCompat.from(context).cancelAll()
        app.prefs.clearAll()
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(launch)
        Runtime.getRuntime().exit(0)
    }
}

/** Small non-financial settings. Transaction data lives only in the encrypted database. */
class AppPrefs(context: Context) {
    init {
        // Someone upgrading from v0.1/v0.2 has already seen the old onboarding.
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (!p.contains("v3_seen")) {
            p.edit().putBoolean("v3_seen", true)
                .apply { if (p.getBoolean("backfill_done", false)) putBoolean("onboarding_done", true) }
                .apply()
        }
    }

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Epoch millis of the start of the imported SMS history, once backfill has finished. */
    var historyStartMillis: Long
        get() = prefs.getLong("history_start", 0L)
        set(value) { prefs.edit().putLong("history_start", value).apply() }

    var backfillMonths: Int
        get() = prefs.getInt("backfill_months", 6)
        set(value) { prefs.edit().putInt("backfill_months", value).apply() }

    var backfillDone: Boolean
        get() = prefs.getBoolean("backfill_done", false)
        set(value) { prefs.edit().putBoolean("backfill_done", value).apply() }

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) { prefs.edit().putBoolean("onboarding_done", value).apply() }

    /** "sms" (default) or "manual" (manual-only mode: no SMS access, receiver off, no To check). */
    var trackingMode: String
        get() = prefs.getString("tracking_mode", "sms") ?: "sms"
        set(value) { prefs.edit().putString("tracking_mode", value).apply() }
    val manualMode: Boolean get() = trackingMode == "manual"

    /** Manual mode: "Anything to add for today?" at 9 PM. */
    /** Minutes after midnight for the daily reminder (10.2c). */
    var reminderMinutes: Int
        get() = prefs.getInt("reminder_minutes", 21 * 60)
        set(value) { prefs.edit().putInt("reminder_minutes", value).apply() }

    var dailyReminder: Boolean
        get() = prefs.getBoolean("daily_reminder", true)
        set(value) { prefs.edit().putBoolean("daily_reminder", value).apply() }

    /** When manual mode started, for the "Tired of typing?" tip after 7 days; and whether it was dismissed. */
    var manualSince: Long
        get() = prefs.getLong("manual_since", 0L)
        set(value) { prefs.edit().putLong("manual_since", value).apply() }
    var typingTipDismissed: Boolean
        get() = prefs.getBoolean("typing_tip_dismissed", false)
        set(value) { prefs.edit().putBoolean("typing_tip_dismissed", value).apply() }

    /** Google Drive backup (off by default) and its Wi-Fi-only switch. */
    var driveBackup: Boolean
        get() = prefs.getBoolean("drive_backup", false)
        set(value) { prefs.edit().putBoolean("drive_backup", value).apply() }
    var driveWifiOnly: Boolean
        get() = prefs.getBoolean("drive_wifi_only", true)
        set(value) { prefs.edit().putBoolean("drive_wifi_only", value).apply() }

    /** The last import's window (createdAt), so Settings › Import can undo it. */
    var lastImportFrom: Long
        get() = prefs.getLong("last_import_from", 0L)
        set(value) { prefs.edit().putLong("last_import_from", value).apply() }
    var lastImportTo: Long
        get() = prefs.getLong("last_import_to", 0L)
        set(value) { prefs.edit().putLong("last_import_to", value).apply() }

    /** Wipes every preference ("Delete all my data"). */
    fun clearAll() = prefs.edit().clear().commit()

    /** Settings › New spends: "ALL" (ask for every spend, default) or "UNSURE" (ask only when unsure). */
    var askMode: String
        get() = prefs.getString("ask_mode", "ALL") ?: "ALL"
        set(value) { prefs.edit().putString("ask_mode", value).apply() }

    /** "Save on its own after" N approvals of the same merchant in the same category (2, 3 or 5). */
    var autoSaveAfter: Int
        get() = prefs.getInt("auto_save_after", 3)
        set(value) { prefs.edit().putInt("auto_save_after", value).apply() }

    var eveningReminder: Boolean
        get() = prefs.getBoolean("evening_reminder", true)
        set(value) { prefs.edit().putBoolean("evening_reminder", value).apply() }
    /** F18: the To check swipe walkthrough shows once. */
    var toCheckWalkDone: Boolean
        get() = prefs.getBoolean("tocheck_walk_done", false)
        set(value) { prefs.edit().putBoolean("tocheck_walk_done", value).apply() }

    var notificationStepDone: Boolean
        get() = prefs.getBoolean("notification_step_done", false)
        set(value) { prefs.edit().putBoolean("notification_step_done", value).apply() }

    /** Backup and restore: when and where the last backup went, and the monthly reminder. */
    var lastBackupMillis: Long
        get() = prefs.getLong("last_backup", 0L)
        set(value) { prefs.edit().putLong("last_backup", value).apply() }

    var lastBackupWhere: String?
        get() = prefs.getString("last_backup_where", null)
        set(value) { prefs.edit().putString("last_backup_where", value).apply() }

    var lastBackupCounts: String?
        get() = prefs.getString("last_backup_counts", null)
        set(value) { prefs.edit().putString("last_backup_counts", value).apply() }

    var backupReminder: Boolean
        get() = prefs.getBoolean("backup_reminder", true)
        set(value) { prefs.edit().putBoolean("backup_reminder", value).apply() }

    var alertsEnabled: Boolean
        get() = prefs.getBoolean("alerts", true)
        set(value) { prefs.edit().putBoolean("alerts", value).apply() }

    /** NONE, FINGERPRINT (falls back to the PIN) or PIN. */
    var lockMode: String
        get() = prefs.getString("lock_mode", "NONE") ?: "NONE"
        set(value) { prefs.edit().putString("lock_mode", value).apply() }

    /** Salted SHA-256 of the 4-digit app PIN. */
    var pinHash: String?
        get() = prefs.getString("pin_hash", null)
        set(value) { prefs.edit().putString("pin_hash", value).apply() }

    /** 1.3c: wrong PINs in a row, and when the pause ends. Stored so restarting can't reset them. */
    var pinFails: Int
        get() = prefs.getInt("pin_fails", 0)
        set(value) { prefs.edit().putInt("pin_fails", value).commit() }
    var pinWaitUntil: Long
        get() = prefs.getLong("pin_wait_until", 0L)
        set(value) { prefs.edit().putLong("pin_wait_until", value).commit() }

    fun setPin(pin: String) { pinHash = hash(pin) }
    fun checkPin(pin: String) = pinHash != null && pinHash == hash(pin)

    private fun hash(pin: String): String {
        val salt = prefs.getString("pin_salt", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("pin_salt", it).apply() }
        val d = java.security.MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }
}
