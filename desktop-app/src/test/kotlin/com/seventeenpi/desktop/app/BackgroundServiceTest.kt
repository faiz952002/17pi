package com.seventeenpi.desktop.app

import com.seventeenpi.desktop.app.core.DnsSettings
import com.seventeenpi.desktop.app.core.RunningFilter
import com.seventeenpi.desktop.app.service.BackgroundProtection
import com.seventeenpi.desktop.app.service.ServiceConfig
import com.seventeenpi.desktop.app.service.ServiceState
import com.seventeenpi.desktop.app.service.ServiceStatus
import com.seventeenpi.desktop.dns.DnsStats
import com.seventeenpi.desktop.dns.UpstreamPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BackgroundServiceTest {
    private val dir = Files.createTempDirectory("17pi-svc").toFile()
    private val status = File(dir, "status.properties")

    private class Fake : DnsSettings {
        val log = ArrayList<String>()
        var applyOk = true
        var restoreFailures = 0
        var backup = false
        override fun apply(): Result<Unit> { log += "apply"; return if (applyOk) { backup = true; Result.success(Unit) } else Result.failure(Exception("no network")) }
        override fun restore(): Result<Unit> {
            log += "restore"
            if (restoreFailures > 0) { restoreFailures--; return Result.failure(Exception("busy")) }
            backup = false; return Result.success(Unit)
        }
        override fun hasBackup() = backup
    }

    private fun filter(log: MutableList<String>, fail: Int = 0): () -> RunningFilter {
        var left = fail
        return {
            if (left-- > 0) { log += "filter-fail"; throw IllegalStateException("port 53 busy") }
            log += "filter-start"
            object : RunningFilter {
                override val stats = DnsStats(4, 2, 10, 0)
                override fun close() { log += "filter-stop" }
            }
        }
    }

    @Test fun filterStartsBeforeDnsAndDnsIsRestoredBeforeFilterStops() {
        val d = Fake(); var now = 1_000L
        val bp = BackgroundProtection(d, filter(d.log), status, clock = { now }, pause = {})
        bp.start()
        assertEquals(listOf("filter-start", "apply"), d.log)
        assertTrue(ServiceStatus.read(status).isRunning(now))
        bp.stop()
        assertEquals(listOf("filter-start", "apply", "restore", "filter-stop"), d.log)
        assertEquals(ServiceState.STOPPED, ServiceStatus.read(status).state)
    }

    @Test fun filterThatNeverStartsLeavesDnsUntouched() {
        val d = Fake()
        val bp = BackgroundProtection(d, filter(d.log, fail = 99), status, pause = {}, filterAttempts = 3)
        val r = runCatching { bp.start() }
        assertTrue(r.isFailure)
        assertFalse(d.log.contains("apply"))
        assertEquals(3, d.log.count { it == "filter-fail" })
    }

    @Test fun busyPortIsRetried() {
        val d = Fake()
        BackgroundProtection(d, filter(d.log, fail = 2), status, pause = {}).start()
        assertEquals(listOf("filter-fail", "filter-fail", "filter-start", "apply"), d.log)
    }

    @Test fun noNetworkAtBootIsRetriedThenReappliedPeriodically() {
        val d = Fake(); d.applyOk = false; var now = 0L
        val bp = BackgroundProtection(d, filter(d.log), status, clock = { now }, pause = {}, reapplyMs = 120_000, retryMs = 30_000)
        bp.start()
        assertFalse(bp.dnsApplied)
        now = 10_000; bp.step()
        assertEquals("not retried before 30 s", 1, d.log.count { it == "apply" })
        d.applyOk = true
        now = 31_000; bp.step()
        assertTrue(bp.dnsApplied)
        now = 100_000; bp.step()
        assertEquals(2, d.log.count { it == "apply" })
        now = 152_000; bp.step()
        assertEquals("re-applied for new adapters", 3, d.log.count { it == "apply" })
    }

    @Test fun restoreIsRetriedOnStop() {
        val d = Fake()
        val bp = BackgroundProtection(d, filter(d.log), status, pause = {})
        bp.start()
        d.restoreFailures = 2
        assertTrue(bp.stop().isSuccess)
        assertEquals(3, d.log.count { it == "restore" })
    }

    @Test fun staleStatusIsNotRunning() {
        val s = ServiceStatus(state = ServiceState.RUNNING, updatedAt = 1_000)
        assertTrue(s.isRunning(now = 10_000))
        assertFalse("crash or power loss: old file", s.isRunning(now = 1_000 + ServiceStatus.STALE_MS + 1))
        assertFalse(ServiceStatus.read(File(dir, "missing")).isRunning())
    }

    @Test fun configDefaultsAreProtectiveAndArgsParse() {
        assertEquals(ServiceConfig(true, UpstreamPreset.FAMILY), ServiceConfig.read(File(dir, "none")))
        val c = ServiceConfig.fromArgs(arrayOf("--install-service", "--safe-search=false", "--upstream=STANDARD"))
        assertEquals(ServiceConfig(false, UpstreamPreset.STANDARD), c)
        val f = File(dir, "cfg.properties"); c.write(f)
        assertEquals(c, ServiceConfig.read(f))
        assertEquals(UpstreamPreset.FAMILY, ServiceConfig.fromArgs(arrayOf("--upstream=bogus")).upstream)
    }
}
