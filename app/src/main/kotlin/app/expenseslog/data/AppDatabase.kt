package app.expenseslog.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class Converters {
    @TypeConverter fun txnType(v: TxnType): String = v.name
    @TypeConverter fun txnType(v: String): TxnType = TxnType.valueOf(v)
    @TypeConverter fun status(v: TxnStatus): String = v.name
    @TypeConverter fun status(v: String): TxnStatus = TxnStatus.valueOf(v)
    @TypeConverter fun source(v: TxnSource): String = v.name
    @TypeConverter fun source(v: String): TxnSource = TxnSource.valueOf(v)
}

@Database(
    entities = [
        TransactionEntity::class,
        InstrumentEntity::class,
        RawSmsEntity::class,
        CategoryRuleEntity::class,
        MonthlyPayeeEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        PaymentModeEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactions(): TransactionDao
    abstract fun rawSms(): RawSmsDao
    abstract fun instruments(): InstrumentDao
    abstract fun rules(): RuleDao
    abstract fun monthlyPayees(): MonthlyPayeeDao
    abstract fun categories(): CategoryDao
    abstract fun budgets(): BudgetDao
    abstract fun paymentModes(): PaymentModeDao

    companion object {
        fun open(context: Context): AppDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = DatabaseKey.passphrase(context)
            return Room.databaseBuilder(context, AppDatabase::class.java, "ledger.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
        }
    }
}

/**
 * v0.2 -> Kharcha (v0.3): adds the editable categories table and moves stored category
 * keys from the first taxonomy to Kharcha's 8 categories. Categories are seeded on first use.
 */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `categories` (`key` TEXT NOT NULL, `parentKey` TEXT, `name` TEXT NOT NULL, " +
                "`kind` TEXT NOT NULL, `icon` TEXT NOT NULL, `color` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                "`hidden` INTEGER NOT NULL, PRIMARY KEY(`key`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_parentKey` ON `categories` (`parentKey`)")
        for (table in listOf("transactions", "category_rules")) {
            val rows = mutableListOf<Triple<Long, String, String?>>()
            db.query("SELECT id, categoryKey, subcategoryKey FROM `$table`").use { c ->
                while (c.moveToNext()) rows += Triple(c.getLong(0), c.getString(1), if (c.isNull(2)) null else c.getString(2))
            }
            for ((id, cat, sub) in rows) {
                if (cat == app.expenseslog.categorizer.DefaultCategories.UNCATEGORIZED) continue
                val newSub = app.expenseslog.categorizer.Legacy.remapSub(sub)
                    ?: app.expenseslog.categorizer.Legacy.categoryFallback(cat)
                db.execSQL(
                    "UPDATE `$table` SET categoryKey = ?, subcategoryKey = ? WHERE id = ?",
                    arrayOf<Any?>(newSub.substringBefore('.'), newSub, id),
                )
            }
        }
    }
}

/** v0.5 -> v0.6: monthly budgets. */
val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `budgets` (`key` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, " +
                "`warnAt80` INTEGER NOT NULL, `alertOver` INTEGER NOT NULL, PRIMARY KEY(`key`))"
        )
    }
}

/** Payment modes: a hand-set mode per transaction, hideable accounts, and the user's own modes. */
val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `paymentMode` TEXT")
        db.execSQL("ALTER TABLE `instruments` ADD COLUMN `hidden` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `payment_modes` (`key` TEXT NOT NULL, `name` TEXT NOT NULL, `icon` TEXT NOT NULL, " +
                "`position` INTEGER NOT NULL, `hidden` INTEGER NOT NULL, PRIMARY KEY(`key`))"
        )
    }
}

/** Budgets can be for one month only ("Same budget every month" off). */
val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `onlyMonth` TEXT")
    }
}

/**
 * v0.9.4: "Warn me at" percent, and the 0.8.5 master lists. Food gains Cafes, Ordering in and Party;
 * Groceries lives only under Food; money-in types become Salary, Refund, Gift, Interest, Sold, Other.
 */
val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `warnPercent` INTEGER NOT NULL DEFAULT 80")
        applyMasterLists(db)
    }
}

/** Moves data from the old subcategory names to the 0.8.5 lists. Also run after restoring an older backup. */
fun applyMasterLists(db: androidx.sqlite.db.SupportSQLiteDatabase) {
    run {
        fun rows(old: String, new: String) = listOf("transactions", "category_rules").forEach { t ->
            db.execSQL("UPDATE `$t` SET categoryKey = ?, subcategoryKey = ? WHERE subcategoryKey = ?", arrayOf<Any>(new.substringBefore('.'), new, old))
        }
        fun rename(old: String, new: String, name: String) { rows(old, new); db.execSQL("UPDATE categories SET `key` = ?, name = ? WHERE `key` = ?", arrayOf<Any>(new, name, old)) }
        fun merge(old: String, new: String) { rows(old, new); db.execSQL("DELETE FROM categories WHERE `key` = ?", arrayOf<Any>(old)) }
        fun add(key: String, name: String, like: String) = db.execSQL(
            "INSERT OR IGNORE INTO categories (`key`, parentKey, name, kind, icon, color, position, hidden) SELECT ?, parentKey, ?, kind, icon, color, 99, 0 FROM categories WHERE `key` = ?", arrayOf<Any>(key, name, like))
        fun order(parent: List<String>) = parent.forEachIndexed { i, key -> db.execSQL("UPDATE categories SET position = ? WHERE `key` = ?", arrayOf<Any>(i, key)) }
        rename("food.food_delivery", "food.ordering_in", "Ordering in")
        merge("food.date", "food.eating_out")
        merge("shopping.groceries", "food.groceries")
        add("food.cafes", "Cafes", "food.breakfast"); add("food.party", "Party", "food.breakfast")
        order(listOf("food.breakfast", "food.lunch", "food.dinner", "food.groceries", "food.eating_out", "food.cafes", "food.ordering_in", "food.tea_and_snacks", "food.party"))
        rename("income.from_people", "income.gift", "Gift")
        merge("income.cashback", "income.refund")
        rename("income.side_income", "income.sold", "Sold")
        order(listOf("income.salary", "income.refund", "income.gift", "income.interest", "income.sold", "income.other"))
    }
}

/**
 * The SQLCipher passphrase is 32 random bytes, stored only in encrypted form. The key that
 * encrypts it lives in the Android Keystore and never leaves the phone's secure hardware.
 */
internal object DatabaseKey {
    private const val KEY_ALIAS = "expenses_log_db_key"
    private const val PREFS = "db_key"
    private const val PREF_BLOB = "wrapped"

    fun passphrase(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(PREF_BLOB, null)?.let { return unwrap(it) }
        val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(PREF_BLOB, wrap(fresh)).commit()
        return fresh
    }

    private fun keystoreKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun wrap(secret: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, keystoreKey()) }
        val out = cipher.iv + cipher.doFinal(secret)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun unwrap(blob: String): ByteArray {
        val bytes = Base64.decode(blob, Base64.NO_WRAP)
        val iv = bytes.copyOfRange(0, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, keystoreKey(), GCMParameterSpec(128, iv)) }
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size))
    }
}
