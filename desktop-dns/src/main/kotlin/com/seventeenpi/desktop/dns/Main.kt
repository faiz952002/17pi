package com.seventeenpi.desktop.dns

import com.seventeenpi.engine.DomainMatcher
import com.seventeenpi.engine.dns.DnsFilter
import com.seventeenpi.engine.dns.DnsMessage
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.system.exitProcess

private const val USAGE = """17pi DNS filter (Windows website protection)

Usage:
  seventeenpi-dns run       [--port 53] [--listen 127.0.0.1,::1] [--upstream family|standard|IP,IP]
                     [--blocklist FILE]... [--allow DOMAIN]... [--no-safe-search]
  seventeenpi-dns configure   Point this PC's network adapters at the filter (Administrator)
  seventeenpi-dns restore     Put the previous DNS settings back (Administrator)
  seventeenpi-dns check DOMAIN [--blocklist FILE]...   Show what the filter would do (no network)

Only counts are kept. Domain names are never logged or stored."""

fun main(args: Array<String>) {
    if (args.isEmpty() || args[0] in setOf("-h", "--help", "help")) {
        println(USAGE); return
    }
    val opts = Options.parse(args.drop(1))
    when (args[0]) {
        "run" -> run(opts)
        "check" -> check(opts)
        "configure" -> WindowsDnsConfigurator().apply().fold(
            { println("DNS now points to the 17pi filter. Keep `seventeenpi-dns run` (or the service) running.") },
            { System.err.println(it.message); exitProcess(1) },
        )
        "restore" -> WindowsDnsConfigurator().restore().fold(
            { println("Previous DNS settings restored.") },
            { System.err.println(it.message); exitProcess(1) },
        )
        else -> { System.err.println(USAGE); exitProcess(2) }
    }
}

data class Options(
    val port: Int = 53,
    val listen: List<String> = listOf("127.0.0.1", "::1"),
    val upstream: List<String> = UpstreamPreset.FAMILY.servers,
    val blocklists: List<File> = emptyList(),
    val allow: List<String> = emptyList(),
    val safeSearch: Boolean = true,
    val positional: List<String> = emptyList(),
) {
    companion object {
        fun parse(args: List<String>): Options {
            var o = Options()
            val it = args.iterator()
            val pos = ArrayList<String>()
            while (it.hasNext()) {
                when (val a = it.next()) {
                    "--port" -> o = o.copy(port = it.next().toInt().also { p -> require(p in 1..65535) { "bad port" } })
                    "--listen" -> o = o.copy(listen = it.next().split(',').map(String::trim))
                    "--upstream" -> o = o.copy(upstream = when (val u = it.next()) {
                        "family" -> UpstreamPreset.FAMILY.servers
                        "standard" -> UpstreamPreset.STANDARD.servers
                        else -> u.split(',').map(String::trim).onEach { s ->
                            require(WindowsDnsConfigurator.isIpLiteral(s)) { "upstream must be an IP address: $s" }
                        }
                    })
                    "--blocklist" -> o = o.copy(blocklists = o.blocklists + File(it.next()))
                    "--allow" -> o = o.copy(allow = o.allow + it.next())
                    "--no-safe-search" -> o = o.copy(safeSearch = false)
                    else -> pos += a
                }
            }
            return o.copy(positional = pos)
        }
    }
}

fun buildMatcher(o: Options): DomainMatcher {
    val domains = ArrayList<String>()
    Options::class.java.getResourceAsStream("/seed.txt")?.bufferedReader()?.useLines { domains += DomainMatcher.parseList(it) }
    for (f in o.blocklists) f.bufferedReader().useLines { domains += DomainMatcher.parseList(it) }
    return DomainMatcher(domains, o.allow)
}

private fun run(o: Options) {
    val matcher = buildMatcher(o)
    val upstream = UpstreamClient.of(o.upstream)
    val listen = o.listen.map { InetSocketAddress(InetAddress.getByName(it), o.port) }
    val server = try {
        DnsProxyServer(listen, DnsFilter(matcher, o.safeSearch), upstream).start()
    } catch (e: Exception) {
        System.err.println("Could not listen on port ${o.port}: ${e.message}. Port 53 needs Administrator rights and must be free.")
        exitProcess(1)
    }
    println("17pi DNS filter running on ${server.boundAddresses.joinToString()} | ${matcher.blockedCount} blocked domains | Safe Search ${if (o.safeSearch) "on" else "off"}")
    Runtime.getRuntime().addShutdownHook(Thread {
        val s = server.stats
        server.close()
        println("Stopped. blocked=${s.blocked} safeSearch=${s.safeSearch} forwarded=${s.forwarded} failed=${s.failed}")
    })
    Thread.currentThread().join()
}

private fun check(o: Options) {
    val host = o.positional.firstOrNull() ?: run { System.err.println(USAGE); exitProcess(2) }
    val filter = DnsFilter(buildMatcher(o), o.safeSearch)
    val q = DnsMessage.parseQuery(DnsMessage.buildQuery(1, host, DnsMessage.TYPE_A))
        ?: run { System.err.println("Not a valid domain: $host"); exitProcess(2) }
    println("$host -> ${filter.evaluate(q)}")
}
