package com.zulhanpedia.catatan.quu.data.backup

import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.gson.Gson
import com.zulhanpedia.catatan.quu.data.local.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class BackupPayload(
    val app: String = "CatatanQuu",
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val notes: List<NoteEntity>
)

sealed class BackupResult {
    data class Success(val message: String, val notesCount: Int) : BackupResult()
    data class Error(val message: String) : BackupResult()
}

object GoogleDriveBackupHelper {
    private const val BACKUP_FILENAME = "catatanquu_backup.json"
    private const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"

    private val gson = Gson()

    fun getSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DRIVE_SCOPE))
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun getSignedInAccount(context: Context): GoogleSignInAccount? {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return null
        return if (GoogleSignIn.hasPermissions(account, Scope(DRIVE_SCOPE))) {
            account
        } else {
            null
        }
    }

    suspend fun uploadBackup(context: Context, notes: List<NoteEntity>): BackupResult =
        withContext(Dispatchers.IO) {
            try {
                val account = getSignedInAccount(context)
                    ?: return@withContext BackupResult.Error("Akun Google belum terhubung.")
                val token = getAccessToken(context, account)
                val payloadJson = gson.toJson(BackupPayload(notes = notes))

                val existingFileId = findBackupFileId(token)
                if (existingFileId != null) {
                    updateExistingFile(token, existingFileId, payloadJson)
                } else {
                    createMultipartFile(token, payloadJson)
                }

                BackupResult.Success("Backup berhasil disimpan (${notes.size} catatan).", notes.size)
            } catch (e: Exception) {
                BackupResult.Error("Backup gagal: ${e.localizedMessage ?: "Terjadi kesalahan"}")
            }
        }

    suspend fun restoreBackup(context: Context): Pair<List<NoteEntity>?, BackupResult> =
        withContext(Dispatchers.IO) {
            try {
                val account = getSignedInAccount(context)
                    ?: return@withContext Pair(null, BackupResult.Error("Akun Google belum terhubung."))
                val token = getAccessToken(context, account)
                val fileId = findBackupFileId(token)
                    ?: return@withContext Pair(null, BackupResult.Error("File backup belum ditemukan di Google Drive."))

                val json = downloadFile(token, fileId)
                val payload = gson.fromJson(json, BackupPayload::class.java)
                    ?: return@withContext Pair(null, BackupResult.Error("Format backup tidak valid."))

                Pair(
                    payload.notes,
                    BackupResult.Success("Restore berhasil (${payload.notes.size} catatan dipulihkan).", payload.notes.size)
                )
            } catch (e: Exception) {
                Pair(null, BackupResult.Error("Restore gagal: ${e.localizedMessage ?: "Terjadi kesalahan"}"))
            }
        }

    private fun getAccessToken(context: Context, account: GoogleSignInAccount): String {
        val acc = account.account ?: throw IllegalStateException("Akun Google tidak valid.")
        return GoogleAuthUtil.getToken(context, acc, "oauth2:$DRIVE_SCOPE")
    }

    private fun findBackupFileId(token: String): String? {
        val query = URLEncoder.encode("name = '$BACKUP_FILENAME' and trashed = false", "UTF-8")
        val url = URL("$DRIVE_FILES_URL?spaces=appDataFolder&fields=files(id,name)&q=$query")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = 15000
            readTimeout = 15000
        }
        return try {
            val code = conn.responseCode
            val response = readStream(conn, code in 200..299)
            if (code !in 200..299) throw IllegalStateException("HTTP $code: $response")
            val files = JSONObject(response).optJSONArray("files")
            if (files != null && files.length() > 0) {
                files.getJSONObject(0).getString("id")
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun createMultipartFile(token: String, contentJson: String) {
        val boundary = "catatanquu_boundary_${System.currentTimeMillis()}"
        val url = URL("$DRIVE_UPLOAD_URL?uploadType=multipart")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            connectTimeout = 20000
            readTimeout = 20000
        }
        val metadata = JSONObject().apply {
            put("name", BACKUP_FILENAME)
            put("parents", org.json.JSONArray().put("appDataFolder"))
            put("mimeType", "application/json")
        }.toString()

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write("--$boundary\r\n")
                writer.write("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                writer.write(metadata)
                writer.write("\r\n--$boundary\r\n")
                writer.write("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                writer.write(contentJson)
                writer.write("\r\n--$boundary--\r\n")
                writer.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: ${readStream(conn, false)}")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun updateExistingFile(token: String, fileId: String, contentJson: String) {
        val url = URL("$DRIVE_UPLOAD_URL/$fileId?uploadType=media")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "PATCH"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connectTimeout = 20000
            readTimeout = 20000
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(contentJson)
                writer.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: ${readStream(conn, false)}")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFile(token: String, fileId: String): String {
        val url = URL("$DRIVE_FILES_URL/$fileId?alt=media")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = 20000
            readTimeout = 20000
        }
        return try {
            val code = conn.responseCode
            val body = readStream(conn, code in 200..299)
            if (code !in 200..299) throw IllegalStateException("HTTP $code: $body")
            body
        } finally {
            conn.disconnect()
        }
    }

    private fun readStream(conn: HttpURLConnection, ok: Boolean): String {
        val stream = if (ok) conn.inputStream else conn.errorStream ?: return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }
}
