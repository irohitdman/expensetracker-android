package app.expenseslog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert
    suspend fun insert(txn: TransactionEntity): Long

    @Update
    suspend fun update(txn: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun observe(id: Long): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE occurredAt >= :since ORDER BY occurredAt DESC")
    fun observeSince(since: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC LIMIT :limit")
    fun observeLatest(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE status IN ('NEEDS_REVIEW', 'PENDING') ORDER BY occurredAt DESC")
    fun observeNeedsReview(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE status IN ('NEEDS_REVIEW', 'PENDING') ORDER BY occurredAt DESC")
    suspend fun pendingNow(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE linkedTransactionId = :parentId")
    suspend fun parts(parentId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions")
    suspend fun all(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE status NOT IN ('REJECTED', 'SPLIT')")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE reference = :ref AND amountPaise = :amount LIMIT 1")
    suspend fun findByReference(ref: String, amount: Long): TransactionEntity?

    @Query(
        "SELECT * FROM transactions WHERE amountPaise = :amount AND isCredit = :isCredit " +
            "AND occurredAt BETWEEN :from AND :to AND source = 'SMS' LIMIT 1"
    )
    suspend fun findNear(amount: Long, isCredit: Boolean, from: Long, to: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE payeeKey = :payeeKey")
    suspend fun forPayee(payeeKey: String): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE payeeKey = :payeeKey")
    suspend fun countForPayee(payeeKey: String): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE payeeKey = :payeeKey AND categoryKey = :cat AND subcategoryKey IS :sub AND status = 'CONFIRMED'")
    suspend fun countApproved(payeeKey: String, cat: String, sub: String?): Int

    @Query("SELECT MIN(occurredAt) FROM transactions")
    suspend fun earliest(): Long?

    @Query("DELETE FROM transactions WHERE id = :id AND source = 'MANUAL'")
    suspend fun deleteManual(id: Long)
}

@Dao
interface RawSmsDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(sms: RawSmsEntity): Long

    @Query("SELECT * FROM raw_sms WHERE id = :id")
    suspend fun get(id: Long): RawSmsEntity?

    @Query("SELECT * FROM raw_sms WHERE parseStatus = 'UNPARSED' ORDER BY receivedAt DESC")
    fun observeUnparsed(): Flow<List<RawSmsEntity>>

    @Query("UPDATE raw_sms SET parseStatus = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)
}

@Dao
interface InstrumentDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(instrument: InstrumentEntity): Long

    @Query("SELECT * FROM instruments WHERE bank = :bank AND type = :type AND last4 = :last4")
    suspend fun find(bank: String, type: String, last4: String): InstrumentEntity?

    @Query("SELECT * FROM instruments WHERE id = :id")
    suspend fun get(id: Long): InstrumentEntity?

    @Query("SELECT * FROM instruments")
    fun observeAll(): Flow<List<InstrumentEntity>>

    @Query("UPDATE instruments SET nickname = :nickname, type = :type, hidden = :hidden WHERE id = :id")
    suspend fun update(id: Long, nickname: String?, type: String, hidden: Boolean)
}

@Dao
interface PaymentModeDao {
    @Query("SELECT * FROM payment_modes ORDER BY position")
    fun observeAll(): Flow<List<PaymentModeEntity>>

    @Query("SELECT * FROM payment_modes ORDER BY position")
    suspend fun all(): List<PaymentModeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mode: PaymentModeEntity)
}

@Dao
interface RuleDao {
    @Upsert
    suspend fun upsert(rule: CategoryRuleEntity)

    @Query("SELECT * FROM category_rules ORDER BY createdAt DESC")
    suspend fun all(): List<CategoryRuleEntity>

    @Query("SELECT * FROM category_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CategoryRuleEntity>>

    @Query("UPDATE category_rules SET categoryKey = :cat, subcategoryKey = :sub WHERE id = :id")
    suspend fun setCategory(id: Long, cat: String, sub: String?)

    @Query("DELETE FROM category_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM category_rules WHERE match = :match AND pattern = :pattern")
    suspend fun delete(match: String, pattern: String)
}

@Dao
interface MonthlyPayeeDao {
    @Upsert
    suspend fun upsert(payee: MonthlyPayeeEntity)

    @Query("DELETE FROM monthly_payees WHERE payeeKey = :key")
    suspend fun delete(key: String)

    @Query("SELECT * FROM monthly_payees")
    fun observeAll(): Flow<List<MonthlyPayeeEntity>>
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY position")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY position")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(c: CategoryEntity)

    @Upsert
    suspend fun upsertAll(c: List<CategoryEntity>)

    @Query("UPDATE categories SET hidden = :hidden WHERE `key` = :key")
    suspend fun setHidden(key: String, hidden: Boolean)

    @Query("UPDATE categories SET name = :name WHERE `key` = :key")
    suspend fun rename(key: String, name: String)

    @Query("UPDATE categories SET position = :position WHERE `key` = :key")
    suspend fun setPosition(key: String, position: Int)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun all(): List<BudgetEntity>

    @Upsert
    suspend fun upsert(b: BudgetEntity)

    @Query("DELETE FROM budgets WHERE `key` = :key")
    suspend fun delete(key: String)
}
