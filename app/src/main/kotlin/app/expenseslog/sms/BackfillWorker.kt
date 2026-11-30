package app.expenseslog.sms

import android.content.Context
import android.provider.Telephony
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.expenseslog.app
import java.time.LocalDate
import java.time.ZoneId

/**
 * First-launch import: reads the SMS inbox for the last N months (default 6), oldest first,
 * through the same pipeline as live SMS. Safe to re-run: already-imported SMS are skipped.
 */
class BackfillWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext.app
        val months = app.prefs.backfillMonths
        val since = LocalDate.now().minusMonths(months.toLong()).withDayOfMonth(1)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val cursor = applicationContext.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(since.toString()),
            "${Telephony.Sms.DATE} ASC",
        ) ?: return Result.failure()

        cursor.use { c ->
            val total = c.count
            var done = 0
            val addr = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val body = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val date = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (c.moveToNext()) {
                val sender = c.getString(addr) ?: continue
                val text = c.getString(body) ?: continue
                app.repository.ingestSms(sender, text, c.getLong(date), fromImport = true)
                done++
                if (done % 25 == 0) setProgress(workDataOf(PROGRESS_DONE to done, PROGRESS_TOTAL to total, PROGRESS_AT to c.getLong(date)))
            }
        }
        app.prefs.historyStartMillis = since
        app.prefs.backfillDone = true
        return Result.success()
    }

    companion object {
        const val NAME = "sms-backfill"
        const val PROGRESS_DONE = "done"
        const val PROGRESS_TOTAL = "total"
        const val PROGRESS_AT = "at"

        fun enqueue(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<BackfillWorker>().build(),
            )
        }
    }
}
