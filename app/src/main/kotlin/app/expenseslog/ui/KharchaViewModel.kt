package app.expenseslog.ui

import app.expenseslog.notify.BudgetAlerts
import app.expenseslog.data.Budgets
import app.expenseslog.data.BudgetEntity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.expenseslog.app
import app.expenseslog.data.ApplyTo
import app.expenseslog.data.CategoryRuleEntity
import app.expenseslog.data.InstrumentEntity
import app.expenseslog.data.PaymentModeEntity
import app.expenseslog.data.PaymentModes
import app.expenseslog.data.LedgerRepository
import app.expenseslog.data.RawSmsEntity
import app.expenseslog.data.TransactionEntity
import app.expenseslog.data.TxnStatus
import app.expenseslog.data.TxnType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** One view model for the app: the data every screen reads, and every write. */
class KharchaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application.app
    private val repo = app.repository
    private val db = app.database

    /** Bumped on resume so "today" rolls over without restarting the app. */
    val today = MutableStateFlow(LocalDate.now())
    fun refreshDate() { today.value = LocalDate.now() }

    /** True once the first transactions have loaded (or after 2 s): the splash stays until then. */
    val ready = MutableStateFlow(false)

    /** Last 14 months, minus rejected rows and split parents. */
    val txns: StateFlow<List<TransactionEntity>> =
        db.transactions().observeSince(Dates.millis(LocalDate.now().minusMonths(14).withDayOfMonth(1)))
            .map { list -> list.filter { it.status != TxnStatus.REJECTED && it.status != TxnStatus.SPLIT } }
            .onEach { ready.value = true }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { kotlinx.coroutines.delay(6_000); ready.value = true }
    }

    /** Detected from SMS, waiting for Approve / Reject. */
    val pending: StateFlow<List<TransactionEntity>> =
        db.transactions().observeNeedsReview().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val rules: StateFlow<List<CategoryRuleEntity>> =
        db.rules().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val instruments: StateFlow<List<InstrumentEntity>> =
        db.instruments().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unparsed: StateFlow<List<RawSmsEntity>> =
        db.rawSms().observeUnparsed().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val budgets: StateFlow<List<BudgetEntity>> =
        db.budgets().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Save a budget. Lines it is already past don't notify again; only new crossings do. */
    fun setBudget(b: BudgetEntity) = viewModelScope.launch {
        val ym = java.time.YearMonth.now()
        Budgets.statuses(listOf(b), txns.value, ym).firstOrNull()?.let { BudgetAlerts.rebase(getApplication(), it) }
        db.budgets().upsert(b)
    }

    fun removeBudget(key: String) = viewModelScope.launch { db.budgets().delete(key) }

    fun transaction(id: Long): Flow<TransactionEntity?> = db.transactions().observe(id)
    suspend fun rawSms(id: Long) = db.rawSms().get(id)
    suspend fun payeeCount(payeeKey: String?): Int = payeeKey?.let { db.transactions().countForPayee(it) } ?: 0

    fun instrumentLabel(id: Long?): String? = instruments.value.firstOrNull { it.id == id }?.let { accountLabel(it) }

    // Writes -----------------------------------------------------------------------------

    fun approve(id: Long, cat: String, sub: String?, remember: Boolean) = viewModelScope.launch { repo.approve(id, cat, sub, remember) }
    fun reject(id: Long) = viewModelScope.launch { repo.reject(id) }
    fun undo(id: Long) = viewModelScope.launch { repo.undo(id) }
    fun recategorize(id: Long, cat: String, sub: String?, applyTo: ApplyTo) = viewModelScope.launch { repo.recategorize(id, cat, sub, applyTo) }
    fun notSpending(id: Long, kind: LedgerRepository.NotSpending, remember: Boolean) = viewModelScope.launch { repo.markNotSpending(id, kind, remember) }
    fun split(id: Long, parts: List<LedgerRepository.SplitPart>) = viewModelScope.launch { repo.split(id, parts) }
    fun setNote(id: Long, note: String) = viewModelScope.launch { repo.setNote(id, note) }
    fun deleteManual(id: Long) = viewModelScope.launch { repo.deleteManual(id) }
    fun updateDetails(id: Long, amountPaise: Long, title: String?, note: String?, at: Long, renameAll: Boolean) = viewModelScope.launch { repo.updateDetails(id, amountPaise, title, note, at, renameAll) }
    fun softDelete(id: Long) = viewModelScope.launch { repo.softDelete(id) }
    fun restore(t: TransactionEntity) = viewModelScope.launch { repo.restore(t) }
    fun duplicate(t: TransactionEntity, then: (Long) -> Unit) = viewModelScope.launch { then(repo.duplicate(t)) }
    fun addManualTitled(amountPaise: Long, isCredit: Boolean, cat: String, sub: String?, title: String?, note: String?, at: Long, mode: String, instrumentId: Long?, then: (Long) -> Unit = {}) =
        viewModelScope.launch { then(repo.addManual(amountPaise, isCredit, cat, sub, title, note, at, mode, instrumentId)) }
    /** F4: "Rename all" from the Saved toast. [then] gets the rows as they were, for Undo. */
    fun renameOthers(payeeKey: String, name: String, then: (List<TransactionEntity>) -> Unit) = viewModelScope.launch { then(repo.renamePayee(payeeKey, name)) }
    fun restoreTitles(old: List<TransactionEntity>) = viewModelScope.launch { repo.restoreTitles(old) }
    fun dismissUnparsed(id: Long) = viewModelScope.launch { repo.dismissUnparsed(id) }

    fun addManual(amountPaise: Long, isCredit: Boolean, cat: String, sub: String?, note: String?, at: Long, mode: String = PaymentModes.CASH, instrumentId: Long? = null) =
        viewModelScope.launch { repo.addManual(amountPaise, isCredit, cat, sub, null, note, at, mode, instrumentId) }

    val paymentModes: StateFlow<List<PaymentModeEntity>> =
        db.paymentModes().observeAll().onEach { list -> PaymentModes.custom = list.map { PaymentModes.Mode(it.key, it.name, it.icon, builtIn = false) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun setPaymentMode(id: Long, mode: String, instrumentId: Long?) = viewModelScope.launch { repo.setPaymentMode(id, mode, instrumentId) }
    fun addAccount(bank: String, type: String, last4: String, nickname: String?, then: (Long) -> Unit = {}) =
        viewModelScope.launch { then(repo.addAccount(bank, type, last4, nickname)) }
    fun updateAccount(id: Long, nickname: String?, type: String, hidden: Boolean) = viewModelScope.launch { repo.updateAccount(id, nickname, type, hidden) }
    fun addPaymentMode(name: String, icon: String) = viewModelScope.launch { repo.addPaymentMode(name, icon) }

    /** "HDFC ••1234", or the user's name for it. */
    fun accountLabel(i: InstrumentEntity): String = i.nickname ?: (shortBank(i.bank) + " ••" + i.last4)
    fun paidWithLabel(t: TransactionEntity): String {
        val m = PaymentModes.of(t)
        val acct = instruments.value.firstOrNull { it.id == t.instrumentId }?.let { accountLabel(it) }
        return if (acct != null && m.key != PaymentModes.CASH) m.name + " · " + acct else m.name
    }

    fun renameCategory(key: String, name: String) = viewModelScope.launch { repo.renameCategory(key, name) }
    fun setHidden(key: String, hidden: Boolean) = viewModelScope.launch { repo.setCategoryHidden(key, hidden) }
    fun move(key: String, up: Boolean) = viewModelScope.launch { repo.moveCategory(key, up) }
    fun reorder(keys: List<String>) = viewModelScope.launch { repo.setCategoryOrder(keys) }
    fun addSubcategory(cat: String, name: String) = viewModelScope.launch { repo.addSubcategory(cat, name) }
    fun editCategory(key: String, name: String, icon: String, color: Long, newSubs: List<String>, goneSubs: List<String>) =
        viewModelScope.launch { repo.editCategory(key, name, icon, color, newSubs, goneSubs) }
    fun createCategory(name: String, icon: String, color: Long, subs: List<String>) =
        viewModelScope.launch { repo.createCategory(name, icon, color, subs) }

    fun setRuleCategory(id: Long, cat: String, sub: String?) = viewModelScope.launch { repo.setRuleCategory(id, cat, sub) }
    fun deleteRule(id: Long) = viewModelScope.launch { repo.deleteRule(id) }

    companion object {
        fun shortBank(bank: String) = bank.removeSuffix(" Bank").removeSuffix(" Payments Bank")
    }
}

/** Pure helpers over the transaction list, shared by the screens. */
object Ledger {
    /** Counts as spending: approved expenses. */
    fun isSpend(t: TransactionEntity) = t.status == TxnStatus.CONFIRMED && t.type == TxnType.EXPENSE
    fun isEarn(t: TransactionEntity) = t.status == TxnStatus.CONFIRMED && t.type == TxnType.INCOME

    /** Shown in Activity and day lists: everything settled (not waiting, not rejected). */
    fun isListed(t: TransactionEntity) = t.status == TxnStatus.CONFIRMED || t.status == TxnStatus.IGNORED

    private val dayCache = java.util.concurrent.ConcurrentHashMap<Long, LocalDate>()

    /** Day of a transaction; cached, since lists ask for it many times per frame. */
    fun day(t: TransactionEntity): LocalDate = dayCache.getOrPut(t.occurredAt) { Dates.date(t.occurredAt) }

    fun spentOn(txns: List<TransactionEntity>, d: LocalDate) = txns.filter { isSpend(it) && day(it) == d }.sumOf { it.amountPaise }

    fun spentBetween(txns: List<TransactionEntity>, from: LocalDate, to: LocalDate) =
        txns.filter { isSpend(it) && !day(it).isBefore(from) && !day(it).isAfter(to) }.sumOf { it.amountPaise }

    fun earnedBetween(txns: List<TransactionEntity>, from: LocalDate, to: LocalDate) =
        txns.filter { isEarn(it) && !day(it).isBefore(from) && !day(it).isAfter(to) }.sumOf { it.amountPaise }

    /** "1:42 PM · Eating out" style meta line. */
    fun meta(t: TransactionEntity, withTime: Boolean = true): String {
        val label = when {
            t.status == TxnStatus.IGNORED -> "Not spending"
            t.type == TxnType.TRANSFER -> Catalog.subName(t.subcategoryKey) ?: "Transfer"
            t.isCredit && t.type == TxnType.INCOME -> Catalog.subName(t.subcategoryKey)?.takeIf { it != "Other" } ?: "Money in"
            else -> Catalog.subName(t.subcategoryKey) ?: Catalog.categoryName(t.categoryKey)
        }
        return if (withTime) Dates.time(t.occurredAt) + " · " + label else label
    }

    fun title(t: TransactionEntity) = t.counterparty ?: t.note ?: Catalog.label(t.categoryKey, t.subcategoryKey)

    fun amountText(t: TransactionEntity) = Money.signed(t.amountPaise, t.isCredit)
}
