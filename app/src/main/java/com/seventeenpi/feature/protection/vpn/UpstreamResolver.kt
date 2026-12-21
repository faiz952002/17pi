package com.seventeenpi.feature.protection.vpn

import android.net.VpnService
import com.seventeenpi.engine.dns.DnsMessage
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Sends allowed DNS queries to the user-selected resolver over sockets that are
 * explicitly excluded from the VPN (protect()), so they cannot loop back into it.
 */
class UpstreamResolver(
    private val service: VpnService,
    serverAddresses: List<String>,
) {
    private val servers: List<InetAddress> = serverAddresses.map { InetAddress.getByName(it) } // literal IPs, no lookup
    private val safeCache = ConcurrentHashMap<String, Pair<Long, List<ByteArray>>>()

    /**
     * Sends [query] to the chosen resolver and returns its answer. A reply is accepted only if it comes
     * from that server's port 53 and really answers this query (ID, flags and question match), so stray
     * or spoofed packets are ignored. Each query uses a fresh socket (random source port).
     */
    fun forward(query: ByteArray): ByteArray? {
        for (server in servers) {
            try {
                DatagramSocket().use { socket ->
                    if (!service.protect(socket)) return@use
                    socket.send(DatagramPacket(query, query.size, server, 53))
                    val deadline = System.currentTimeMillis() + TIMEOUT_MS
                    val buf = ByteArray(4096)
                    while (true) {
                        val left = deadline - System.currentTimeMillis()
                        if (left <= 0) break
                        socket.soTimeout = left.toInt()
                        val resp = DatagramPacket(buf, buf.size)
                        socket.receive(resp)
                        if (resp.address != server || resp.port != 53) continue
                        val answer = buf.copyOf(resp.length)
                        if (DnsMessage.isResponseTo(query, answer)) return answer
                    }
                }
            } catch (_: Exception) {
                // timeout or network error: try the next server
            }
        }
        return null
    }

    /** Resolves a safe-search hostname (e.g. forcesafesearch.google.com) with a 10-minute cache. */
    fun resolveSafeTarget(host: String): List<ByteArray> {
        val now = System.currentTimeMillis()
        safeCache[host]?.let { (at, addrs) -> if (now - at < CACHE_MS && addrs.isNotEmpty()) return addrs }
        val resp = forward(DnsMessage.buildQuery(Random.nextInt(0, 0xFFFF), host, DnsMessage.TYPE_A)) ?: return emptyList()
        val addrs = DnsMessage.parseARecords(resp)
        if (addrs.isNotEmpty()) safeCache[host] = now to addrs
        return addrs
    }

    companion object {
        private const val TIMEOUT_MS = 3_000
        private const val CACHE_MS = 10 * 60 * 1000L
    }
}
