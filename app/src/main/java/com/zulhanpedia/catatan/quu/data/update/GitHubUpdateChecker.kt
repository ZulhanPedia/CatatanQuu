package com.zulhanpedia.catatan.quu.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val latestTag: String,
    val changelog: String,
    val downloadUrl: String,
    val isUpdateAvailable: Boolean
)

object GitHubUpdateChecker {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/ZulhanPedia/CatatanQuu/releases/latest"

    suspend fun checkLatestRelease(currentVersion: String): ReleaseInfo? =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL(LATEST_RELEASE_API)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "CatatanQuu-Android")
                    connectTimeout = 10000
                    readTimeout = 10000
                }
                if (conn.responseCode !in 200..299) return@withContext null

                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8))
                    .use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                if (tag.isEmpty()) return@withContext null

                val changelog = json.optString("body", "Peningkatan stabilitas dan fitur baru.").trim()
                val htmlUrl = json.optString("html_url", "https://github.com/ZulhanPedia/CatatanQuu/releases")

                var apkUrl = htmlUrl
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", htmlUrl)
                            break
                        }
                    }
                }

                ReleaseInfo(
                    latestTag = tag,
                    changelog = changelog,
                    downloadUrl = apkUrl,
                    isUpdateAvailable = isNewerVersion(tag, currentVersion)
                )
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
        }

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = normalizeVersion(remoteTag)
        val localParts = normalizeVersion(currentVersion)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun normalizeVersion(v: String): List<Int> {
        return v.removePrefix("v").removePrefix("V")
            .split(".")
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    }
}
