package com.seventeenpi.engine.update

import java.security.MessageDigest

/**
 * The small file published next to every 17π release (version.json).
 * Example: {"versionCode":5,"versionName":"0.3.0","apkUrl":"https://github.com/…/17pi.apk","sha256":"…","minSdk":26,"notes":"…"}
 */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val minSdk: Int,
    val notes: String,
)

object UpdateRules {
    /** Only release files of the official repository are ever downloaded. */
    const val RELEASE_PREFIX = "https://github.com/faiz952002/17pi/releases/download/"
    const val MANIFEST_URL = "https://github.com/faiz952002/17pi/releases/latest/download/version.json"
    const val PERMANENT_APK_URL = "https://github.com/faiz952002/17pi/releases/latest/download/17pi.apk"

    /** Parses our own version.json. Returns null for anything malformed or unsafe. */
    fun parse(json: String): UpdateManifest? {
        fun str(key: String) = Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.get(1)
            ?.replace("\\n", "\n")?.replace("\\\"", "\"")?.replace("\\\\", "\\")
        fun int(key: String) = Regex("\"$key\"\\s*:\\s*(\\d{1,9})").find(json)?.groupValues?.get(1)?.toIntOrNull()
        val code = int("versionCode") ?: return null
        val name = str("versionName")?.takeIf { it.matches(Regex("[0-9A-Za-z.\\-]{1,32}")) } ?: return null
        val url = str("apkUrl")?.takeIf { isAllowedUrl(it) } ?: return null
        val sha = str("sha256")?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: return null
        return UpdateManifest(code, name, url, sha, int("minSdk") ?: 26, (str("notes") ?: "").take(2000))
    }

    fun isAllowedUrl(url: String): Boolean =
        url.startsWith(RELEASE_PREFIX) && !url.contains("..") && !url.contains("@") && url.endsWith(".apk")

    /** An update is offered only when it is newer and this phone can run it. */
    fun isNewer(m: UpdateManifest, installedVersionCode: Int, sdkInt: Int): Boolean =
        m.versionCode > installedVersionCode && sdkInt >= m.minSdk

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /**
     * The downloaded APK must be signed by exactly the same certificate(s) as the installed app.
     * Inputs are SHA-256 digests of the signing certificates.
     */
    fun sameSigner(installed: Set<String>, downloaded: Set<String>): Boolean =
        installed.isNotEmpty() && installed == downloaded
}
