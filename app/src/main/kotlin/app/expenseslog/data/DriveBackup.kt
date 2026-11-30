package app.expenseslog.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.expenseslog.app
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Optional Google Drive backup (12.7–12.11). Google sign-in is used only to authorise the
 * drive.appdata scope: the backup sits in Kharcha's hidden app folder in the user's own Drive.
 * The file is the same password-locked backup as "Save a backup file" (AES-256-GCM, key from the
 * user's passphrase), so Google can't read it. The passphrase is kept on this phone only, wrapped
 * by an Android Keystore key, so the daily backup can run on its own.
 */
object DriveBackup {
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val FILE_NAME = "kharcha-backup.kharcha"
    private const val WORK = "drive-backup"

    fun request(): AuthorizationRequest = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    /** Asks Google for a Drive token. Without UI this only works once the user has said yes. */
    suspend fun authorize(context: Context): AuthorizationResult = suspendCancellableCoroutine { cont ->
        Identity.getAuthorizationClient(context).authorize(request())
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    class Remote(val id: String, val modified: String, val size: Long)

    private fun http(token: String, url: String, method: String = "GET", body: ByteArray? = null, contentType: String? = null): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.setRequestProperty("Authorization", "Bearer $token")
        c.connectTimeout = 20_000; c.readTimeout = 60_000
        if (body != null) {
            c.doOutput = true
            contentType?.let { c.setRequestProperty("Content-Type", it) }
            c.outputStream.use { it.write(body) }
        }
        val code = c.responseCode
        val bytes = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
        if (code !in 200..299) throw IllegalStateException("Drive said $code")
        return bytes
    }

    suspend fun latest(token: String): Remote? = withContext(Dispatchers.IO) {
        val json = JSONObject(String(http(token, "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&orderBy=modifiedTime%20desc&pageSize=5&fields=files(id,modifiedTime,size,name)")))
        val files = json.optJSONArray("files") ?: return@withContext null
        (0 until files.length()).map { files.getJSONObject(it) }.firstOrNull { it.optString("name") == FILE_NAME }
            ?.let { Remote(it.getString("id"), it.optString("modifiedTime"), it.optString("size").toLongOrNull() ?: 0L) }
    }

    /** Uploads (or replaces) the one backup file. Returns its size. */
    suspend fun upload(context: Context, token: String, password: CharArray): Long = withContext(Dispatchers.IO) {
        val app = context.app
        val data = ByteArrayOutputStream().also { Backup.write(app.database, JSONObject(), password, it) }.toByteArray()
        val existing = latest(token)
        val boundary = "kharcha" + System.nanoTime()
        val meta = if (existing == null) """{"name":"$FILE_NAME","parents":["appDataFolder"]}""" else """{"name":"$FILE_NAME"}"""
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray())
            write(data)
            write("\r\n--$boundary--\r\n".toByteArray())
        }.toByteArray()
        if (existing == null) http(token, "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart", "POST", body, "multipart/related; boundary=$boundary")
        else http(token, "https://www.googleapis.com/upload/drive/v3/files/${existing.id}?uploadType=multipart", "PATCH", body, "multipart/related; boundary=$boundary")
        app.prefs.lastBackupMillis = System.currentTimeMillis()
        app.prefs.lastBackupWhere = "Google Drive"
        data.size.toLong()
    }

    /** Downloads the backup to a private file, to open with the passphrase. */
    suspend fun download(context: Context, token: String, r: Remote): File = withContext(Dispatchers.IO) {
        File(context.cacheDir, "drive-restore.kharcha").apply { writeBytes(http(token, "https://www.googleapis.com/drive/v3/files/${r.id}?alt=media")) }
    }

    /** Daily, while charging (and on Wi-Fi unless the user allows mobile data). */
    fun schedule(context: Context, wifiOnly: Boolean) {
        val req = PeriodicWorkRequestBuilder<Worker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(WORK)

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val ctx = applicationContext
            val pw = Passphrase.get(ctx) ?: return Result.success()
            return runCatching {
                val auth = authorize(ctx)
                val token = auth.accessToken ?: return Result.success() // needs the user again; skip quietly
                upload(ctx, token, pw)
                Result.success()
            }.getOrElse { Result.retry() }.also { pw.fill(' ') }
        }
    }

    /** The backup passphrase, encrypted with a key that never leaves this phone's secure hardware. */
    object Passphrase {
        private const val ALIAS = "kharcha_backup_pass"
        private const val PREF = "drive_backup_pass"

        private fun key(): SecretKey {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            }.generateKey()
        }

        fun set(context: Context, pw: CharArray?) {
            val prefs = context.getSharedPreferences("db_key", Context.MODE_PRIVATE)
            if (pw == null) { prefs.edit().remove(PREF).apply(); return }
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
            prefs.edit().putString(PREF, Base64.encodeToString(c.iv + c.doFinal(String(pw).toByteArray()), Base64.NO_WRAP)).apply()
        }

        fun get(context: Context): CharArray? {
            val blob = context.getSharedPreferences("db_key", Context.MODE_PRIVATE).getString(PREF, null) ?: return null
            return runCatching {
                val b = Base64.decode(blob, Base64.NO_WRAP)
                val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b.copyOfRange(0, 12))) }
                String(c.doFinal(b.copyOfRange(12, b.size))).toCharArray()
            }.getOrNull()
        }
    }
}
