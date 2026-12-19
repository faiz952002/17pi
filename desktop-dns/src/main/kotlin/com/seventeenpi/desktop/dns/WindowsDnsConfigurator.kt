package com.seventeenpi.desktop.dns

import java.io.File
import java.util.concurrent.TimeUnit

/** One line of the saved DNS settings: interface, address family, servers ("" = automatic/DHCP). */
data class DnsBackupEntry(val interfaceIndex: Int, val family: Family, val servers: List<String>) {
    enum class Family(val code: Int) { IPV4(2), IPV6(23) }
}

/**
 * Points Windows network adapters at the local 17π DNS filter, and restores the previous
 * settings. Uses the built-in DnsClient PowerShell cmdlets; needs Administrator rights.
 *
 * The scripts are generated from validated values only (interface indexes are integers and
 * addresses must parse as IP literals), so nothing user-controlled is ever spliced into a command.
 */
class WindowsDnsConfigurator(
    private val backupFile: File = defaultBackupFile(),
    private val runner: (String) -> Result<String> = ::runPowerShell,
) {

    /** True if 17π changed DNS settings and has not restored them yet. */
    fun hasBackup(): Boolean = backupFile.exists()

    /** Saves current DNS settings (only if no backup exists yet), then points active adapters at 17π. */
    fun apply(): Result<Unit> = runCatching {
        if (!backupFile.exists()) {
            val out = runner(SNAPSHOT_SCRIPT).getOrThrow()
            val entries = parseBackup(out.lineSequence())
            backupFile.parentFile?.mkdirs()
            backupFile.writeText(serialize(entries))
        }
        runner(APPLY_SCRIPT).getOrThrow()
        Unit
    }

    /** Restores the saved settings and deletes the backup. Safe to call when nothing was applied. */
    fun restore(): Result<Unit> = runCatching {
        if (!backupFile.exists()) {
            runner(RESET_LOOPBACK_SCRIPT).getOrThrow()
            return@runCatching
        }
        val entries = parseBackup(backupFile.readLines().asSequence())
        runner(buildRestoreScript(entries)).getOrThrow()
        backupFile.delete()
    }

    companion object {
        private val IPV4 = Regex("""^(25[0-5]|2[0-4]\d|1?\d?\d)(\.(25[0-5]|2[0-4]\d|1?\d?\d)){3}$""")
        private val IPV6 = Regex("""^[0-9A-Fa-f:]{2,39}(%\d+)?$""")

        fun isIpLiteral(s: String) = IPV4.matches(s) || (s.contains(':') && IPV6.matches(s))

        fun defaultBackupFile(): File {
            val base = System.getenv("ProgramData") ?: System.getProperty("user.home")
            return File(base, "17pi/dns-backup.txt")
        }

        /** Prints "index|family|addr,addr" for every adapter. */
        const val SNAPSHOT_SCRIPT =
            "Get-DnsClientServerAddress | ForEach-Object { '{0}|{1}|{2}' -f \$_.InterfaceIndex, \$_.AddressFamily, (\$_.ServerAddresses -join ',') }"

        /**
         * Points every connected IP interface (except loopback) at the filter, IPv4 and IPv6.
         * Interfaces that have no DNS client settings are skipped individually; it fails only if
         * no interface at all could be configured.
         */
        const val APPLY_SCRIPT =
            "\$ErrorActionPreference = 'Stop'; \$n = 0; " +
                "\$ids = Get-NetIPInterface -ConnectionState Connected | Where-Object { \$_.InterfaceAlias -notlike 'Loopback*' } | " +
                "Select-Object -ExpandProperty InterfaceIndex -Unique; " +
                "foreach (\$i in \$ids) { try { Set-DnsClientServerAddress -InterfaceIndex \$i -ServerAddresses ('127.0.0.1','::1'); \$n++ } " +
                "catch { Write-Warning \"Skipped interface \$i\" } }; " +
                "if (\$n -eq 0) { throw 'No connected network interface could be configured' }; " +
                "Write-Output \"Configured \$n interface(s)\"; Clear-DnsClientCache"

        /** Fallback when no backup exists: return adapters that still point at 17π to automatic DNS. */
        const val RESET_LOOPBACK_SCRIPT =
            "Get-DnsClientServerAddress | Where-Object { \$_.ServerAddresses -contains '127.0.0.1' -or \$_.ServerAddresses -contains '::1' } | " +
                "ForEach-Object { Set-DnsClientServerAddress -InterfaceIndex \$_.InterfaceIndex -ResetServerAddresses }; Clear-DnsClientCache"

        fun parseBackup(lines: Sequence<String>): List<DnsBackupEntry> = lines.mapNotNull { line ->
            val parts = line.trim().split('|')
            if (parts.size != 3) return@mapNotNull null
            val index = parts[0].toIntOrNull()?.takeIf { it >= 0 } ?: return@mapNotNull null
            val family = when (parts[1].trim()) {
                "2", "IPv4", "InterNetwork" -> DnsBackupEntry.Family.IPV4
                "23", "IPv6", "InterNetworkV6" -> DnsBackupEntry.Family.IPV6
                else -> return@mapNotNull null
            }
            val servers = parts[2].split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (!servers.all(::isIpLiteral)) return@mapNotNull null
            DnsBackupEntry(index, family, servers)
        }.toList()

        fun serialize(entries: List<DnsBackupEntry>): String =
            entries.joinToString("\n") { "${it.interfaceIndex}|${it.family.code}|${it.servers.joinToString(",")}" }

        /**
         * Per interface: if neither family had manual servers → back to automatic (DHCP);
         * otherwise exactly the saved servers. The backup is taken before 17π changes anything,
         * so it holds only the user's own settings and is restored unchanged.
         * Each interface is restored independently so one missing adapter cannot block the rest.
         */
        fun buildRestoreScript(entries: List<DnsBackupEntry>): String {
            val sb = StringBuilder("\$ErrorActionPreference = 'Continue'; ")
            entries.groupBy { it.interfaceIndex }.toSortedMap().forEach { (index, list) ->
                val servers = list.flatMap { it.servers }.filter(::isIpLiteral).distinct()
                val cmd = if (servers.isEmpty()) {
                    "Set-DnsClientServerAddress -InterfaceIndex $index -ResetServerAddresses"
                } else {
                    val set = "Set-DnsClientServerAddress -InterfaceIndex $index -ServerAddresses (${servers.joinToString(",") { "'$it'" }})"
                    // Setting servers only changes the families listed. If one family had no saved servers
                    // (often IPv6), reset it to automatic first, or it would stay pointed at 17π (::1).
                    val familyWithoutServers = DnsBackupEntry.Family.entries.any { f -> list.none { it.family == f && it.servers.isNotEmpty() } }
                    if (familyWithoutServers) "Set-DnsClientServerAddress -InterfaceIndex $index -ResetServerAddresses -ErrorAction Stop; $set" else set
                }
                sb.append("try { $cmd -ErrorAction Stop } catch { Write-Warning 'Could not restore interface $index' }; ")
            }
            // Adapters that appeared after the backup (new Wi-Fi, VPN) and were pointed at 17π have no
            // saved settings: return them to automatic DNS. Saved adapters are never touched here, so a
            // user's own loopback resolver stays as it was.
            val saved = entries.map { it.interfaceIndex }.distinct().sorted()
            sb.append("\$saved = @(${saved.joinToString(",")}); ")
            sb.append("Get-DnsClientServerAddress | Where-Object { (\$saved -notcontains \$_.InterfaceIndex) -and (\$_.ServerAddresses -contains '127.0.0.1' -or \$_.ServerAddresses -contains '::1') } | ")
            sb.append("ForEach-Object { try { Set-DnsClientServerAddress -InterfaceIndex \$_.InterfaceIndex -ResetServerAddresses -ErrorAction Stop } catch { Write-Warning 'Could not reset a new interface' } }; ")
            sb.append("Clear-DnsClientCache")
            return sb.toString()
        }

        fun encode(script: String): String =
            java.util.Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))

        fun runPowerShell(script: String): Result<String> = runCatching {
            check(System.getProperty("os.name").startsWith("Windows")) { "Only available on Windows" }
            // -EncodedCommand (Base64 of UTF-16LE) avoids every Windows command-line quoting problem.
            val p = ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encode(script))
                .redirectErrorStream(true)
                .start()
            val out = p.inputStream.bufferedReader().readText()
            if (!p.waitFor(60, TimeUnit.SECONDS)) {
                p.destroyForcibly()
                error("PowerShell timed out")
            }
            check(p.exitValue() == 0) { "PowerShell failed (exit ${p.exitValue()}). Run as Administrator.\n$out" }
            out
        }
    }
}
