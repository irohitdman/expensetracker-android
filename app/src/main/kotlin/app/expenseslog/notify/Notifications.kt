package app.expenseslog.notify

import kotlinx.coroutines.flow.first
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.expenseslog.MainActivity
import app.expenseslog.R
import app.expenseslog.app
import app.expenseslog.data.LedgerRepository
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnStatus
import app.expenseslog.ui.Catalog
import app.expenseslog.ui.Money
import kotlinx.coroutines.launch

/**
 * Flow 4 (approved 2026-10-30): every detected spend becomes a notification with
 * Approve · Not a spend · Change. Approve and Not a spend run in the background; Change
 * opens the category sheet. Swiping away is not a decision: the spend waits in To check.
 */
object Notifications {
    const val CH_CHECK = "spends_to_check"
    const val CH_SAVED = "saved_for_you"
    private const val GROUP = "kharcha_spends"
    private const val SUMMARY_ID = 1
    const val REMINDER_ID = 2

    const val EXTRA_TXN_ID = "txn_id"
    const val EXTRA_PICK = "pick"
    const val EXTRA_TO_CHECK = "to_check"
    const val EXTRA_CAT = "cat"
    const val EXTRA_SUB = "sub"

    const val ACTION_APPROVE = "app.kharcha.APPROVE"
    const val ACTION_NOT_SPEND = "app.kharcha.NOT_SPEND"
    const val ACTION_UNDO = "app.kharcha.UNDO"
    const val ACTION_GUESS = "app.kharcha.GUESS"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("transactions") // v0.1 – v0.4 channel
        nm.createNotificationChannel(NotificationChannel(CH_CHECK, "Spends to check", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Each spend Kharcha finds in a bank SMS, so you can approve it in one tap"
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        })
        nm.createNotificationChannel(NotificationChannel(CH_SAVED, "Saved for you", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Quiet confirmations with Undo, and spends saved on their own"
            setShowBadge(false)
        })
    }

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun nid(txnId: Long) = 1000 + txnId.toInt()

    private fun openApp(context: Context, req: Int, extras: Intent.() -> Unit): PendingIntent = PendingIntent.getActivity(
        context, req,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).apply(extras),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun broadcast(context: Context, req: Int, action: String, txnId: Long, extras: Intent.() -> Unit = {}): PendingIntent =
        PendingIntent.getBroadcast(
            context, req,
            Intent(context, NotificationActionReceiver::class.java).setAction(action).putExtra(EXTRA_TXN_ID, txnId).apply(extras),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Background actions never run from a locked phone (Android 12+). */
    private fun action(label: String, intent: PendingIntent) =
        NotificationCompat.Action.Builder(0, label, intent).setAuthenticationRequired(true).build()

    private fun base(context: Context, channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(0xFF161412.toInt())
        .setGroup(GROUP)

    /** "₹250 at Zomato" + "Food · Ordering in", with the actions that fit what we know. */
    suspend fun showSpend(context: Context, txn: TransactionEntity) {
        if (!allowed(context)) return
        val id = nid(txn.id)
        val who = txn.counterparty ?: "unknown payee"
        val title = Money.format(txn.amountPaise) + (if (txn.isCredit) " from " else " at ") + who
        val known = txn.categoryKey != "uncategorized"
        val text = when {
            !known -> "No category yet. Best guesses:"
            txn.subcategoryKey == null -> Catalog.categoryName(txn.categoryKey) + " · which kind?"
            else -> Catalog.categoryName(txn.categoryKey) + " · " + Catalog.subName(txn.subcategoryKey)
        }
        val change = openApp(context, id) { putExtra(EXTRA_TXN_ID, txn.id); putExtra(EXTRA_PICK, true) }
        // Expanded in the shade (5.3): category, then account · mode · time, then what Approve does.
        val acct = txn.instrumentId?.let { context.app.database.instruments().get(it) }
            ?.let { it.nickname ?: (app.expenseslog.ui.KharchaViewModel.shortBank(it.bank) + " ••" + it.last4) }
        val how = listOfNotNull(acct, app.expenseslog.data.PaymentModes.of(txn).name.takeIf { txn.source == app.expenseslog.data.TxnSource.SMS },
            app.expenseslog.ui.Dates.time(txn.occurredAt)).joinToString(" · ")
        val acctShort = acct?.let { " · $it" } ?: ""
        val big = text + "\n" + how + "\n" + if (known) "Approve to add it to today’s spend." else "Pick a category to add it to today’s spend."
        // Lock screen (5.2): no amount and no buttons until unlocked.
        val public = base(context, CH_CHECK)
            .setContentTitle("1 spend to check")
            .setContentText("Contents hidden")
            .build()
        val b = base(context, CH_CHECK)
            .setContentTitle(title)
            .setContentText(if (known) text + acctShort else text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(change)
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis()).setShowWhen(true)
        if (known) {
            // 5.1: Change and Not a spend first, Approve last (the ink button on the board).
            b.addAction(action("Change", change)) // 3.4: short labels, so none is cut off
            b.addAction(action("Not a spend", broadcast(context, id * 10 + 2, ACTION_NOT_SPEND, txn.id)))
            if (txn.subcategoryKey != null) b.addAction(action("Approve", broadcast(context, id * 10 + 1, ACTION_APPROVE, txn.id)))
        } else {
            // No category: the two best guesses as one-tap answers, then More…
            txn.suggestions.split(',').filter { it.isNotBlank() }.take(2).forEachIndexed { i, sub ->
                // 3.4: "Auto · Transport" when it fits on a button, else just "Auto".
                val short = Catalog.subName(sub) ?: sub
                val label = (short + " · " + Catalog.categoryName(Catalog.categoryOfSub(sub))).let { if (it.length <= 18) it else short }
                b.addAction(action(label, broadcast(context, id * 10 + 3 + i, ACTION_GUESS, txn.id) {
                    putExtra(EXTRA_CAT, Catalog.categoryOfSub(sub)); putExtra(EXTRA_SUB, sub)
                }))
            }
            b.addAction(action("More…", change))
        }
        NotificationManagerCompat.from(context).notify(id, b.build())
    }

    /** "Saved ₹250 at Zomato · Undo", quiet, gone after about 5 seconds. */
    fun showDone(context: Context, txn: TransactionEntity, headline: String, todayPaise: Long? = null) {
        if (!allowed(context)) return
        val id = nid(txn.id)
        val n = base(context, CH_SAVED)
            .setContentTitle(headline + " " + Money.format(txn.amountPaise) + (txn.counterparty?.let { " at $it" } ?: ""))
            // As on the board: the running total for today, not the category (0.10.1).
            .setContentText(todayPaise?.let { "Today so far: " + Money.whole(it) } ?: Catalog.label(txn.categoryKey, txn.subcategoryKey))
            .setTimeoutAfter(5_000)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .addAction(action("Undo", broadcast(context, id * 10 + 5, ACTION_UNDO, txn.id)))
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }

    /** Spend saved on its own ("Ask only when unsure"): silent, with Change and Not a spend. */
    fun showAutoSaved(context: Context, txn: TransactionEntity) {
        if (!allowed(context)) return
        val id = nid(txn.id)
        val n = base(context, CH_SAVED)
            .setContentTitle("Auto-saved " + Money.format(txn.amountPaise) + (txn.counterparty?.let { " at $it" } ?: ""))
            .setContentText(Catalog.label(txn.categoryKey, txn.subcategoryKey))
            .setAutoCancel(true)
            .setContentIntent(openApp(context, id) { putExtra(EXTRA_TXN_ID, txn.id); putExtra(EXTRA_PICK, true) })
            .addAction(action("Change", openApp(context, id + 7) { putExtra(EXTRA_TXN_ID, txn.id); putExtra(EXTRA_PICK, true) }))
            .addAction(action("Not a spend", broadcast(context, id * 10 + 2, ACTION_NOT_SPEND, txn.id)))
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }

    /** Group summary: "3 spends to check · ₹1,789". */
    fun updateSummary(context: Context, pending: List<TransactionEntity>) {
        if (!allowed(context)) return
        val nm = NotificationManagerCompat.from(context)
        if (pending.size < 2) { nm.cancel(SUMMARY_ID); return }
        val total = pending.filter { !it.isCredit }.sumOf { it.amountPaise }
        val n = base(context, CH_CHECK)
            .setContentTitle("${pending.size} spends to check · ${Money.format(total)}")
            .setContentText(pending.take(3).joinToString(", ") { it.counterparty ?: Money.format(it.amountPaise) })
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openApp(context, SUMMARY_ID) { putExtra(EXTRA_TO_CHECK, true) })
            .setAutoCancel(true)
            .build()
        nm.notify(SUMMARY_ID, n)
    }

    /** The 9 PM reminder, only when something is left to check. */
    fun showReminder(context: Context, pending: List<TransactionEntity>) {
        if (!allowed(context) || pending.isEmpty()) return
        val total = pending.filter { !it.isCredit }.sumOf { it.amountPaise }
        val n = NotificationCompat.Builder(context, CH_CHECK)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF161412.toInt())
            .setContentTitle("${pending.size} spend" + (if (pending.size == 1) "" else "s") + " to check · " + Money.format(total))
            .setContentText("Approve them in a minute so today's total is right.")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openApp(context, REMINDER_ID) { putExtra(EXTRA_TO_CHECK, true) })
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(REMINDER_ID, n)
    }

    /** Manual-only mode: the 9 PM nudge, opening Add. */
    fun showAddReminder(context: Context) {
        if (!allowed(context)) return
        val n = NotificationCompat.Builder(context, CH_SAVED)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF161412.toInt())
            .setContentTitle("Anything to add for today?")
            .setContentText("Tap to add a spend. It takes about five seconds.")
            .setContentIntent(openApp(context, REMINDER_ID + 1) { putExtra(EXTRA_ADD, true) })
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(REMINDER_ID + 1, n)
    }

    const val EXTRA_ADD = "open_add"

    fun cancel(context: Context, txnId: Long) = NotificationManagerCompat.from(context).cancel(nid(txnId))
}

private suspend fun todaySoFar(dao: app.expenseslog.data.TransactionDao): Long {
    val today = java.time.LocalDate.now()
    return dao.observeSince(app.expenseslog.ui.Dates.millis(today)).first().filter { app.expenseslog.ui.Ledger.isSpend(it) && app.expenseslog.ui.Ledger.day(it) == today }.sumOf { it.amountPaise }
}

/** Approve, Not a spend, a guessed category, and Undo, handled without opening the app. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Notifications.EXTRA_TXN_ID, -1)
        if (id < 0) return
        val app = context.app
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repo = app.repository
                val dao = app.database.transactions()
                val t = dao.get(id) ?: return@launch
                when (intent.action) {
                    Notifications.ACTION_APPROVE -> {
                        repo.approve(id, t.categoryKey, t.subcategoryKey, remember = false)
                        dao.get(id)?.let { Notifications.showDone(context, it, "Saved", todaySoFar(dao)) }
                    }
                    Notifications.ACTION_GUESS -> {
                        val cat = intent.getStringExtra(Notifications.EXTRA_CAT) ?: return@launch
                        repo.approve(id, cat, intent.getStringExtra(Notifications.EXTRA_SUB), remember = true)
                        dao.get(id)?.let { Notifications.showDone(context, it, "Saved", todaySoFar(dao)) }
                    }
                    Notifications.ACTION_NOT_SPEND -> {
                        repo.markNotSpending(id, LedgerRepository.NotSpending.NOT_EXPENSE, remember = false)
                        dao.get(id)?.let { Notifications.showDone(context, it, "Not counted:") }
                    }
                    Notifications.ACTION_UNDO -> {
                        repo.undo(id)
                        dao.get(id)?.let { Notifications.showSpend(context, it) }
                    }
                }
                Notifications.updateSummary(context, app.database.transactions().pendingNow())
            } finally {
                pending.finish()
            }
        }
    }
}
