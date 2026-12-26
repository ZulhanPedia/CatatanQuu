package com.zulhanpedia.catatan.quu.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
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
    private const val ALL_RELEASES_API =
        "https://api.github.com/repos/ZulhanPedia/CatatanQuu/releases?per_page=10"

    suspend fun checkLatestRelease(currentVersion: String): ReleaseInfo? =
        withContext(Dispatchers.IO) {
            // 1) Utamakan endpoint releases/latest
            val latestJson = fetchJsonObject(LATEST_RELEASE_API)
            val fromLatest = latestJson?.let { parseRelease(it, currentVersion) }
            if (fromLatest != null && fromLatest.isUpdateAvailable) {
                return@withContext fromLatest
            }

            // 2) Fallback: baca daftar 10 release terakhir (jika latest belum ditandai/cache/prerelease)
            val listJson = fetchJsonArray(ALL_RELEASES_API)
            var best: ReleaseInfo? = fromLatest
            if (listJson != null) {
                for (i in 0 until listJson.length()) {
                    val obj = listJson.optJSONObject(i) ?: continue
                    if (obj.optBoolean("draft", false)) continue
                    val candidate = parseRelease(obj, currentVersion) ?: continue
                    if (best == null || isNewerVersion(candidate.latestTag, best.latestTag)) {
                        best = candidate
                    }
                }
            }
            best
        }

    private fun parseRelease(json: JSONObject, currentVersion: String): ReleaseInfo? {
        val tag = json.optString("tag_name", "").trim()
        if (tag.isEmpty()) return null

        val changelog = json.optString("body", "Peningkatan stabilitas dan perbaikan bug.")
            .trim()
            .ifEmpty { "Peningkatan stabilitas dan perbaikan bug." }
        val htmlUrl = json.optString("html_url", "https://github.com/ZulhanPedia/CatatanQuu/releases")

        var apkUrl = htmlUrl
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", htmlUrl)
                    break
                }
            }
        }

        return ReleaseInfo(
            latestTag = tag,
            changelog = changelog,
            downloadUrl = apkUrl,
            isUpdateAvailable = isNewerVersion(tag, currentVersion)
        )
    }

    private fun fetchJsonObject(urlString: String): JSONObject? {
        val body = httpGet(urlString) ?: return null
        return try {
            JSONObject(body)
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchJsonArray(urlString: String): JSONArray? {
        val body = httpGet(urlString) ?: return null
        return try {
            JSONArray(body)
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "CatatanQuu-Android")
                connectTimeout = 10000
                readTimeout = 10000
            }
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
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
