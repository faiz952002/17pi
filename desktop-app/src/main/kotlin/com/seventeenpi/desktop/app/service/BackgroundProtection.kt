package com.seventeenpi.desktop.app.service

import com.seventeenpi.desktop.app.core.DnsSettings
import com.seventeenpi.desktop.app.core.RunningFilter
import java.io.File

/**
 * What the Windows service does, without any Windows calls (so it is unit-tested).
 *
 * Order matters so the internet never breaks:
 *  - start: the filter must be listening BEFORE Windows is pointed at it;
 *  - while running: DNS is applied again every [reapplyMs] (adapters that connect later, Wi-Fi changes)
 *    and retried every [retryMs] while it fails (no network yet at boot);
 *  - stop (also on Windows shutdown): DNS is restored FIRST, then the filter stops.
 */
class BackgroundProtection(
    private val dns: DnsSettings,
    private val startFilter: () -> RunningFilter,
    private val statusFile: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val pause: (Long) -> Unit = { Thread.sleep(it) },
    private val reapplyMs: Long = 120_000,
    private val retryMs: Long = 30_000,
    private val filterAttempts: Int = 6,
) {
    private var filter: RunningFilter? = null
    private var since = 0L
    private var lastApplyAt = 0L
    private var attempted = false
    var dnsApplied = false
        private set
    private var message: String? = null

    /** Starts the filter (retrying while port 53 is busy). Throws if it never starts; DNS is untouched then. */
    fun start() {
        var last: Throwable? = null
        for (i in 1..filterAttempts) {
            val r = runCatching(startFilter)
            if (r.isSuccess) {
                filter = r.getOrThrow()
                since = clock()
                write(ServiceState.RUNNING)
                step()
                return
            }
            last = r.exceptionOrNull()
            if (i < filterAttempts) pause(5_000)
        }
        message = "Filter could not start: ${last?.message}"
        write(ServiceState.STOPPED)
        throw IllegalStateException(message, last)
    }

    /** Call every few seconds while running. */
    fun step() {
        if (filter == null) return
        val now = clock()
        val due = if (dnsApplied) now - lastApplyAt >= reapplyMs else !attempted || now - lastApplyAt >= retryMs
        if (due) {
            val r = dns.apply()
            lastApplyAt = now
            attempted = true
            dnsApplied = r.isSuccess
            message = if (r.isSuccess) null else "Waiting for a network connection (${r.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()})"
        }
        write(ServiceState.RUNNING)
    }

    /** Restores DNS, then stops the filter. Returns the restore result. */
    fun stop(): Result<Unit> {
        write(ServiceState.STOPPING)
        var restored = Result.success(Unit)
        if (dnsApplied || dns.hasBackup()) {
            for (i in 1..3) {
                restored = dns.restore()
                if (restored.isSuccess) break
                if (i < 3) pause(2_000)
            }
        }
        if (restored.isFailure) message = "Could not restore DNS: ${restored.exceptionOrNull()?.message}"
        runCatching { filter?.close() }
        filter = null
        dnsApplied = false
        write(ServiceState.STOPPED)
        return restored
    }

    private fun write(state: ServiceState) {
        val s = filter?.stats
        runCatching {
            ServiceStatus(
                state = state,
                updatedAt = clock(),
                since = since,
                dnsApplied = dnsApplied,
                blocked = s?.blocked ?: 0,
                safeSearch = s?.safeSearch ?: 0,
                forwarded = s?.forwarded ?: 0,
                failed = s?.failed ?: 0,
                message = message,
            ).write(statusFile)
        }
    }
}
