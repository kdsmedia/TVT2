package com.altomedia.tvtindo.data.ota

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class OtaRelease(
    val version: String,
    val notes: String,
    val apkUrl: String
)

/**
 * Membaca rilis terbaru dari GitHub Releases. Tanpa dependensi jaringan tambahan
 * agar ukuran APK tetap kecil untuk perangkat TV.
 */
class OtaUpdateManager(private val repository: String) {

    private companion object {
        const val TIMEOUT_MS = 10_000
    }

    suspend fun fetchLatest(): OtaRelease? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL("https://api.github.com/repos/$repository/releases/latest")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "TVT-Launcher-OTA")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseRelease(body)
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}

/**
 * Dipisah dari jaringan supaya bentuk payload GitHub bisa diuji langsung.
 */
internal fun parseRelease(body: String): OtaRelease? {
    val json = try {
        JSONObject(body)
    } catch (e: Exception) {
        return null
    }

    val tag = json.optString("tag_name").trim()
    if (tag.isEmpty()) return null

    val assets = json.optJSONArray("assets") ?: return null
    var apkUrl: String? = null
    for (index in 0 until assets.length()) {
        val asset = assets.optJSONObject(index) ?: continue
        if (!asset.optString("name").endsWith(".apk", ignoreCase = true)) continue
        val url = asset.optString("browser_download_url")
        if (url.isNotEmpty()) {
            apkUrl = url
            break
        }
    }
    if (apkUrl.isNullOrEmpty()) return null

    return OtaRelease(
        version = tag.removePrefix("v").removePrefix("V"),
        notes = json.optString("body").trim(),
        apkUrl = apkUrl
    )
}

/** `true` bila [remote] lebih tinggi daripada [local]; keduanya semver `mayor.minor.patch`. */
fun isNewerVersion(remote: String, local: String): Boolean {
    val remoteParts = parseVersion(remote)
    val localParts = parseVersion(local)
    for (index in 0 until maxOf(remoteParts.size, localParts.size)) {
        val a = remoteParts.getOrElse(index) { 0 }
        val b = localParts.getOrElse(index) { 0 }
        if (a != b) return a > b
    }
    return false
}

private fun parseVersion(value: String): List<Int> =
    value.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .split('.')
        .mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
