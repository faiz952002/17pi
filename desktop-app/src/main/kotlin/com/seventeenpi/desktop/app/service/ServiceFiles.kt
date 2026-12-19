package com.seventeenpi.desktop.app.service

import com.seventeenpi.desktop.dns.UpstreamPreset
import java.io.File
import java.util.Properties

/*
 * Phase 2.5 — files shared by the 17π window and the background service, in %ProgramData%\17pi.
 * They hold settings and numbers only: never domain names, never anything a user visited.
 */

object ServicePaths {
    fun dir(): File = File(System.getenv("ProgramData") ?: System.getProperty("user.home"), "17pi")
    fun config() = File(dir(), "service.properties")
    fun status() = File(dir(), "service-status.properties")
    fun log() = File(dir(), "service.log")
}

data class ServiceConfig(val safeSearch: Boolean = true, val upstream: UpstreamPreset = UpstreamPreset.FAMILY) {
    fun write(file: File) {
        file.parentFile?.mkdirs()
        val p = Properties()
        p.setProperty("safeSearch", safeSearch.toString())
        p.setProperty("upstream", upstream.name)
        file.outputStream().use { p.store(it, "17pi background service settings") }
    }

    companion object {
        /** Missing or unreadable values fall back to the protective defaults. */
        fun read(file: File): ServiceConfig {
            val p = Properties()
            runCatching { file.inputStream().use { p.load(it) } }
            return ServiceConfig(
                safeSearch = p.getProperty("safeSearch")?.trim()?.lowercase() != "false",
                upstream = p.getProperty("upstream")?.trim()?.let { n -> UpstreamPreset.entries.firstOrNull { it.name == n } } ?: UpstreamPreset.FAMILY,
            )
        }

        /** Parses --safe-search=true|false and --upstream=FAMILY|STANDARD. */
        fun fromArgs(args: Array<String>): ServiceConfig {
            fun value(key: String) = args.firstOrNull { it.startsWith("--$key=") }?.substringAfter('=')?.trim()
            return ServiceConfig(
                safeSearch = value("safe-search")?.lowercase() != "false",
                upstream = value("upstream")?.let { n -> UpstreamPreset.entries.firstOrNull { it.name == n } } ?: UpstreamPreset.FAMILY,
            )
        }
    }
}

enum class ServiceState { STARTING, RUNNING, STOPPING, STOPPED }

/** What the service reports every few seconds. */
data class ServiceStatus(
    val state: ServiceState = ServiceState.STOPPED,
    val updatedAt: Long = 0,
    val since: Long = 0,
    val dnsApplied: Boolean = false,
    val blocked: Long = 0,
    val safeSearch: Long = 0,
    val forwarded: Long = 0,
    val failed: Long = 0,
    val message: String? = null,
) {
    /** True only for a fresh RUNNING report; a stale file (crash, power loss) never counts as running. */
    fun isRunning(now: Long = System.currentTimeMillis()) =
        state == ServiceState.RUNNING && now - updatedAt in 0..STALE_MS

    fun write(file: File) {
        file.parentFile?.mkdirs()
        val p = Properties()
        p.setProperty("state", state.name)
        p.setProperty("updatedAt", updatedAt.toString())
        p.setProperty("since", since.toString())
        p.setProperty("dnsApplied", dnsApplied.toString())
        p.setProperty("blocked", blocked.toString())
        p.setProperty("safeSearch", safeSearch.toString())
        p.setProperty("forwarded", forwarded.toString())
        p.setProperty("failed", failed.toString())
        message?.let { p.setProperty("message", it.take(300)) }
        // Write then rename, so the window never reads a half-written file.
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.outputStream().use { p.store(it, "17pi service status - numbers only") }
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    companion object {
        const val STALE_MS = 15_000L

        fun read(file: File): ServiceStatus {
            val p = Properties()
            if (runCatching { file.inputStream().use { p.load(it) } }.isFailure) return ServiceStatus()
            fun long(k: String) = p.getProperty(k)?.trim()?.toLongOrNull() ?: 0L
            return ServiceStatus(
                state = runCatching { ServiceState.valueOf(p.getProperty("state").trim()) }.getOrDefault(ServiceState.STOPPED),
                updatedAt = long("updatedAt"),
                since = long("since"),
                dnsApplied = p.getProperty("dnsApplied")?.trim() == "true",
                blocked = long("blocked"),
                safeSearch = long("safeSearch"),
                forwarded = long("forwarded"),
                failed = long("failed"),
                message = p.getProperty("message"),
            )
        }
    }
}
