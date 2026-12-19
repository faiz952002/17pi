package com.seventeenpi.desktop.dns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class WindowsDnsConfiguratorTest {

    @Test fun parsesSnapshotOutput() {
        val out = """
            12|2|192.168.1.1,8.8.8.8
            12|23|
            7|2|
            7|23|fe80::1%7
            garbage line
            9|2|1.2.3.4; Remove-Item C:\
        """.trimIndent()
        val e = WindowsDnsConfigurator.parseBackup(out.lineSequence())
        assertEquals(4, e.size) // the junk and the injection attempt are dropped
        assertEquals(listOf("192.168.1.1", "8.8.8.8"), e[0].servers)
        assertEquals(DnsBackupEntry.Family.IPV6, e[3].family)
    }

    @Test fun restoreUsesDhcpWhenNothingWasSetManually() {
        val script = WindowsDnsConfigurator.buildRestoreScript(
            listOf(DnsBackupEntry(7, DnsBackupEntry.Family.IPV4, emptyList()), DnsBackupEntry(7, DnsBackupEntry.Family.IPV6, emptyList())),
        )
        assertTrue(script.contains("-InterfaceIndex 7 -ResetServerAddresses"))
    }

    @Test fun restorePutsTheUsersOwnServersBackExactly() {
        // A user (or Windows NAT) may legitimately use a loopback resolver; it must come back as it was.
        val script = WindowsDnsConfigurator.buildRestoreScript(
            listOf(
                DnsBackupEntry(12, DnsBackupEntry.Family.IPV4, listOf("192.168.1.1", "127.0.0.1")),
                DnsBackupEntry(12, DnsBackupEntry.Family.IPV6, listOf("2001:db8::53")),
                DnsBackupEntry(14, DnsBackupEntry.Family.IPV4, listOf("168.63.129.16")),
            ),
        )
        assertTrue(script.contains("-InterfaceIndex 12 -ServerAddresses ('192.168.1.1','127.0.0.1','2001:db8::53')"))
        assertTrue(script.contains("-InterfaceIndex 14 -ServerAddresses ('168.63.129.16')"))
        assertTrue("each interface restored independently", script.split("Could not restore interface").size - 1 == 2)
        assertTrue(script.endsWith("Clear-DnsClientCache"))
    }

    @Test fun applySkipsUnconfigurableInterfacesButFailsIfNoneWork() {
        val s = WindowsDnsConfigurator.APPLY_SCRIPT
        assertTrue(s.contains("Get-NetIPInterface -ConnectionState Connected"))
        assertTrue(s.contains("catch { Write-Warning"))
        assertTrue(s.contains("if (\$n -eq 0) { throw"))
    }

    @Test fun serializeRoundTrip() {
        val e = listOf(DnsBackupEntry(3, DnsBackupEntry.Family.IPV4, listOf("1.1.1.1")), DnsBackupEntry(3, DnsBackupEntry.Family.IPV6, emptyList()))
        assertEquals(e, WindowsDnsConfigurator.parseBackup(WindowsDnsConfigurator.serialize(e).lineSequence()))
    }

    @Test fun applyBacksUpOnceThenRestoreUsesBackupAndDeletesIt() {
        val dir = Files.createTempDirectory("17pi").toFile()
        val backup = File(dir, "dns-backup.txt")
        val scripts = ArrayList<String>()
        val fakeShell: (String) -> Result<String> = { s ->
            scripts += s
            Result.success(if (s == WindowsDnsConfigurator.SNAPSHOT_SCRIPT) "5|2|10.0.0.1\n5|23|" else "")
        }
        val c = WindowsDnsConfigurator(backup, fakeShell)

        assertTrue(c.apply().isSuccess)
        assertTrue(c.apply().isSuccess) // second apply must not overwrite the original backup
        assertEquals(1, scripts.count { it == WindowsDnsConfigurator.SNAPSHOT_SCRIPT })
        assertTrue(backup.readText().contains("5|2|10.0.0.1"))

        assertTrue(c.restore().isSuccess)
        assertTrue(scripts.last().contains("-InterfaceIndex 5 -ServerAddresses ('10.0.0.1')"))
        assertFalse(backup.exists())
        dir.deleteRecursively()
    }

    @Test fun failuresAreReportedNotHidden() {
        val c = WindowsDnsConfigurator(File(Files.createTempDirectory("17pi").toFile(), "b.txt")) {
            Result.failure(IllegalStateException("Run as Administrator"))
        }
        assertTrue(c.apply().isFailure)
    }

    @Test fun scriptsAreEncodedAsUtf16Base64() {
        val decoded = String(java.util.Base64.getDecoder().decode(WindowsDnsConfigurator.encode("Write-Output 'π'")), Charsets.UTF_16LE)
        assertEquals("Write-Output 'π'", decoded)
    }

    @Test fun ipLiteralValidation() {
        assertTrue(WindowsDnsConfigurator.isIpLiteral("1.1.1.3"))
        assertTrue(WindowsDnsConfigurator.isIpLiteral("2606:4700:4700::1113"))
        assertFalse(WindowsDnsConfigurator.isIpLiteral("1.1.1.300"))
        assertFalse(WindowsDnsConfigurator.isIpLiteral("evil.com"))
        assertFalse(WindowsDnsConfigurator.isIpLiteral("1.1.1.1'); Stop-Computer; ('"))
    }

    @Test fun cliOptionsParse() {
        val o = Options.parse(listOf("--port", "5353", "--upstream", "standard", "--allow", "who.int", "--no-safe-search", "example.com"))
        assertEquals(5353, o.port)
        assertEquals(UpstreamPreset.STANDARD.servers, o.upstream)
        assertEquals(listOf("who.int"), o.allow)
        assertFalse(o.safeSearch)
        assertEquals(listOf("example.com"), o.positional)
    }

    @Test fun bundledSeedListIsLoaded() {
        val m = buildMatcher(Options())
        assertTrue(m.blockedCount >= 30)
        assertTrue(m.isBlocked("www.pornhub.com"))
        assertFalse(m.isBlocked("wikipedia.org"))
    }

    @Test fun restoreResetsOnlyNewAdaptersStillPointingAt17pi() {
        val script = WindowsDnsConfigurator.buildRestoreScript(
            listOf(DnsBackupEntry(12, DnsBackupEntry.Family.IPV4, listOf("127.0.0.1")), DnsBackupEntry(3, DnsBackupEntry.Family.IPV4, emptyList())),
        )
        assertTrue(script.contains("\$saved = @(3,12)"))
        assertTrue(script.contains("\$saved -notcontains \$_.InterfaceIndex"))
        // The user's own loopback server on interface 12 is restored exactly, not reset.
        assertTrue(script.contains("-InterfaceIndex 12 -ServerAddresses ('127.0.0.1')"))
        assertTrue(script.trimEnd().endsWith("Clear-DnsClientCache"))
    }

    @Test fun familyWithoutSavedServersGoesBackToAutomatic() {
        // Found by Windows CI: IPv4 had a server, IPv6 had none, and IPv6 stayed on ::1 after restore.
        val script = WindowsDnsConfigurator.buildRestoreScript(
            listOf(DnsBackupEntry(14, DnsBackupEntry.Family.IPV4, listOf("168.63.129.16")), DnsBackupEntry(14, DnsBackupEntry.Family.IPV6, emptyList())),
        )
        val reset = script.indexOf("-InterfaceIndex 14 -ResetServerAddresses")
        val set = script.indexOf("-InterfaceIndex 14 -ServerAddresses ('168.63.129.16')")
        assertTrue(reset >= 0 && set > reset)
    }

    @Test fun bothFamiliesSavedAreSetWithoutReset() {
        val script = WindowsDnsConfigurator.buildRestoreScript(
            listOf(DnsBackupEntry(9, DnsBackupEntry.Family.IPV4, listOf("192.168.1.1")), DnsBackupEntry(9, DnsBackupEntry.Family.IPV6, listOf("2001:db8::1"))),
        )
        assertFalse(script.contains("-InterfaceIndex 9 -ResetServerAddresses"))
    }
}
