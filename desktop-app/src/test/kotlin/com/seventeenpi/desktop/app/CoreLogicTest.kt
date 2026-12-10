package com.seventeenpi.desktop.app

import com.seventeenpi.desktop.app.core.Counters
import com.seventeenpi.desktop.app.core.DesktopBlur
import com.seventeenpi.desktop.app.core.DnsSettings
import com.seventeenpi.desktop.app.core.MediaLevelStore
import com.seventeenpi.desktop.app.core.RunningFilter
import com.seventeenpi.desktop.app.core.WebStatus
import com.seventeenpi.desktop.app.core.WebsiteProtection
import com.seventeenpi.desktop.dns.DnsStats
import com.seventeenpi.engine.ProtectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import kotlin.math.abs

class CoreLogicTest {

    /** Records the order of operations so we can prove DNS is never left broken. */
    private class Fake(
        var applyOk: Boolean = true,
        var restoreOk: Boolean = true,
        var backup: Boolean = false,
        var filterStarts: Boolean = true,
    ) : DnsSettings {
        val log = ArrayList<String>()
        override fun apply(): Result<Unit> { log += "apply"; if (applyOk) backup = true; return if (applyOk) Result.success(Unit) else Result.failure(Exception("denied")) }
        override fun restore(): Result<Unit> { log += "restore"; if (restoreOk) backup = false; return if (restoreOk) Result.success(Unit) else Result.failure(Exception("denied")) }
        override fun hasBackup() = backup
        fun start(): RunningFilter {
            if (!filterStarts) throw IllegalStateException("port 53 in use")
            log += "start"
            return object : RunningFilter {
                override val stats = DnsStats(3, 1, 10, 0)
                override fun close() { log += "stop" }
            }
        }
    }

    @Test fun enableStartsFilterBeforeSwitchingDns() {
        val f = Fake(); val w = WebsiteProtection(f, f::start)
        assertTrue(w.enable().isSuccess)
        assertEquals(listOf("start", "apply"), f.log)
        assertEquals(WebStatus.ON, w.state().status)
        assertEquals(3, w.state().stats.blocked)
    }

    @Test fun disableRestoresDnsBeforeStoppingFilter() {
        val f = Fake(); val w = WebsiteProtection(f, f::start)
        w.enable(); f.log.clear()
        assertTrue(w.disable().isSuccess)
        assertEquals(listOf("restore", "stop"), f.log)
        assertEquals(WebStatus.OFF, w.state().status)
    }

    @Test fun failedDnsSwitchStopsFilterAndUndoes() {
        val f = Fake(applyOk = false); val w = WebsiteProtection(f, f::start)
        assertTrue(w.enable().isFailure)
        assertEquals(listOf("start", "apply", "stop", "restore"), f.log)
        assertEquals(WebStatus.ERROR, w.state().status)
        assertFalse(w.isOn)
    }

    @Test fun filterThatCannotStartNeverTouchesDns() {
        val f = Fake(filterStarts = false); val w = WebsiteProtection(f, f::start)
        val r = w.enable()
        assertTrue(r.isFailure)
        assertTrue(f.log.isEmpty())
        assertTrue(w.state().message!!.contains("administrator"))
    }

    @Test fun ifRestoreFailsFilterKeepsRunningSoInternetStillWorks() {
        val f = Fake(); val w = WebsiteProtection(f, f::start)
        w.enable(); f.restoreOk = false
        assertTrue(w.disable().isFailure)
        assertTrue(w.isOn)
        assertFalse(f.log.contains("stop"))
    }

    @Test fun startupRecoveryRestoresDnsLeftByACrash() {
        val f = Fake(backup = true); val w = WebsiteProtection(f, f::start)
        assertTrue(w.recoverOnStartup())
        assertEquals(listOf("restore"), f.log)
        assertFalse(f.backup)
        assertFalse(Fake().let { WebsiteProtection(it, it::start).recoverOnStartup() }) // nothing to do normally
    }

    @Test fun mediaLevelsArePermanentAndSurviveRestartWithoutStoringPaths() {
        val dir = Files.createTempDirectory("17pi").toFile()
        val file = File(dir, "media.txt")
        val path = "C:\\Users\\me\\Pictures\\holiday.jpg"
        MediaLevelStore(file).record(path, ProtectionLevel.BLUR)
        val reopened = MediaLevelStore(file) // simulates an app restart
        assertEquals(ProtectionLevel.BLUR, reopened.stored(path))
        assertEquals(ProtectionLevel.BLUR, reopened.record(path, ProtectionLevel.ALLOW)) // never relaxed
        assertEquals(ProtectionLevel.BLOCK, reopened.record(path, ProtectionLevel.BLOCK))  // can escalate
        assertFalse("file names must not be stored", file.readText().contains("holiday"))
        assertEquals(ProtectionLevel.BLOCK, MediaLevelStore(file).stored(path.uppercase())) // Windows paths are case-insensitive
        reopened.clear()
        assertNull(MediaLevelStore(file).stored(path))
        dir.deleteRecursively()
    }

    @Test fun corruptedMediaRecordFailsClosed() {
        val dir = Files.createTempDirectory("17pi").toFile()
        val file = File(dir, "media.txt")
        val h = MediaLevelStore.hash("x.png")
        file.writeText("$h|???")
        assertEquals(ProtectionLevel.BLOCK, MediaLevelStore(file).stored("x.png"))
        dir.deleteRecursively()
    }

    @Test fun countersPersistNumbersOnly() {
        val dir = Files.createTempDirectory("17pi").toFile()
        val f = File(dir, "c.properties")
        Counters(f).add(Counters.WEB_BLOCKED, 5)
        Counters(f).add(Counters.WEB_BLOCKED, 2)
        Counters(f).add(Counters.MEDIA_BLURRED, 0) // ignored
        assertEquals(7, Counters(f).get(Counters.WEB_BLOCKED))
        assertEquals(0, Counters(f).get(Counters.MEDIA_BLURRED))
        dir.deleteRecursively()
    }

    @Test fun desktopBlurDestroysDetail() {
        val src = BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 400) for (x in 0 until 600) src.setRGB(x, y, if ((x / 6 + y / 6) % 2 == 0) Color.BLACK.rgb else Color.WHITE.rgb)
        val out = DesktopBlur.permanent(src)
        assertTrue(out.width <= 256 && out.height <= 256)
        var maxDiff = 0
        for (y in 0 until out.height) for (x in 1 until out.width) {
            maxDiff = maxOf(maxDiff, abs(((out.getRGB(x, y) shr 16) and 0xFF) - ((out.getRGB(x - 1, y) shr 16) and 0xFF)))
        }
        assertTrue("sharp edges survived: $maxDiff", maxDiff < 12)
    }
}
