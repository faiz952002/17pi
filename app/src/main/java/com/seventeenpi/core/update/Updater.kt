package com.seventeenpi.core.update

import android.content.Context
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.seventeenpi.BuildConfig
import com.seventeenpi.engine.update.UpdateManifest
import com.seventeenpi.engine.update.UpdateRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val manifest: UpdateManifest) : UpdateStatus
    data class Downloading(val manifest: UpdateManifest, val percent: Int) : UpdateStatus
    data class Ready(val manifest: UpdateManifest, val file: File) : UpdateStatus
    data class Installing(val manifest: UpdateManifest) : UpdateStatus
    data class NeedsInstallPermission(val manifest: UpdateManifest, val file: File) : UpdateStatus
    data class Failed(val message: String) : UpdateStatus
}

/**
 * In-app updates from the official GitHub Releases of 17π.
 *
 * Safety: HTTPS only, only files of the official repository, the file's SHA-256 must match the
 * published value, the APK must be 17π with the announced version and signed with the SAME key as
 * the installed app, and Android shows its own install confirmation. Data is never touched: an
 * update installed over the same package keeps all app data.
 */
class Updater(private val context: Context) {
    private val _status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    val enabled: Boolean get() = BuildConfig.UPDATES_ENABLED

    // One download at a time, for the whole app. Before this, "Update Now", the daily check and opening the screen
    // could each start a download of the same file: they wrote into one file and took turns setting the percent
    // (3% → 4% → 0% → 1%…), and the file never finished whole. The download also no longer stops when the screen closes.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running: Deferred<UpdateStatus>? = null
    private val busy get() = running?.isActive == true

    suspend fun check(): UpdateStatus = withContext(Dispatchers.IO) {
        if (busy) return@withContext _status.value   // a download is on: do not reset what it shows
        if (!enabled) return@withContext UpdateStatus.Failed("Updates are only checked in the released app.").also { _status.value = it }
        _status.value = UpdateStatus.Checking
        val result = runCatching {
            val text = get(UpdateRules.MANIFEST_URL, maxBytes = 64 * 1024).toString(Charsets.UTF_8)
            val m = UpdateRules.parse(text) ?: error("The update information could not be read.")
            if (UpdateRules.isNewer(m, BuildConfig.VERSION_CODE, Build.VERSION.SDK_INT)) UpdateStatus.Available(m) else UpdateStatus.UpToDate
        }.getOrElse { UpdateStatus.Failed(it.message ?: "Could not check for updates.") }
        _status.value = result
        result
    }

    private suspend fun download(m: UpdateManifest): UpdateStatus = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // only one update file is kept
        val file = File(dir, "17pi-${m.versionCode}.apk")
        val result = runCatching {
            require(UpdateRules.isAllowedUrl(m.apkUrl)) { "Unexpected download address." }
            val digest = MessageDigest.getInstance("SHA-256")
            stream(m.apkUrl, maxBytes = 300L * 1024 * 1024) { input, total ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n); digest.update(buf, 0, n); done += n
                        // the screen is told only when the whole percent changes (about 100 times), not for every
                        // 64 KB piece (thousands of times), which made the app lag while downloading
                        val pct = if (total > 0) (100 * done / total).toInt() else -1
                        if (pct != shown) { shown = pct; _status.value = UpdateStatus.Downloading(m, pct.coerceAtLeast(0)) }
                    }
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            check(sha == m.sha256) { "The downloaded file is damaged (checksum mismatch). Nothing was installed." }
            verifyApk(file, m)
            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) UpdateStatus.NeedsInstallPermission(m, file)
            else UpdateStatus.Ready(m, file)
        }.getOrElse { file.delete(); UpdateStatus.Failed(it.message ?: "Download failed.") }
        _status.value = result
        result
    }

    /**
     * Installs a downloaded, verified update through Android's PackageInstaller. On Android 12+ an app may
     * update itself without a confirm screen; Android still asks when it requires (for example the first
     * time, or on older versions), and then InstallResultReceiver shows its screen. App data is kept.
     */
    fun install(file: File) {
        val s = _status.value
        val manifest = (s as? UpdateStatus.Ready)?.manifest
        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(file.length())
                if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                if (Build.VERSION.SDK_INT >= 34) setRequestUpdateOwnership(true)
            }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("17pi.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; session.fsync(out) }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val result = PendingIntent.getBroadcast(context, id, Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName), flags)
                session.commit(result.intentSender)
            }
            if (manifest != null) _status.value = UpdateStatus.Installing(manifest)
        } catch (e: Exception) {
            _status.value = UpdateStatus.Failed("Could not install the update: ${e.message ?: "unknown error"}")
        }
    }

    /** Called by InstallResultReceiver when Android reports a failed install. */
    fun installFailed(message: String) { _status.value = UpdateStatus.Failed(message) }

    /** Download, verify, then install (used by "Update Now" and by automatic updates). */
    suspend fun downloadAndInstall(m: UpdateManifest): UpdateStatus {
        val job = synchronized(this) {
            running?.takeIf { it.isActive } ?: scope.async {
                val r = download(m)
                if (r is UpdateStatus.Ready) install(r.file)
                _status.value
            }.also { running = it }
        }
        return job.await()   // a second tap, or the daily check, waits for the same download
    }

    /** Settings page where the user allows 17π to install its own updates (asked once). */
    fun installPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun recheckPermission() {
        val s = _status.value
        if (s is UpdateStatus.NeedsInstallPermission && (Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls())) {
            _status.value = UpdateStatus.Ready(s.manifest, s.file)
            install(s.file) // permission just given: carry on without another tap
        }
    }

    private fun verifyApk(file: File, m: UpdateManifest) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.path, flags) ?: error("The downloaded file is not a valid app.")
        check(archive.packageName == context.packageName) { "The downloaded app is not 17π. Nothing was installed." }
        val code = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode.toInt() else @Suppress("DEPRECATION") archive.versionCode
        check(code == m.versionCode) { "The downloaded version does not match the announced one." }
        val installed = pm.getPackageInfo(context.packageName, flags)
        check(UpdateRules.sameSigner(signers(installed), signers(archive))) {
            "The update is not signed with the same key as this app. Nothing was installed."
        }
    }

    private fun signers(p: PackageInfo): Set<String> {
        val certs = if (Build.VERSION.SDK_INT >= 28) {
            val si = p.signingInfo ?: return emptySet()
            if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory.takeLast(1).toTypedArray()
        } else {
            @Suppress("DEPRECATION") p.signatures
        } ?: return emptySet()
        return certs.map { UpdateRules.sha256Hex(it.toByteArray()) }.toSet()
    }

    private fun open(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Only secure (HTTPS) downloads are allowed." }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 30_000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", "17pi-updater/${BuildConfig.VERSION_NAME}")
        }
    }

    private fun get(url: String, maxBytes: Int): ByteArray {
        val c = open(url)
        try {
            check(c.responseCode == 200) { if (c.responseCode == 404) "No released version found yet." else "Update server answered ${c.responseCode}." }
            check(c.url.protocol == "https") { "Insecure redirect refused." }
            return c.inputStream.use { it.readNBytesCompat(maxBytes) }
        } finally { c.disconnect() }
    }

    private fun stream(url: String, maxBytes: Long, body: (java.io.InputStream, Long) -> Unit) {
        val c = open(url)
        try {
            check(c.responseCode == 200) { "Download failed (${c.responseCode})." }
            check(c.url.protocol == "https") { "Insecure redirect refused." }
            val total = c.contentLengthLong
            check(total <= maxBytes) { "The download is unexpectedly large." }
            c.inputStream.use { body(it, total) }
        } finally { c.disconnect() }
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            check(out.size() <= max) { "Update information is too large." }
        }
        return out.toByteArray()
    }
}
