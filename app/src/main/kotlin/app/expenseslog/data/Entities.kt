package app.expenseslog.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TxnType { EXPENSE, INCOME, TRANSFER }

/**
 * PENDING: detected from SMS, waiting for Approve or Reject ("to verify").
 * NEEDS_REVIEW: older rows from v0.1/v0.2, treated like PENDING.
 * IGNORED: "Not an expense", stays in Activity but counts nowhere.
 * REJECTED: removed by the user; hidden everywhere.
 * SPLIT: replaced by its parts (rows with linkedTransactionId = this id).
 */
enum class TxnStatus { CONFIRMED, NEEDS_REVIEW, IGNORED, PENDING, REJECTED, SPLIT }

enum class TxnSource { SMS, MANUAL }

@Entity(
    tableName = "transactions",
    indices = [Index("occurredAt"), Index("reference"), Index("payeeKey"), Index("status")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaise: Long,
    /** True for money in. Kept separately from [type] because a transfer can go either way. */
    val isCredit: Boolean,
    val type: TxnType,
    /** Epoch millis. */
    val occurredAt: Long,
    val instrumentId: Long?,
    /** Payee as written in the SMS (merchant or person), or typed for manual entries. */
    val counterparty: String?,
    val vpa: String?,
    /** Normalised VPA or name; used for rules, "monthly" marks and history. */
    val payeeKey: String?,
    val categoryKey: String,
    val subcategoryKey: String?,
    /** USER, USER_RULE, SYSTEM, DICTIONARY, KEYWORD or NONE. "auto" tag in the UI when not USER. */
    val categorySource: String,
    val source: TxnSource,
    val rawSmsId: Long?,
    val reference: String?,
    val channel: String?,
    val note: String?,
    val status: TxnStatus,
    /** Comma-separated subcategory keys offered as one-tap chips. */
    val suggestions: String = "",
    val linkedTransactionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** Payment mode key set by hand ("cash", "upi", … or a user mode). Null: read from [channel] (see PaymentModes). */
    val paymentMode: String? = null,
)

@Entity(tableName = "instruments", indices = [Index(value = ["bank", "type", "last4"], unique = true)])
data class InstrumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bank: String,
    /** ACCOUNT, CREDIT_CARD, DEBIT_CARD, WALLET, UPI_LITE, CASH, UNKNOWN. */
    val type: String,
    val last4: String,
    val nickname: String? = null,
    /** Hidden from the "Paid with" sheet; old transactions keep it. */
    @androidx.room.ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
)

/** A payment mode the user added, e.g. "Meal card". Built-in modes live in code (PaymentModes). */
@Entity(tableName = "payment_modes")
data class PaymentModeEntity(
    @PrimaryKey val key: String,
    val name: String,
    /** Lucide icon name from PaymentModes.USER_ICONS. */
    val icon: String,
    val position: Int,
    val hidden: Boolean = false,
)

/** Only bank / financial SMS are stored. OTPs and promos never reach this table. */
@Entity(tableName = "raw_sms", indices = [Index(value = ["sender", "receivedAt", "bodyHash"], unique = true)])
data class RawSmsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val bodyHash: Int,
    val receivedAt: Long,
    /** PARSED, DUPLICATE, UNPARSED, DISMISSED. */
    val parseStatus: String,
    val note: String? = null,
)

@Entity(tableName = "category_rules", indices = [Index(value = ["match", "pattern"], unique = true)])
data class CategoryRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** VPA, NAME or KEYWORD. */
    val match: String,
    val pattern: String,
    val categoryKey: String,
    val subcategoryKey: String?,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A payee Rohit marked as a monthly payment; feeds the projection. */
@Entity(tableName = "monthly_payees")
data class MonthlyPayeeEntity(
    @PrimaryKey val payeeKey: String,
    val label: String,
    val expectedPaise: Long,
)

/**
 * A category (parentKey null) or subcategory (parentKey = its category). Seeded from
 * DefaultCategories; the user can rename, hide, reorder and add more.
 */
@Entity(tableName = "categories", indices = [Index("parentKey")])
data class CategoryEntity(
    @PrimaryKey val key: String,
    val parentKey: String?,
    val name: String,
    /** EXPENSE, INCOME or SYSTEM. */
    val kind: String,
    val icon: String,
    /** ARGB colour of the icon; the soft background is derived from it. */
    val color: Long,
    val position: Int,
    val hidden: Boolean = false,
)

/**
 * A monthly spending budget. [key] is [OVERALL] for the whole month, or a category key.
 * Budgets repeat every month; unused money doesn't roll over.
 */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val key: String,
    val amountPaise: Long,
    /** Notify once a month when spending reaches 80%. */
    val warnAt80: Boolean = true,
    /** Notify once a month when spending goes over. */
    val alertOver: Boolean = true,
    /** "Same budget every month" off: the only month it applies to, as yyyy-MM. Null = every month. */
    val onlyMonth: String? = null,
    /** "Warn me at" 70, 80 or 90 percent. */
    @androidx.room.ColumnInfo(defaultValue = "80") val warnPercent: Int = 80,
) {
    /** A month's own budget is stored as "food@2026-11", so one month can differ from the rest. */
    val category: String get() = key.substringBefore('@')
    companion object { const val OVERALL = "overall"; fun monthKey(category: String, month: String) = "$category@$month" }
}
