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

        /** Points every connected adapter at the loopback filter (IPv4 and IPv6) and clears the cache. */
        const val APPLY_SCRIPT =
            "\$ErrorActionPreference = 'Stop'; " +
                "Get-NetAdapter | Where-Object Status -eq 'Up' | ForEach-Object { " +
                "Set-DnsClientServerAddress -InterfaceIndex \$_.ifIndex -ServerAddresses ('127.0.0.1','::1') }; " +
                "Clear-DnsClientCache"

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
         * Per interface: if both families had no manual servers → reset to automatic (DHCP);
         * otherwise set the saved servers. Our own loopback entries are never restored.
         */
        fun buildRestoreScript(entries: List<DnsBackupEntry>): String {
            val sb = StringBuilder("\$ErrorActionPreference = 'Continue'; ")
            entries.groupBy { it.interfaceIndex }.toSortedMap().forEach { (index, list) ->
                val servers = list.flatMap { it.servers }.filter { it != "127.0.0.1" && it != "::1" && isIpLiteral(it) }
                if (servers.isEmpty()) {
                    sb.append("Set-DnsClientServerAddress -InterfaceIndex $index -ResetServerAddresses; ")
                } else {
                    val quoted = servers.joinToString(",") { "'$it'" }
                    sb.append("Set-DnsClientServerAddress -InterfaceIndex $index -ServerAddresses ($quoted); ")
                }
            }
            sb.append("Clear-DnsClientCache")
            return sb.toString()
        }

        fun runPowerShell(script: String): Result<String> = runCatching {
            check(System.getProperty("os.name").startsWith("Windows")) { "Only available on Windows" }
            val p = ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", script)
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
