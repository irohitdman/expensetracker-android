package app.expenseslog.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import app.expenseslog.app
import app.expenseslog.data.IngestOutcome
import app.expenseslog.data.TxnStatus
import app.expenseslog.notify.Notifications
import kotlinx.coroutines.launch

/** Real-time listener: every incoming SMS is parsed; only transactions are kept. */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        // A long SMS arrives in parts; join them per sender.
        val messages = parts.filterNotNull().groupBy { it.originatingAddress.orEmpty() }.map { (sender, list) ->
            Triple(sender, list.joinToString("") { it.messageBody.orEmpty() }, list.first().timestampMillis)
        }

        val pending = goAsync()
        val app = context.app
        app.appScope.launch {
            try {
                for ((sender, body, timestamp) in messages) {
                    val outcome = app.repository.ingestSms(sender, body, timestamp)
                    if (outcome is IngestOutcome.Created) {
                        val t = outcome.txn
                        when (t.status) {
                            TxnStatus.PENDING -> Notifications.showSpend(context, t)
                            TxnStatus.CONFIRMED -> Notifications.showAutoSaved(context, t)
                            else -> {}
                        }
                    }
                }
                Notifications.updateSummary(context, app.database.transactions().pendingNow())
            } finally {
                pending.finish()
            }
        }
    }
}
