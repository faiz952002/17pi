package com.seventeenpi.desktop.app.core

import com.seventeenpi.desktop.dns.DnsStats

/** Windows DNS settings control (real implementation: WindowsDnsConfigurator). */
interface DnsSettings {
    fun apply(): Result<Unit>
    fun restore(): Result<Unit>
    fun hasBackup(): Boolean
}

/** A running local DNS filter (real implementation: DnsProxyServer). */
interface RunningFilter : AutoCloseable {
    val stats: DnsStats
}

enum class WebStatus { OFF, ON, ERROR }

data class WebState(
    val status: WebStatus = WebStatus.OFF,
    val message: String? = null,
    val stats: DnsStats = DnsStats(0, 0, 0, 0),
)

/**
 * Turns website protection on and off on Windows, in an order that never leaves the PC without
 * working DNS:
 *  - ON:  start the filter first, then point Windows at it. If pointing fails, stop the filter.
 *  - OFF: restore the original DNS first, then stop the filter.
 *  - Start-up: if a previous run left Windows pointing at a filter that is no longer running
 *    (crash, power loss), restore the original settings straight away.
 */
class WebsiteProtection(
    private val dns: DnsSettings,
    private val startFilter: () -> RunningFilter,
) {
    @Volatile private var filter: RunningFilter? = null
    @Volatile private var lastMessage: String? = null
    @Volatile private var errored = false

    val isOn: Boolean get() = filter != null

    @Synchronized
    fun state(): WebState = WebState(
        status = when {
            filter != null -> WebStatus.ON
            errored -> WebStatus.ERROR
            else -> WebStatus.OFF
        },
        message = lastMessage,
        stats = filter?.stats ?: DnsStats(0, 0, 0, 0),
    )

    @Synchronized
    fun recoverOnStartup(): Boolean {
        if (filter == null && dns.hasBackup()) {
            val r = dns.restore()
            lastMessage = if (r.isSuccess) {
                "Your original DNS settings were restored (17π had not been shut down normally)."
            } else {
                "17π could not restore your DNS settings: ${r.exceptionOrNull()?.message}. Run 17π as administrator."
            }
            errored = r.isFailure
            return r.isSuccess
        }
        return false
    }

    @Synchronized
    fun enable(): Result<Unit> {
        if (filter != null) return Result.success(Unit)
        val f = try {
            startFilter()
        } catch (e: Exception) {
            return fail("The website filter could not start: ${e.message}. Run 17π as administrator and make sure no other DNS program is using port 53.")
        }
        val applied = dns.apply()
        if (applied.isFailure) {
            runCatching { f.close() }
            dns.restore() // undo any partial change
            return fail("Windows DNS settings could not be changed: ${applied.exceptionOrNull()?.message}")
        }
        filter = f
        errored = false
        lastMessage = null
        return Result.success(Unit)
    }

    @Synchronized
    fun disable(): Result<Unit> {
        val f = filter
        val restored = dns.restore()
        if (restored.isFailure) {
            // Keep the filter running: stopping it now would leave Windows with no working DNS.
            return fail("Original DNS could not be restored, so protection stays on: ${restored.exceptionOrNull()?.message}")
        }
        runCatching { f?.close() }
        filter = null
        errored = false
        lastMessage = null
        return Result.success(Unit)
    }

    private fun fail(msg: String): Result<Unit> {
        errored = true
        lastMessage = msg
        return Result.failure(IllegalStateException(msg))
    }
}
