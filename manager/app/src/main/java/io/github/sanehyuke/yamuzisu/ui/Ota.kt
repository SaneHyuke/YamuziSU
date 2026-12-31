package io.github.sanehyuke.yamuzisu.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.concurrent.TimeUnit

private const val REPO = "SaneHyuke/YamuziSU"
private const val PREFS = "yamuzisu_ota"
private const val KEY_LAST_CHECK = "last_check_ms"
const val OTA_INTERVAL_MS = 24L * 60L * 60L * 1000L // daily

data class OtaInfo(
    val tag: String,
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String
)

private fun parseVersion(s: String): IntArray {
    val clean = s.trim().removePrefix("v")
    val parts = clean.split(".").mapNotNull { it.toIntOrNull() }
    return intArrayOf(
        parts.getOrNull(0) ?: 0,
        parts.getOrNull(1) ?: 0,
        parts.getOrNull(2) ?: 0
    )
}

fun isNewerVersion(current: String, latest: String): Boolean {
    val a = parseVersion(current)
    val b = parseVersion(latest)
    for (i in 0..2) {
        if (b[i] > a[i]) return true
        if (b[i] < a[i]) return false
    }
    return false
}

fun shouldCheckOta(context: Context, now: Long = System.currentTimeMillis()): Boolean {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val last = prefs.getLong(KEY_LAST_CHECK, 0L)
    return now - last >= OTA_INTERVAL_MS
}

fun markOtaChecked(context: Context, now: Long = System.currentTimeMillis()) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putLong(KEY_LAST_CHECK, now).apply()
}

fun fetchLatestRelease(currentVersion: String): OtaInfo? {
    return try {
        val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection()
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "YamuziSU-OTA/$currentVersion")
        val body = conn.getInputStream().bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val tag = json.optString("tag_name", "").ifBlank { return null }
        // Force check: if tag matches current version, don't update.
        // If your tags are "v2.3.2" and version is "2.3.2", the parser handles this.
        if (!isNewerVersion(currentVersion, tag)) return null

        val assets = json.optJSONArray("assets")
        var apkUrl = ""
        var apkName = ""
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "")
                // Ensure we pick the release APK (e.g., app-release.apk or YamuziSU-Manager-v2.3.2.apk)
                if (name.endsWith(".apk", true) && name.contains("release", true)) {
                    apkName = name
                    apkUrl = a.optString("browser_download_url", "")
                    break
                }
            }
        }
        // If no release asset found, fallback to any apk
        if (apkUrl.isBlank() && assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "")
                if (name.endsWith(".apk", true)) {
                    apkName = name
                    apkUrl = a.optString("browser_download_url", "")
                    break
                }
            }
        }
        if (apkUrl.isBlank()) return null

        OtaInfo(
            tag = tag,
            version = tag,
            notes = json.optString("body", "").take(600),
            apkUrl = apkUrl,
            apkName = apkName
        )
    } catch (_: Throwable) {
        null
    }
}

fun downloadApk(context: Context, url: String, name: String): File? {
    return try {
        val file = File(context.getExternalFilesDir(null), "ota/$name")
        file.parentFile?.mkdirs()
        val conn = URL(url).openConnection()
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        conn.getInputStream().use { input ->
            FileOutputStream(file).use { out -> input.copyTo(out) }
        }
        file
    } catch (_: Throwable) {
        null
    }
}

fun installApk(context: Context, file: File) {
    val uri: Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
