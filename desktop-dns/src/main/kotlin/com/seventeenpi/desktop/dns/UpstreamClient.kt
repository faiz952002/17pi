package com.seventeenpi.desktop.dns

import com.seventeenpi.engine.dns.DnsMessage
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/** Upstream resolver presets — identical to the Android app's Settings choices. */
enum class UpstreamPreset(val label: String, val servers: List<String>) {
    FAMILY("Cloudflare for Families (adds a second adult-content filter)", listOf("1.1.1.3", "1.0.0.3")),
    STANDARD("Cloudflare (no extra filtering)", listOf("1.1.1.1", "1.0.0.1")),
}

/**
 * Forwards allowed queries to the selected resolver over UDP.
 * Responses whose ID or source does not match the query are discarded (basic anti-spoofing).
 */
class UpstreamClient(
    private val servers: List<InetSocketAddress>,
    private val timeoutMs: Int = 3_000,
) {
    private val random = SecureRandom()
    private val safeCache = ConcurrentHashMap<String, Pair<Long, List<ByteArray>>>()

    fun forward(query: ByteArray): ByteArray? {
        if (query.size < 2) return null
        val expectedId = ((query[0].toInt() and 0xFF) shl 8) or (query[1].toInt() and 0xFF)
        for (server in servers) {
            try {
                DatagramSocket().use { socket ->
                    socket.soTimeout = timeoutMs
                    socket.send(DatagramPacket(query, query.size, server))
                    val deadline = System.currentTimeMillis() + timeoutMs
                    val buf = ByteArray(4096)
                    while (System.currentTimeMillis() < deadline) {
                        val p = DatagramPacket(buf, buf.size)
                        socket.receive(p)
                        if (p.length < 12) continue
                        if (p.address != server.address || p.port != server.port) continue
                        val id = ((buf[0].toInt() and 0xFF) shl 8) or (buf[1].toInt() and 0xFF)
                        if (id != expectedId || (buf[2].toInt() and 0x80) == 0) continue
                        return buf.copyOf(p.length)
                    }
                }
            } catch (_: SocketTimeoutException) {
                // try the next server
            } catch (_: Exception) {
                // try the next server
            }
        }
        return null
    }

    /** A records of a safe-search hostname, cached for 10 minutes. Empty on failure. */
    fun resolveA(host: String): List<ByteArray> {
        val now = System.currentTimeMillis()
        safeCache[host]?.let { (at, addrs) -> if (now - at < CACHE_MS && addrs.isNotEmpty()) return addrs }
        val q = DnsMessage.buildQuery(random.nextInt(0x10000), host, DnsMessage.TYPE_A)
        val resp = forward(q) ?: return emptyList()
        val addrs = DnsMessage.parseARecords(resp)
        if (addrs.isNotEmpty()) safeCache[host] = now to addrs
        return addrs
    }

    companion object {
        private const val CACHE_MS = 10 * 60 * 1000L

        fun of(addresses: List<String>, port: Int = 53, timeoutMs: Int = 3_000) =
            UpstreamClient(addresses.map { InetSocketAddress(InetAddress.getByName(it), port) }, timeoutMs)
    }
}
