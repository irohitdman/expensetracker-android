package app.expenseslog.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Flow 5 backup: every table, as gzipped JSON, sealed with AES-256-GCM under a key derived
 * from the user's password (PBKDF2-SHA256). The file is useless without the password; nothing
 * in it, not even the counts, can be read before it is unlocked.
 *
 * File: "KHARCHA1" | salt (16) | iterations (4, big-endian) | iv (12) | ciphertext+tag.
 */
object Backup {
    private val MAGIC = "KHARCHA1".toByteArray()
    private const val ITERATIONS = 210_000
    const val FORMAT = 1

    /** Tables in insert order. Room's own bookkeeping tables are left alone. */
    val TABLES = listOf("categories", "instruments", "raw_sms", "transactions", "category_rules", "monthly_payees", "budgets", "payment_modes")

    class WrongPassword : Exception("Wrong password")
    class NotABackup(msg: String) : Exception(msg)

    data class Summary(val madeAt: Long, val transactions: Int, val rules: Int, val budgets: Int, val lastTxnAt: Long?)

    /** An unlocked backup, ready to restore. */
    class Snapshot(val json: JSONObject) {
        val summary: Summary get() {
            val t = json.getJSONObject("tables")
            fun rows(name: String) = t.optJSONObject(name)?.getJSONArray("rows")
            val txns = rows("transactions")
            val cols = t.optJSONObject("transactions")?.getJSONArray("cols")
            val statusCol = (0 until (cols?.length() ?: 0)).firstOrNull { cols!!.getString(it) == "status" }
            val atCol = (0 until (cols?.length() ?: 0)).firstOrNull { cols!!.getString(it) == "occurredAt" }
            var count = 0
            var last: Long? = null
            for (i in 0 until (txns?.length() ?: 0)) {
                val r = txns!!.getJSONArray(i)
                val st = statusCol?.let { r.optString(it) }
                if (st == "REJECTED" || st == "SPLIT") continue
                count++
                atCol?.let { val at = r.optLong(it); if (last == null || at > last!!) last = at }
            }
            return Summary(json.getLong("madeAt"), count, rows("category_rules")?.length() ?: 0, rows("budgets")?.length() ?: 0, last)
        }
        val prefs: JSONObject get() = json.optJSONObject("prefs") ?: JSONObject()
    }

    /** Counts shown on the Backup screen for what is on the phone now. */
    fun summaryOf(db: AppDatabase): Summary {
        val sql = db.openHelper.readableDatabase
        fun count(q: String) = sql.query(q).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        val last = sql.query("SELECT MAX(occurredAt) FROM transactions WHERE status NOT IN ('REJECTED','SPLIT')").use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }
        return Summary(System.currentTimeMillis(), count("SELECT COUNT(*) FROM transactions WHERE status NOT IN ('REJECTED','SPLIT')"),
            count("SELECT COUNT(*) FROM category_rules"), count("SELECT COUNT(DISTINCT CASE WHEN instr(`key`, '@') > 0 THEN substr(`key`, 1, instr(`key`, '@') - 1) ELSE `key` END) FROM budgets"), last)
    }

    /** Writes the sealed backup to [out]. [prefs] are the few settings worth carrying over. */
    fun write(db: AppDatabase, prefs: JSONObject, password: CharArray, out: OutputStream): Summary {
        val sql = db.openHelper.readableDatabase
        val tables = JSONObject()
        for (name in TABLES) {
            sql.query("SELECT * FROM `$name`").use { c -> tables.put(name, dump(c)) }
        }
        val json = JSONObject()
            .put("format", FORMAT)
            .put("dbVersion", sql.version)
            .put("madeAt", System.currentTimeMillis())
            .put("tables", tables)
            .put("prefs", prefs)
        val plain = ByteArrayOutputStream().also { b -> GZIPOutputStream(b).use { it.write(json.toString().toByteArray()) } }.toByteArray()

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS)) }
        val sealed = cipher.doFinal(plain)
        out.write(MAGIC)
        out.write(salt)
        out.write(java.nio.ByteBuffer.allocate(4).putInt(ITERATIONS).array())
        out.write(cipher.iv)
        out.write(sealed)
        out.flush()
        return Snapshot(json).summary
    }

    /** Unlocks a backup file. Throws [WrongPassword] or [NotABackup]. */
    fun open(input: InputStream, password: CharArray): Snapshot {
        val bytes = input.readBytes()
        if (bytes.size < MAGIC.size + 16 + 4 + 12 + 16 || !bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw NotABackup("This isn't a Kharcha backup file.")
        }
        var p = MAGIC.size
        val salt = bytes.copyOfRange(p, p + 16); p += 16
        val iterations = java.nio.ByteBuffer.wrap(bytes, p, 4).int; p += 4
        if (iterations !in 10_000..5_000_000) throw NotABackup("This backup file is damaged.")
        val iv = bytes.copyOfRange(p, p + 12); p += 12
        val plain = try {
            Cipher.getInstance("AES/GCM/NoPadding")
                .apply { init(Cipher.DECRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv)) }
                .doFinal(bytes, p, bytes.size - p)
        } catch (e: AEADBadTagException) {
            throw WrongPassword()
        }
        val text = GZIPInputStream(ByteArrayInputStream(plain)).use { it.readBytes() }.decodeToString()
        val json = JSONObject(text)
        if (json.optInt("format") != FORMAT) throw NotABackup("This backup was made by a newer Kharcha. Update the app first.")
        return Snapshot(json)
    }

    /**
     * Replaces every table with the backup's rows, in one transaction. Columns the backup
     * doesn't have get their defaults; columns this version doesn't know are dropped.
     */
    /** "Add what's missing" (default): keeps everything on the phone and adds rows the backup has that the phone doesn't. */
    fun restore(db: AppDatabase, snapshot: Snapshot, replace: Boolean = true) {
        val sql = db.openHelper.writableDatabase
        val backupVersion = snapshot.json.optInt("dbVersion")
        if (backupVersion > sql.version) throw NotABackup("This backup was made by a newer Kharcha. Update the app first.")
        val tables = snapshot.json.getJSONObject("tables")
        sql.beginTransaction()
        try {
            if (replace) for (name in TABLES.reversed()) sql.execSQL("DELETE FROM `$name`")
            for (name in TABLES) {
                val t = tables.optJSONObject(name) ?: continue
                val known = sql.query("SELECT * FROM `$name` LIMIT 0").use { it.columnNames.toSet() }
                val cols = t.getJSONArray("cols")
                val rows = t.getJSONArray("rows")
                for (i in 0 until rows.length()) {
                    val r = rows.getJSONArray(i)
                    val cv = ContentValues()
                    for (j in 0 until cols.length()) {
                        val col = cols.getString(j)
                        if (col !in known) continue
                        when (val v = r.get(j)) {
                            JSONObject.NULL -> cv.putNull(col)
                            is Int -> cv.put(col, v.toLong())
                            is Long -> cv.put(col, v)
                            is Double -> cv.put(col, v)
                            is Boolean -> cv.put(col, if (v) 1L else 0L)
                            else -> cv.put(col, v.toString())
                        }
                    }
                    sql.insert(name, if (replace) SQLiteDatabase.CONFLICT_REPLACE else SQLiteDatabase.CONFLICT_IGNORE, cv)
                }
            }
            if (backupVersion in 1..5) applyMasterLists(sql)
            sql.setTransactionSuccessful()
        } finally {
            sql.endTransaction()
        }
        db.invalidationTracker.refreshVersionsAsync()
    }

    private fun dump(c: Cursor): JSONObject {
        val cols = JSONArray(c.columnNames.toList())
        val rows = JSONArray()
        while (c.moveToNext()) {
            val r = JSONArray()
            for (i in 0 until c.columnCount) {
                r.put(
                    when (c.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                        else -> c.getString(i)
                    }
                )
            }
            rows.put(r)
        }
        return JSONObject().put("cols", cols).put("rows", rows)
    }

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password, salt, iterations, 256)).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
