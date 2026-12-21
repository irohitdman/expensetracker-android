package app.expenseslog.data

import androidx.room.withTransaction
import app.expenseslog.categorizer.CategorizationInput
import app.expenseslog.categorizer.Categorizer
import app.expenseslog.categorizer.CategoryKind
import app.expenseslog.categorizer.CategorySource
import app.expenseslog.categorizer.CategoryRule
import app.expenseslog.categorizer.DefaultCategories
import app.expenseslog.categorizer.RuleMatch
import app.expenseslog.categorizer.RuleSource
import app.expenseslog.sms.Direction
import app.expenseslog.sms.Senders
import app.expenseslog.sms.SmsParseResult
import app.expenseslog.sms.SmsParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

sealed interface IngestOutcome {
    data object Ignored : IngestOutcome
    data object Duplicate : IngestOutcome
    data class Unparsed(val rawSmsId: Long) : IngestOutcome
    data class Created(val txn: TransactionEntity) : IngestOutcome
}

enum class ApplyTo { ONLY_THIS, THIS_AND_FUTURE, ALL_PAST_AND_FUTURE }

/** Single entry point for writing transactions: SMS ingest, corrections, manual entries. */
class LedgerRepository(private val db: AppDatabase) {

    /**
     * "Ask only when unsure" (Settings › New spends): when set, a spend from a payee already
     * approved this many times in the same category is saved without asking. Null = ask for every spend.
     */
    var autoSaveAfter: () -> Int? = { null }

    private val txns = db.transactions()
    private val raw = db.rawSms()
    private val writeLock = Mutex()
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** Two SMS for the same payment (bank + UPI app, card + bank) arrive within minutes. */
    private val duplicateWindowMillis = 10 * 60 * 1000L

    /**
     * [fromImport] is true for the first 6-month backfill: those rows are taken as they are.
     * Live SMS wait for Approve / Reject unless one of the user's rules already covers them.
     */
    suspend fun ingestSms(sender: String, body: String, receivedAtMillis: Long, fromImport: Boolean = false): IngestOutcome = writeLock.withLock {
        val receivedAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(receivedAtMillis), zone)
        val result = SmsParser.parse(sender, body, receivedAt)
        if (result is SmsParseResult.Ignored) return IngestOutcome.Ignored

        db.withTransaction {
            val status = if (result is SmsParseResult.Unparsed) "UNPARSED" else "PARSED"
            val rawId = raw.insert(RawSmsEntity(sender = sender, body = body, bodyHash = body.hashCode(), receivedAt = receivedAtMillis, parseStatus = status))
            if (rawId == -1L) return@withTransaction IngestOutcome.Duplicate // already imported
            if (result is SmsParseResult.Unparsed) return@withTransaction IngestOutcome.Unparsed(rawId)

            val p = (result as SmsParseResult.Transaction).txn
            val occurredAt = p.occurredAt.atZone(zone).toInstant().toEpochMilli()
            val isCredit = p.direction == Direction.CREDIT

            val dup = p.reference?.let { txns.findByReference(it, p.amountPaise) }
                ?: txns.findNear(
                    p.amountPaise,
                    isCredit,
                    occurredAt - duplicateWindowMillis,
                    occurredAt + duplicateWindowMillis,
                )?.takeIf { existing ->
                    // Same amount minutes apart from a *different* sender is the second SMS for one
                    // payment. From the same sender it is two real payments (two teas).
                    val other = existing.rawSmsId?.let { raw.get(it) }
                    (p.reference == null || existing.reference == null) &&
                        other != null && Senders.headerId(other.sender) != Senders.headerId(sender)
                }
            if (dup != null) {
                raw.setStatus(rawId, "DUPLICATE")
                return@withTransaction IngestOutcome.Duplicate
            }

            val instrumentId = if (p.bank != null && p.last4 != null) {
                instrumentId(p.bank!!, p.instrumentType.name, p.last4!!)
            } else null

            val c = categorizer().categorize(CategorizationInput.from(p, body))
            val excludedByRule = c.categoryKey == EXCLUDED
            val threshold = autoSaveAfter()
            val key = payeeKey(p.vpa, p.counterparty)
            val trusted = threshold != null && key != null && c.subcategoryKey != null &&
                txns.countApproved(key, c.categoryKey, c.subcategoryKey) >= threshold
            val txnStatus = when {
                excludedByRule -> TxnStatus.IGNORED
                fromImport || trusted -> TxnStatus.CONFIRMED
                else -> TxnStatus.PENDING
            }
            val entity = TransactionEntity(
                amountPaise = p.amountPaise,
                isCredit = isCredit,
                type = typeFor(isCredit, if (excludedByRule) DefaultCategories.UNCATEGORIZED else c.categoryKey),
                occurredAt = occurredAt,
                instrumentId = instrumentId,
                counterparty = p.counterparty,
                vpa = p.vpa,
                payeeKey = payeeKey(p.vpa, p.counterparty),
                categoryKey = if (excludedByRule) DefaultCategories.UNCATEGORIZED else c.categoryKey,
                subcategoryKey = if (excludedByRule) null else c.subcategoryKey,
                categorySource = c.source.name,
                source = TxnSource.SMS,
                rawSmsId = rawId,
                reference = p.reference,
                channel = p.channel.name,
                note = null,
                status = txnStatus,
                suggestions = c.suggestions.joinToString(","),
            )
            IngestOutcome.Created(entity.copy(id = txns.insert(entity)))
        }
    }

    private suspend fun instrumentId(bank: String, type: String, last4: String): Long {
        db.instruments().find(bank, type, last4)?.let { return it.id }
        return db.instruments().insert(InstrumentEntity(bank = bank, type = type, last4 = last4))
    }

    private suspend fun categorizer(): Categorizer = Categorizer(
        db.rules().all().map {
            CategoryRule(RuleMatch.valueOf(it.match), it.pattern, it.categoryKey, it.subcategoryKey, RuleSource.USER)
        }
    )

    /** Category change from the picker, a suggestion chip or the notification. */
    suspend fun recategorize(id: Long, categoryKey: String, subcategoryKey: String?, applyTo: ApplyTo) = writeLock.withLock {
        db.withTransaction {
            val txn = txns.get(id) ?: return@withTransaction
            txns.update(txn.withCategory(categoryKey, subcategoryKey, "USER"))

            if (applyTo == ApplyTo.ONLY_THIS || txn.payeeKey == null) return@withTransaction
            val rule = if (txn.vpa != null) {
                CategoryRuleEntity(match = RuleMatch.VPA.name, pattern = txn.vpa, categoryKey = categoryKey, subcategoryKey = subcategoryKey)
            } else {
                CategoryRuleEntity(match = RuleMatch.NAME.name, pattern = txn.counterparty ?: return@withTransaction, categoryKey = categoryKey, subcategoryKey = subcategoryKey)
            }
            db.rules().upsert(rule)

            if (applyTo == ApplyTo.ALL_PAST_AND_FUTURE) {
                txns.forPayee(txn.payeeKey)
                    .filter { it.id != id && it.status != TxnStatus.IGNORED && it.isCredit == txn.isCredit }
                    .forEach { txns.update(it.withCategory(categoryKey, subcategoryKey, "USER_RULE")) }
            } else {
                // Rows still waiting for a decision from the same payee get the answer too.
                txns.forPayee(txn.payeeKey)
                    .filter { it.id != id && (it.status == TxnStatus.NEEDS_REVIEW || it.status == TxnStatus.PENDING) && it.isCredit == txn.isCredit }
                    .forEach { txns.update(it.withCategory(categoryKey, subcategoryKey, "USER_RULE")) }
            }
        }
    }

    private suspend fun saveRule(txn: TransactionEntity, categoryKey: String, subcategoryKey: String?) {
        val rule = when {
            txn.vpa != null -> CategoryRuleEntity(match = RuleMatch.VPA.name, pattern = txn.vpa, categoryKey = categoryKey, subcategoryKey = subcategoryKey)
            txn.counterparty != null -> CategoryRuleEntity(match = RuleMatch.NAME.name, pattern = txn.counterparty, categoryKey = categoryKey, subcategoryKey = subcategoryKey)
            else -> return
        }
        db.rules().upsert(rule)
    }

    /** Approve a detected spend, with the category the user settled on. */
    suspend fun approve(id: Long, categoryKey: String, subcategoryKey: String?, remember: Boolean) = writeLock.withLock {
        db.withTransaction {
            val txn = txns.get(id) ?: return@withTransaction
            val source = if (categoryKey == txn.categoryKey && subcategoryKey == txn.subcategoryKey) txn.categorySource else "USER"
            txns.update(txn.withCategory(categoryKey, subcategoryKey, source).copy(status = TxnStatus.CONFIRMED))
            if (remember) {
                saveRule(txn, categoryKey, subcategoryKey)
                // Other spends from the same payee still waiting get the same category (still to approve).
                txn.payeeKey?.let { key ->
                    txns.forPayee(key).filter { it.id != id && it.isCredit == txn.isCredit && (it.status == TxnStatus.PENDING || it.status == TxnStatus.NEEDS_REVIEW) }
                        .forEach { txns.update(it.withCategory(categoryKey, subcategoryKey, "USER_RULE")) }
                }
            }
        }
    }

    /** Undo from the "Saved" notification: back to waiting. */
    suspend fun undo(id: Long) = writeLock.withLock {
        val txn = txns.get(id) ?: return@withLock
        txns.update(txn.copy(status = TxnStatus.PENDING))
    }

    /** Reject: not a real spend (a duplicate, a failed payment the bank still texted about). */
    suspend fun reject(id: Long) = writeLock.withLock {
        val txn = txns.get(id) ?: return@withLock
        txns.update(txn.copy(status = TxnStatus.REJECTED))
    }

    enum class NotSpending { OWN_ACCOUNT, CARD_BILL, REFUND, NOT_EXPENSE }

    /** "This isn't spending": stays in Activity, counts in no total. */
    suspend fun markNotSpending(id: Long, kind: NotSpending, remember: Boolean) = writeLock.withLock {
        db.withTransaction {
            val txn = txns.get(id) ?: return@withTransaction
            val (cat, sub) = when (kind) {
                NotSpending.OWN_ACCOUNT -> "transfers" to "transfers.own_account"
                NotSpending.CARD_BILL -> "transfers" to "transfers.card_bill_payment"
                NotSpending.REFUND -> "income" to "income.refund"
                NotSpending.NOT_EXPENSE -> EXCLUDED to null
            }
            val updated = if (kind == NotSpending.NOT_EXPENSE) {
                txn.copy(status = TxnStatus.IGNORED)
            } else {
                txn.withCategory(cat, sub, "USER").copy(status = TxnStatus.CONFIRMED)
            }
            txns.update(updated)
            if (remember) saveRule(txn, cat, sub)
        }
    }

    data class SplitPart(val amountPaise: Long, val categoryKey: String, val subcategoryKey: String?)

    /** Replace one transaction by parts that add up to it. */
    suspend fun split(id: Long, parts: List<SplitPart>) = writeLock.withLock {
        db.withTransaction {
            val txn = txns.get(id) ?: return@withTransaction
            require(parts.sumOf { it.amountPaise } == txn.amountPaise) { "Parts must add up" }
            for (old in txns.parts(id)) txns.update(old.copy(status = TxnStatus.REJECTED))
            for (part in parts) {
                txns.insert(
                    txn.copy(
                        id = 0, amountPaise = part.amountPaise, categoryKey = part.categoryKey, subcategoryKey = part.subcategoryKey,
                        type = typeFor(txn.isCredit, part.categoryKey), categorySource = "USER", status = TxnStatus.CONFIRMED,
                        linkedTransactionId = id, rawSmsId = null, reference = null, createdAt = System.currentTimeMillis(),
                    )
                )
            }
            txns.update(txn.copy(status = TxnStatus.SPLIT))
        }
    }

    // Categories -------------------------------------------------------------------------

    /** Writes the default categories on first run (or after the v0.2 upgrade). */
    suspend fun seedCategoriesIfEmpty() {
        val dao = db.categories()
        if (dao.count() > 0) return
        val rows = mutableListOf<CategoryEntity>()
        DefaultCategories.all.forEachIndexed { i, c ->
            val color = CategoryColors.forKey(c.key)
            rows += CategoryEntity(c.key, null, c.name, c.kind.name, c.icon, color, i, hidden = c.key == DefaultCategories.UNCATEGORIZED)
            c.subcategories.forEachIndexed { j, sub ->
                rows += CategoryEntity(sub.key, c.key, sub.name, c.kind.name, c.icon, color, j)
            }
        }
        dao.upsertAll(rows)
    }

    /** Money back is called Cashback in the app now; a name the user gave it themself is left alone. */
    suspend fun renameRefundOnce() { db.categories().all().firstOrNull { it.key == "income.refund" && it.name == "Refund" }?.let { db.categories().rename(it.key, "Cashback") } }

    suspend fun renameCategory(key: String, name: String) = db.categories().rename(key, name.trim())
    suspend fun setCategoryHidden(key: String, hidden: Boolean) = db.categories().setHidden(key, hidden)

    /** Move a category or subcategory one place up or down among its siblings. */
    suspend fun moveCategory(key: String, up: Boolean) {
        val all = db.categories().all()
        val me = all.firstOrNull { it.key == key } ?: return
        val siblings = all.filter { it.parentKey == me.parentKey && it.kind == me.kind }.sortedBy { it.position }.toMutableList()
        val i = siblings.indexOfFirst { it.key == key }
        val j = if (up) i - 1 else i + 1
        if (j !in siblings.indices) return
        siblings.add(j, siblings.removeAt(i))
        siblings.forEachIndexed { pos, c -> db.categories().setPosition(c.key, pos) }
    }

    /** Save a whole new order of sibling categories or subcategories at once (drag and drop, P3). */
    suspend fun setCategoryOrder(keys: List<String>) {
        val all = db.categories().all()
        val first = all.firstOrNull { it.key == keys.firstOrNull() } ?: return
        val siblings = all.filter { it.parentKey == first.parentKey && it.kind == first.kind }.sortedBy { it.position }
        val rest = siblings.filter { it.key !in keys }.map { it.key }
        (keys.filter { k -> siblings.any { it.key == k } } + rest).forEachIndexed { pos, k -> db.categories().setPosition(k, pos) }
    }

    suspend fun createCategory(name: String, icon: String, color: Long, subcategories: List<String>): String {
        val all = db.categories().all()
        val base = DefaultCategories.slug(name).ifEmpty { "category" }
        var key = base
        var n = 2
        while (all.any { it.key == key }) key = base + "_" + n++
        val position = all.filter { it.parentKey == null && it.kind == "EXPENSE" }.maxOfOrNull { it.position + 1 } ?: 0
        db.categories().upsert(CategoryEntity(key, null, name.trim(), "EXPENSE", icon, color, position))
        subcategories.filter { it.isNotBlank() }.distinct().forEachIndexed { i, sub -> addSubcategory(key, sub, i) }
        return key
    }

    /** The category form's Save: name, icon and colour, new subcategories, and the ones taken off (hidden, so past spends keep them). */
    suspend fun editCategory(key: String, name: String, icon: String, color: Long, newSubs: List<String>, goneSubs: List<String>) = db.withTransaction {
        val all = db.categories().all()
        val me = all.firstOrNull { it.key == key } ?: return@withTransaction
        db.categories().upsert(me.copy(name = name.trim(), icon = icon, color = color))
        all.filter { it.parentKey == key }.forEach { db.categories().upsert(it.copy(icon = icon, color = color, hidden = it.hidden || it.key in goneSubs)) }
        newSubs.filter { it.isNotBlank() }.forEach { s ->
            val was = all.firstOrNull { it.parentKey == key && it.name.equals(s.trim(), true) }
            if (was != null) db.categories().setHidden(was.key, false) else addSubcategory(key, s)
        }
    }

    suspend fun addSubcategory(categoryKey: String, name: String, position: Int? = null): String? {
        val all = db.categories().all()
        val parent = all.firstOrNull { it.key == categoryKey } ?: return null
        // F15: the same name again shows the hidden one instead of making a twin.
        all.firstOrNull { it.parentKey == categoryKey && it.name.equals(name.trim(), true) }?.let { if (it.hidden) db.categories().setHidden(it.key, false); return it.key }
        var key = "$categoryKey.${DefaultCategories.slug(name).ifEmpty { "sub" }}"
        var n = 2
        val base = key
        while (all.any { it.key == key }) key = base + "_" + n++
        val pos = position ?: (all.filter { it.parentKey == categoryKey }.maxOfOrNull { it.position + 1 } ?: 0)
        db.categories().upsert(CategoryEntity(key, categoryKey, name.trim(), parent.kind, parent.icon, parent.color, pos))
        return key
    }

    // Rules ------------------------------------------------------------------------------

    suspend fun setRuleCategory(id: Long, cat: String, sub: String?) = db.rules().setCategory(id, cat, sub)
    suspend fun deleteRule(id: Long) = db.rules().deleteById(id)

    /** "OK" on a needs-review row: keep the suggested category. */
    suspend fun confirm(id: Long) = writeLock.withLock {
        val txn = txns.get(id) ?: return@withLock
        if (txn.categoryKey != DefaultCategories.UNCATEGORIZED) txns.update(txn.copy(status = TxnStatus.CONFIRMED))
    }

    /** Not an expense at all (self transfer you don't want to track, test payment, etc.). */
    suspend fun setExcluded(id: Long, excluded: Boolean) = writeLock.withLock {
        val txn = txns.get(id) ?: return@withLock
        txns.update(txn.copy(status = if (excluded) TxnStatus.IGNORED else TxnStatus.CONFIRMED))
    }

    suspend fun setNote(id: Long, note: String) = writeLock.withLock {
        val txn = txns.get(id) ?: return@withLock
        txns.update(txn.copy(note = note.ifBlank { null }))
    }

    suspend fun setMonthly(txn: TransactionEntity, monthly: Boolean) {
        val key = txn.payeeKey ?: return
        if (monthly) {
            db.monthlyPayees().upsert(MonthlyPayeeEntity(key, txn.counterparty ?: key, txn.amountPaise))
        } else {
            db.monthlyPayees().delete(key)
        }
    }

    suspend fun addManual(
        amountPaise: Long,
        isCredit: Boolean,
        categoryKey: String,
        subcategoryKey: String?,
        counterparty: String?,
        note: String?,
        occurredAt: Long,
        paymentMode: String = PaymentModes.CASH,
        instrumentId: Long? = null,
    ): Long = writeLock.withLock {
        txns.insert(
            TransactionEntity(
                amountPaise = amountPaise,
                isCredit = isCredit,
                type = typeFor(isCredit, categoryKey),
                occurredAt = occurredAt,
                instrumentId = instrumentId,
                counterparty = counterparty?.ifBlank { null },
                vpa = null,
                payeeKey = payeeKey(null, counterparty),
                categoryKey = categoryKey,
                subcategoryKey = subcategoryKey,
                categorySource = "USER",
                source = TxnSource.MANUAL,
                rawSmsId = null,
                reference = null,
                channel = "CASH",
                note = note?.ifBlank { null },
                status = TxnStatus.CONFIRMED,
                paymentMode = paymentMode,
            )
        )
    }

    /** "Change how it was paid": this spend only, no rule. */
    suspend fun setPaymentMode(id: Long, modeKey: String, instrumentId: Long?) = writeLock.withLock {
        val t = txns.get(id) ?: return@withLock
        txns.update(t.copy(paymentMode = modeKey, instrumentId = instrumentId))
    }

    suspend fun addAccount(bank: String, type: String, last4: String, nickname: String?): Long = writeLock.withLock {
        val id = instrumentId(bank.trim(), type, last4.takeLast(4))
        if (nickname != null) db.instruments().update(id, nickname.ifBlank { null }, type, false)
        id
    }

    suspend fun updateAccount(id: Long, nickname: String?, type: String, hidden: Boolean) =
        db.instruments().update(id, nickname?.ifBlank { null }, type, hidden)

    suspend fun addPaymentMode(name: String, icon: String): String {
        val existing = db.paymentModes().all()
        val key = "mode_" + name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') + "_" + (existing.size + 1)
        db.paymentModes().upsert(PaymentModeEntity(key, name.trim(), icon, existing.size))
        return key
    }

    /** Save edits from the transaction screen. A rename can apply to every spend from the same payee. */
    suspend fun updateDetails(id: Long, amountPaise: Long, title: String?, note: String?, occurredAt: Long, renameAll: Boolean) = writeLock.withLock {
        db.withTransaction {
            val txn = txns.get(id) ?: return@withTransaction
            val name = title?.trim()?.ifBlank { null }
            txns.update(txn.copy(amountPaise = amountPaise, counterparty = name ?: txn.counterparty, note = note?.trim()?.ifBlank { null }, occurredAt = occurredAt))
            if (renameAll && name != null && name != txn.counterparty) txn.payeeKey?.let { key ->
                txns.forPayee(key).filter { it.id != id }.forEach { txns.update(it.copy(counterparty = name)) }
            }
        }
    }

    /** Gives every spend from one payee the same title; returns the rows it changed, as they were. */
    suspend fun renamePayee(payeeKey: String, name: String): List<TransactionEntity> = writeLock.withLock {
        db.withTransaction {
            val old = txns.forPayee(payeeKey).filter { it.counterparty != name }
            old.forEach { txns.update(it.copy(counterparty = name)) }
            old
        }
    }

    /** Undo for [renamePayee]: only the titles go back, so anything changed since is kept. */
    suspend fun restoreTitles(old: List<TransactionEntity>) = writeLock.withLock {
        db.withTransaction { old.forEach { o -> txns.get(o.id)?.let { txns.update(it.copy(counterparty = o.counterparty)) } } }
    }

    /** Hidden everywhere, but Undo can bring it back exactly as it was. */
    suspend fun softDelete(id: Long) = writeLock.withLock {
        val txn = txns.get(id) ?: return@withLock
        txns.update(txn.copy(status = TxnStatus.REJECTED))
    }

    suspend fun restore(t: TransactionEntity) = writeLock.withLock { txns.update(t) }

    /** A hand-entered copy dated now. */
    suspend fun duplicate(t: TransactionEntity): Long = writeLock.withLock {
        val now = System.currentTimeMillis()
        txns.insert(t.copy(id = 0, source = TxnSource.MANUAL, rawSmsId = null, reference = null, status = TxnStatus.CONFIRMED, occurredAt = now, createdAt = now))
    }

    suspend fun deleteManual(id: Long) = txns.deleteManual(id)

    suspend fun dismissUnparsed(rawId: Long) = raw.setStatus(rawId, "DISMISSED")

    private fun TransactionEntity.withCategory(cat: String, sub: String?, source: String) = copy(
        categoryKey = cat,
        subcategoryKey = sub,
        categorySource = source,
        type = typeFor(isCredit, cat),
        status = when (status) {
            TxnStatus.IGNORED, TxnStatus.PENDING, TxnStatus.NEEDS_REVIEW -> status
            else -> TxnStatus.CONFIRMED
        },
    )

    companion object {
        /** Rule target meaning "not an expense": matching SMS are kept but never counted. */
        const val EXCLUDED = "__excluded"

        fun typeFor(isCredit: Boolean, categoryKey: String): TxnType {
            val kind = DefaultCategories.byKey(categoryKey)?.kind
            return when {
                kind == CategoryKind.SYSTEM && categoryKey != DefaultCategories.UNCATEGORIZED -> TxnType.TRANSFER
                // A refund recorded against a debit just takes it out of spending.
                kind == CategoryKind.INCOME && !isCredit -> TxnType.TRANSFER
                isCredit -> TxnType.INCOME
                else -> TxnType.EXPENSE
            }
        }

        fun payeeKey(vpa: String?, counterparty: String?): String? =
            vpa?.lowercase()?.trim() ?: Categorizer.normalise(counterparty).ifEmpty { null }
    }
}
