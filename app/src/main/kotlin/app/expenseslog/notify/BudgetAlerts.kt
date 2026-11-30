package app.expenseslog.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.expenseslog.MainActivity
import app.expenseslog.R
import app.expenseslog.data.BudgetEntity
import app.expenseslog.data.BudgetStatus
import app.expenseslog.data.Budgets
import app.expenseslog.data.TransactionEntity
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Money
import java.time.LocalDate
import java.time.YearMonth

/**
 * Flow 5: one alert per budget at 80%, one when it goes over, each at most once a month.
 * Runs whenever spends or budgets change (see ExpensesApp). Also the monthly backup reminder.
 */
object BudgetAlerts {
    const val CH_BUDGET = "budget_alerts"
    const val EXTRA_BUDGETS = "open_budgets"
    const val EXTRA_BACKUP = "open_backup"
    private const val BACKUP_REMINDER_ID = 3
    private const val PREFS = "budget_alerts"
    private const val SENT = "sent"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CH_BUDGET, "Budget alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When a budget reaches 80% and when it goes over"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }
        )
    }

    /** Sends whatever is newly due for the current month and remembers it. */
    fun check(context: Context, budgets: List<BudgetEntity>, txns: List<TransactionEntity>, today: LocalDate = LocalDate.now()) {
        if (budgets.isEmpty()) return
        val ym = YearMonth.from(today)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sent = prefs.getStringSet(SENT, emptySet())!!.filter { it.startsWith("$ym:") }.toMutableSet()
        val before = sent.size
        for (s in Budgets.statuses(budgets, txns, ym)) {
            val overKey = "$ym:${s.key}:over"
            val warnKey = "$ym:${s.key}:80"
            when {
                s.over && overKey !in sent -> {
                    if (s.budget.alertOver) notify(context, s, ym, today, over = true)
                    sent += overKey; sent += warnKey
                }
                s.percent >= s.budget.warnPercent && !s.over && warnKey !in sent -> {
                    if (s.budget.warnAt80) notify(context, s, ym, today, over = false)
                    sent += warnKey
                }
            }
        }
        // Only this month's keys are kept, so the set never grows.
        if (sent.size != before || prefs.getStringSet(SENT, emptySet())!!.any { !it.startsWith("$ym:") }) {
            prefs.edit().putStringSet(SENT, sent).apply()
        }
    }

    /**
     * A budget was set or changed while looking at it: lines it is already past count as seen,
     * so only lines crossed from now on notify.
     */
    fun rebase(context: Context, status: BudgetStatus, today: LocalDate = LocalDate.now()) {
        val ym = YearMonth.from(today)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val kept = prefs.getStringSet(SENT, emptySet())!!.filter { it.split(':').getOrNull(1) != status.key }.toMutableSet()
        if (status.percent >= status.budget.warnPercent) kept += "$ym:${status.key}:80"
        if (status.over) kept += "$ym:${status.key}:over"
        prefs.edit().putStringSet(SENT, kept).commit()
    }

    private fun notify(context: Context, s: BudgetStatus, ym: YearMonth, today: LocalDate, over: Boolean) {
        if (!Notifications.allowed(context)) return
        val name = if (s.isOverall) ym.month.name.lowercase().replaceFirstChar { it.uppercase() } + " budget" else Catalog.categoryName(s.key) + " budget"
        val daysLeft = ym.lengthOfMonth() - today.dayOfMonth
        // Version C (approved 9.5): lead with what's left or how much over, not the percentage.
        val title = name + " · " + if (over) Money.whole(-s.leftPaise) + " over" else Money.whole(s.leftPaise) + " left"
        val text = buildString {
            if (over) append(Money.whole(s.spentPaise) + " of " + Money.whole(s.budget.amountPaise) + (if (daysLeft > 0) " · $daysLeft day" + (if (daysLeft == 1) "" else "s") + " to go" else ""))
            else if (daysLeft > 0) append(Money.whole(s.leftPaise / daysLeft) + " a day for the next $daysLeft day" + (if (daysLeft == 1) "" else "s") + " · " + Money.whole(s.spentPaise) + " of " + Money.whole(s.budget.amountPaise))
            else append(Money.whole(s.spentPaise) + " of " + Money.whole(s.budget.amountPaise))
        }
        val id = 5000 + (s.key.hashCode() and 0xFFF)
        val n = NotificationCompat.Builder(context, CH_BUDGET)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(if (over) 0xFFC0362C.toInt() else 0xFFF26419.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CH_BUDGET).setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Kharcha · " + name).setContentText("Unlock to see it").build()
            )
            .setContentIntent(open(context, id, EXTRA_BUDGETS))
            .addAction(0, "See " + (if (s.isOverall) "budget" else Catalog.categoryName(s.key)), open(context, id + 1, EXTRA_BUDGETS))
            .addAction(0, "Change budget", open(context, id + 2, EXTRA_BUDGETS))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }

    /** On the 1st, if backups are on and the last one is older than 25 days (or there is none). */
    fun showBackupReminder(context: Context, lastBackupMillis: Long) {
        if (!Notifications.allowed(context)) return
        val text = if (lastBackupMillis == 0L) "You haven't made a backup yet. It takes a few seconds."
        else "Your last backup is from " + app.expenseslog.ui.Dates.dayMonth(app.expenseslog.ui.Dates.date(lastBackupMillis)) + "."
        val n = NotificationCompat.Builder(context, CH_BUDGET)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF161412.toInt())
            .setContentTitle("Time to back up Kharcha")
            .setContentText(text)
            .setContentIntent(open(context, BACKUP_REMINDER_ID, EXTRA_BACKUP))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(BACKUP_REMINDER_ID, n)
    }

    private fun open(context: Context, req: Int, extra: String): PendingIntent = PendingIntent.getActivity(
        context, req,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(extra, true),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
