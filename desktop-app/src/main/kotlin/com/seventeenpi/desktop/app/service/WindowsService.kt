package com.seventeenpi.desktop.app.service

import com.seventeenpi.desktop.app.core.DnsSettings
import com.seventeenpi.desktop.app.core.RunningFilter
import com.seventeenpi.desktop.dns.DnsProxyServer
import com.seventeenpi.desktop.dns.UpstreamClient
import com.seventeenpi.desktop.dns.UpstreamPreset
import com.seventeenpi.desktop.dns.WindowsDnsConfigurator
import com.seventeenpi.engine.DomainMatcher
import com.seventeenpi.engine.dns.DnsFilter
import com.sun.jna.platform.win32.Advapi32
import com.sun.jna.platform.win32.Winsvc
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/*
 * Phase 2.5 — website protection as a Windows service ("17pi Website Protection").
 * Runs as LocalSystem from boot, before anyone signs in, with no window. Same filter as the app.
 */

/** The DNS filter used by both the app and the service. */
object DnsFilterFactory {
    fun start(safeSearch: Boolean, upstream: UpstreamPreset): RunningFilter {
        val domains = ArrayList<String>()
        DnsFilterFactory::class.java.getResourceAsStream("/seed.txt")?.bufferedReader()?.useLines { domains += DomainMatcher.parseList(it) }
        val listen = listOf("127.0.0.1", "::1").map { InetSocketAddress(InetAddress.getByName(it), 53) }
        val server = DnsProxyServer(listen, DnsFilter(DomainMatcher(domains), safeSearch), UpstreamClient.of(upstream.servers)).start()
        return object : RunningFilter {
            override val stats get() = server.stats
            override fun close() = server.close()
        }
    }

    fun dnsSettings(configurator: WindowsDnsConfigurator = WindowsDnsConfigurator()) = object : DnsSettings {
        override fun apply() = configurator.apply()
        override fun restore() = configurator.restore()
        override fun hasBackup() = configurator.hasBackup()
    }
}

/** A small log with events only (start, stop, errors). Never domain names. */
object ServiceLog {
    fun write(line: String) = runCatching {
        val f = ServicePaths.log()
        f.parentFile?.mkdirs()
        if (f.length() > 256 * 1024) f.writeText("")
        f.appendText("${LocalDateTime.now().withNano(0)} $line\n")
    }
}

/** The process side of the service: talks to the Windows Service Control Manager. */
object WindowsServiceHost {
    const val NAME = "SeventeenPiDns"

    private const val STOPPED = 1
    private const val START_PENDING = 2
    private const val STOP_PENDING = 3
    private const val RUNNING = 4
    private const val ACCEPT_STOP = 0x1
    private const val ACCEPT_SHUTDOWN = 0x4
    private const val CONTROL_STOP = 1
    private const val CONTROL_SHUTDOWN = 5
    private const val WIN32_OWN_PROCESS = 0x10
    private const val ERROR_SERVICE_SPECIFIC = 1066

    private val stopRequested = CountDownLatch(1)
    @Volatile private var handle: Winsvc.SERVICE_STATUS_HANDLE? = null
    private var checkpoint = 0

    // Kept in fields so the callbacks are never garbage-collected while Windows holds them.
    private val handler = Winsvc.HandlerEx { control, _, _, _ ->
        ServiceLog.write("control $control received")
        if (control == CONTROL_STOP || control == CONTROL_SHUTDOWN) {
            report(STOP_PENDING, waitMs = 30_000)
            stopRequested.countDown()
        }
        0
    }
    private val serviceMain = Winsvc.SERVICE_MAIN_FUNCTION { _, _ -> serviceMain() }

    /** Called by `SeventeenPi.exe --service`. Blocks until the service stops. */
    fun run(): Int {
        val entry = Winsvc.SERVICE_TABLE_ENTRY()
        entry.lpServiceName = NAME
        entry.lpServiceProc = serviceMain
        @Suppress("UNCHECKED_CAST")
        val table = entry.toArray(2) as Array<Winsvc.SERVICE_TABLE_ENTRY>
        val ok = Advapi32.INSTANCE.StartServiceCtrlDispatcher(table)
        if (!ok) ServiceLog.write("not started by the Service Control Manager")
        return if (ok) 0 else 1
    }

    private fun serviceMain() {
        handle = Advapi32.INSTANCE.RegisterServiceCtrlHandlerEx(NAME, handler, null)
        report(START_PENDING, waitMs = 60_000)
        val cfg = ServiceConfig.read(ServicePaths.config())
        ServiceLog.write("starting (safeSearch=${cfg.safeSearch}, upstream=${cfg.upstream.name})")
        val protection = BackgroundProtection(
            dns = DnsFilterFactory.dnsSettings(),
            startFilter = { DnsFilterFactory.start(cfg.safeSearch, cfg.upstream) },
            statusFile = ServicePaths.status(),
        )
        try {
            protection.start()
        } catch (e: Throwable) {
            ServiceLog.write("failed to start: ${e.message}")
            report(STOPPED, exitCode = ERROR_SERVICE_SPECIFIC)
            return
        }
        // Safety net: if the JVM goes down any other way, DNS is still restored.
        val hook = Thread { if (stopRequested.count > 0L) { ServiceLog.write("JVM exiting: restoring DNS"); protection.stop() } }
        Runtime.getRuntime().addShutdownHook(hook)
        report(RUNNING)
        ServiceLog.write("running (dns applied=${protection.dnsApplied})")
        while (!stopRequested.await(5, TimeUnit.SECONDS)) {
            runCatching { protection.step() }.onFailure { ServiceLog.write("step error: ${it.message}") }
        }
        ServiceLog.write("stopping: restoring DNS")
        val restored = protection.stop()
        ServiceLog.write(if (restored.isSuccess) "stopped, DNS restored" else "stopped, DNS restore FAILED: ${restored.exceptionOrNull()?.message}")
        report(STOPPED)
    }

    @Synchronized
    private fun report(state: Int, waitMs: Int = 0, exitCode: Int = 0) {
        val h = handle ?: return
        val s = Winsvc.SERVICE_STATUS()
        s.dwServiceType = WIN32_OWN_PROCESS
        s.dwCurrentState = state
        s.dwControlsAccepted = if (state == RUNNING) ACCEPT_STOP or ACCEPT_SHUTDOWN else 0
        s.dwWin32ExitCode = exitCode
        s.dwServiceSpecificExitCode = if (exitCode == ERROR_SERVICE_SPECIFIC) 1 else 0
        s.dwWaitHint = waitMs
        s.dwCheckPoint = if (state == RUNNING || state == STOPPED) 0 else ++checkpoint
        Advapi32.INSTANCE.SetServiceStatus(h, s)
    }
}

/** Installs and removes the service. These need Administrator rights; the app asks Windows (UAC) for them. */
object ServiceInstaller {
    /** The installed app's own launcher, e.g. C:\Program Files\SeventeenPi\SeventeenPi.exe. */
    fun appExe(): File? {
        val candidates = listOfNotNull(
            System.getProperty("jpackage.app-path"),
            ProcessHandle.current().info().command().orElse(null),
        )
        return candidates.map(::File).firstOrNull { it.isFile && it.name.endsWith(".exe", ignoreCase = true) && !it.name.equals("java.exe", true) && !it.name.equals("javaw.exe", true) }
    }

    /** PowerShell single-quoted literal. */
    fun psQuote(s: String) = "'" + s.replace("'", "''") + "'"

    fun installScript(exe: File): String {
        val bin = psQuote("\"${exe.absolutePath}\" --service")
        return "\$ErrorActionPreference = 'Stop'; \$n = '${WindowsServiceHost.NAME}'; " +
            "\$old = Get-Service -Name \$n -ErrorAction SilentlyContinue; " +
            "if (\$old) { if (\$old.Status -ne 'Stopped') { Stop-Service -Name \$n -Force; \$old.WaitForStatus('Stopped', '00:00:30') }; sc.exe delete \$n | Out-Null; Start-Sleep -Seconds 2 }; " +
            "New-Service -Name \$n -BinaryPathName $bin -DisplayName '17pi Website Protection' " +
            "-Description 'Blocks explicit websites for this PC (17pi). Restores your DNS settings when stopped.' -StartupType Automatic | Out-Null; " +
            "sc.exe failure \$n reset= 86400 actions= restart/5000/restart/5000/restart/60000 | Out-Null; " +
            "Start-Service -Name \$n; Write-Output 'installed'"
    }

    const val UNINSTALL_SCRIPT =
        "\$ErrorActionPreference = 'Stop'; \$n = '${WindowsServiceHost.NAME}'; " +
            "\$s = Get-Service -Name \$n -ErrorAction SilentlyContinue; " +
            "if (\$s) { if (\$s.Status -ne 'Stopped') { Stop-Service -Name \$n -Force; \$s.WaitForStatus('Stopped', '00:00:45') }; sc.exe delete \$n | Out-Null }; " +
            "Write-Output 'removed'"

    const val QUERY_SCRIPT =
        "\$s = Get-Service -Name '${WindowsServiceHost.NAME}' -ErrorAction SilentlyContinue; if (\$s) { \$s.Status.ToString() } else { 'NotInstalled' }"

    /** `--install-service`: run elevated. Writes settings, (re)creates and starts the service. */
    fun install(cfg: ServiceConfig): Result<Unit> = runCatching {
        val exe = checkNotNull(appExe()) { "Run this from the installed 17pi app (SeventeenPi.exe)" }
        cfg.write(ServicePaths.config())
        WindowsDnsConfigurator.runPowerShell(installScript(exe)).getOrThrow()
        ServiceLog.write("service installed for ${exe.name}")
    }

    /** `--uninstall-service`: run elevated. Stops (which restores DNS) and deletes the service. */
    fun uninstall(): Result<Unit> = runCatching {
        WindowsDnsConfigurator.runPowerShell(UNINSTALL_SCRIPT).getOrThrow()
        // Safety net: if DNS still points at 17π (service crashed earlier), put it back now.
        val c = WindowsDnsConfigurator()
        if (c.hasBackup()) c.restore().getOrThrow()
        ServiceLog.write("service removed")
    }

    /** "Running", "Stopped", "NotInstalled", ... (no admin needed). */
    fun query(): String = WindowsDnsConfigurator.runPowerShell(QUERY_SCRIPT).map { it.trim() }.getOrDefault("Unknown")

    /** From the normal (non-admin) app: asks Windows for permission (UAC prompt), then runs [args]. */
    fun runElevated(args: List<String>): Result<Unit> = runCatching {
        val exe = checkNotNull(appExe()) { "Only available in the installed app" }
        require(args.all { Regex("^--[a-z-]+(=[A-Za-z]+)?$").matches(it) }) { "bad arguments" }
        val script = "\$p = Start-Process -FilePath ${psQuote(exe.absolutePath)} -ArgumentList @(${args.joinToString(",") { psQuote(it) }}) " +
            "-Verb RunAs -Wait -PassThru; exit \$p.ExitCode"
        WindowsDnsConfigurator.runPowerShell(script).getOrElse {
            throw IllegalStateException("Not done. Windows permission was refused or the step failed (see ${ServicePaths.log()}).")
        }
    }
}
