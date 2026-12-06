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

    fun forward(query: ByteArray): ByteArray? {
        for (server in servers) {
            try {
                DatagramSocket().use { socket ->
                    if (!service.protect(socket)) return@use
                    socket.soTimeout = TIMEOUT_MS
                    socket.send(DatagramPacket(query, query.size, server, 53))
                    val buf = ByteArray(4096)
                    val resp = DatagramPacket(buf, buf.size)
                    socket.receive(resp)
                    return buf.copyOf(resp.length)
                }
            } catch (_: Exception) {
                // try the next server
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
