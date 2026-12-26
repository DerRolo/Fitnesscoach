package de.fitnesscoach.feature.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import de.fitnesscoach.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

@Serializable
private data class ReleaseAsset(val name: String, val browser_download_url: String, val size: Long = 0)

@Serializable
private data class Release(val tag_name: String, val name: String? = null, val body: String? = null, val assets: List<ReleaseAsset> = emptyList())

data class UpdateInfo(val version: String, val notes: String, val apkUrl: String, val size: Long)

/**
 * Update-Check gegen die Releases des öffentlichen App-Repos (vom Build gesetzt: BuildConfig.UPDATE_REPO).
 */
class UpdateManager(private val context: Context, private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    val enabled: Boolean get() = BuildConfig.UPDATE_REPO.isNotBlank()

    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
                .header("Accept", "application/vnd.github+json").build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val rel = json.decodeFromString<Release>(r.body?.string().orEmpty())
                val v = rel.tag_name.removePrefix("v")
                val apk = rel.assets.firstOrNull { it.name.endsWith(".apk") } ?: return@use null
                if (isNewer(v, BuildConfig.VERSION_NAME)) UpdateInfo(v, rel.body.orEmpty(), apk.browser_download_url, apk.size) else null
            }
        }.getOrNull()
    }

    suspend fun download(info: UpdateInfo, onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        runCatching {
            File(context.cacheDir, "update.apk").delete() // alter Ablageort bis 2.4
            val target = File(File(context.cacheDir, "update").apply { mkdirs() }, "update.apk")
            http.newCall(Request.Builder().url(info.apkUrl).build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext null
                val body = r.body ?: return@withContext null
                val total = body.contentLength().takeIf { it > 0 } ?: info.size
                body.byteStream().use { input ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var read: Int
                        var sum = 0L
                        while (input.read(buf).also { read = it } >= 0) {
                            out.write(buf, 0, read)
                            sum += read
                            if (total > 0) onProgress(sum.toFloat() / total)
                        }
                    }
                }
            }
            target
        }.getOrNull()
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Ergebnis der Prüfung vor der Installation. */
    enum class Precheck { OK, SIGNATURE_MISMATCH, NOT_NEWER, INVALID }

    /**
     * Vor dem Installieren prüfen: Android ersetzt eine App nur, wenn die neue APK mit **demselben Schlüssel**
     * signiert ist und eine höhere Versionsnummer hat – sonst bricht die Installation ab.
     */
    @Suppress("DEPRECATION")
    fun precheck(apk: File): Precheck {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        else android.content.pm.PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: return Precheck.INVALID
        if (archive.packageName != context.packageName) return Precheck.INVALID
        val installed = runCatching { pm.getPackageInfo(context.packageName, flags) }.getOrNull() ?: return Precheck.OK
        val newCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) archive.longVersionCode else archive.versionCode.toLong()
        val oldCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) installed.longVersionCode else installed.versionCode.toLong()
        if (newCode <= oldCode) return Precheck.NOT_NEWER
        val a = certs(archive); val b = certs(installed)
        if (a.isNotEmpty() && b.isNotEmpty() && a.intersect(b).isEmpty()) return Precheck.SIGNATURE_MISMATCH
        return Precheck.OK
    }

    @Suppress("DEPRECATION")
    private fun certs(info: android.content.pm.PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val si = info.signingInfo ?: return emptySet()
            if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        } else info.signatures
        val md = java.security.MessageDigest.getInstance("SHA-256")
        return sigs.orEmpty().map { sig -> md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
    }

    /** Seite mit allen Versionen (für die einmalige Neuinstallation). */
    val releasesUrl: String get() = "https://github.com/${BuildConfig.UPDATE_REPO}/releases/latest"

    /**
     * Installation per PackageInstaller. Absichtlich **ohne** USER_ACTION_NOT_REQUIRED: Eine stille Installation
     * blockiert Xiaomi/HyperOS mit „INSTALL_FAILED_ABORTED: Permission denied“. Mit Bestätigung durch den Nutzer
     * (Android zeigt den Dialog, InstallResultReceiver startet ihn) klappt es auf allen Geräten.
     */
    fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("fitnesscoach.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(context, sessionId, intent, flags)
            session.commit(pending.intentSender)
        }
    }

    /**
     * Ausweichweg, wenn die Session-Installation scheitert (z. B. Xiaomi/HyperOS: „INSTALL_FAILED_ABORTED: Permission denied“):
     * APK an den System-Installer geben. Ergebnis kommt wie sonst über ACTION_MY_PACKAGE_REPLACED.
     */
    fun installWithSystemInstaller(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    companion object {
        fun isNewer(remote: String, local: String): Boolean {
            fun parts(v: String) = v.split('.').map { it.trim().toIntOrNull() ?: 0 }
            val r = parts(remote)
            val l = parts(local)
            for (i in 0 until maxOf(r.size, l.size)) {
                val a = r.getOrElse(i) { 0 }
                val b = l.getOrElse(i) { 0 }
                if (a != b) return a > b
            }
            return false
        }
    }
}
