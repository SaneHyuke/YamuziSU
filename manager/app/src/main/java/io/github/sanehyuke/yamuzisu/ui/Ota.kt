package io.github.sanehyuke.yamuzisu.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URL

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

        val assets = json.optJSONArray("assets") ?: return null
        val expectedName = "YamuziSU-Manager-$tag.apk"
        val asset = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .firstOrNull { it.optString("name").equals(expectedName, ignoreCase = true) }
            ?: return null
        val apkName = asset.optString("name")
        val apkUrl = asset.optString("browser_download_url")
        if (!apkUrl.startsWith("https://github.com/$REPO/releases/download/")) return null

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
    if (name != File(name).name || !name.endsWith(".apk", ignoreCase = true)) return null
    val file = File(context.cacheDir, "ota/$name")
    val partial = File(file.parentFile, "$name.part")
    return try {
        check(file.parentFile?.mkdirs() == true || file.parentFile?.isDirectory == true)
        val conn = URL(url).openConnection()
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val expectedSize = conn.contentLengthLong
        conn.getInputStream().use { input ->
            FileOutputStream(partial).use { out -> input.copyTo(out) }
        }
        check(partial.length() > 0 && (expectedSize < 0 || partial.length() == expectedSize))
        check(partial.renameTo(file))
        file
    } catch (_: Exception) {
        partial.delete()
        null
    }
}

fun canInstallOta(context: Context): Boolean =
    context.packageManager.canRequestPackageInstalls()

fun otaPermissionIntent(context: Context): Intent =
    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

@Suppress("DEPRECATION")
fun validateOta(context: Context, file: File, tag: String): String? {
    return try {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
            else PackageManager.GET_SIGNATURES
        val installed = pm.getPackageInfo(context.packageName, flags)
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return "O arquivo baixado não é um APK válido."
        if (archive.packageName != context.packageName) return "O APK pertence a outro aplicativo."
        if (archive.versionName != tag.removePrefix("v")) return "A versão do APK não corresponde à release."
        val installedCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode else installed.versionCode.toLong()
        val archiveCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
        if (archiveCode <= installedCode) return "O código de versão do APK não permite a atualização."
        val sameSigner = if (Build.VERSION.SDK_INT >= 28) {
            val old = installed.signingInfo ?: return "Não foi possível verificar a assinatura instalada."
            val new = archive.signingInfo ?: return "Não foi possível verificar a assinatura do APK."
            val oldSigners = old.apkContentsSigners.toSet()
            val newSigners = new.apkContentsSigners.toSet()
            oldSigners == newSigners || (!old.hasMultipleSigners() && !new.hasMultipleSigners() &&
                new.signingCertificateHistory?.toSet()?.containsAll(oldSigners) == true)
        } else {
            installed.signatures?.toSet() == archive.signatures?.toSet() && installed.signatures != null
        }
        if (!sameSigner) return "A assinatura do APK difere da instalada. A atualização exige a mesma chave de assinatura."
        null
    } catch (_: Exception) {
        "Não foi possível validar o APK baixado."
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
