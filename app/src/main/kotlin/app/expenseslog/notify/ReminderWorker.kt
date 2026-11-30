package app.expenseslog.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.expenseslog.app
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** One reminder at 9 PM if anything is left to check; schedules the next one. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext.app
        if (app.prefs.manualMode) { if (app.prefs.dailyReminder) Notifications.showAddReminder(applicationContext) }
        else if (app.prefs.eveningReminder) Notifications.showReminder(applicationContext, app.database.transactions().pendingNow())
        // Flow 5: on the 1st, a nudge to back up if the last backup is older than 25 days.
        val last = app.prefs.lastBackupMillis
        if (app.prefs.backupReminder && java.time.LocalDate.now().dayOfMonth == 1 &&
            System.currentTimeMillis() - last > 25L * 24 * 60 * 60 * 1000) {
            BudgetAlerts.showBackupReminder(applicationContext, last)
        }
        schedule(applicationContext, replace = true)
        return Result.success()
    }

    companion object {
        private const val NAME = "evening-reminder"

        fun schedule(context: Context, replace: Boolean = false) {
            val now = LocalDateTime.now()
            val m = (context.applicationContext as app.expenseslog.ExpensesApp).prefs.reminderMinutes
            var next = now.toLocalDate().atTime(LocalTime.of(m / 60, m % 60))
            if (!next.isAfter(now.plusMinutes(1))) next = next.plusDays(1)
            val delay = Duration.between(now, next).toMillis()
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME,
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build(),
            )
        }
    }
}
