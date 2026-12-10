package com.seventeenpi.desktop.dns

import com.seventeenpi.engine.dns.DnsFilter
import com.seventeenpi.engine.dns.DnsMessage
import com.seventeenpi.engine.dns.DnsQuery
import com.seventeenpi.engine.dns.DnsVerdict
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Counters only — no domain names are kept anywhere. */
data class DnsStats(val blocked: Long, val safeSearch: Long, val forwarded: Long, val failed: Long)

/**
 * Local DNS filter for desktop platforms. Listens on the given loopback addresses and applies the
 * same [DnsFilter] as the Android VPN: block list → sinkhole, Safe Search → strict endpoints,
 * everything else forwarded unchanged to [upstream].
 */
class DnsProxyServer(
    private val listen: List<InetSocketAddress>,
    filter: DnsFilter,
    private val upstream: UpstreamClient,
    workerThreads: Int = 8,
) : AutoCloseable {

    private val filterRef = AtomicReference(filter)
    private val workers: ExecutorService = Executors.newFixedThreadPool(workerThreads) { r ->
        Thread(r, "17pi-dns-worker").apply { isDaemon = true }
    }
    private val sockets = ArrayList<DatagramSocket>()
    private val threads = ArrayList<Thread>()
    @Volatile private var running = false

    private val blocked = AtomicLong()
    private val safe = AtomicLong()
    private val forwarded = AtomicLong()
    private val failed = AtomicLong()

    val stats: DnsStats get() = DnsStats(blocked.get(), safe.get(), forwarded.get(), failed.get())

    /** Actual bound addresses (useful when port 0 was requested). */
    val boundAddresses: List<InetSocketAddress>
        get() = sockets.map { InetSocketAddress(it.localAddress, it.localPort) }

    /** Swap the filter at runtime (e.g. after the user edits the block list). */
    fun updateFilter(f: DnsFilter) = filterRef.set(f)

    @Synchronized
    fun start(): DnsProxyServer {
        check(!running) { "already running" }
        running = true
        for (addr in listen) {
            val s = DatagramSocket(null as java.net.SocketAddress?).apply {
                reuseAddress = false
                bind(addr)
            }
            sockets += s
            threads += Thread({ receiveLoop(s) }, "17pi-dns-listen-${addr.port}").apply {
                isDaemon = true
                start()
            }
        }
        return this
    }

    private fun receiveLoop(socket: DatagramSocket) {
        val buf = ByteArray(4096)
        while (running) {
            val p = DatagramPacket(buf, buf.size)
            try {
                socket.receive(p)
            } catch (e: SocketException) {
                if (!running) return else continue
            }
            val data = buf.copyOf(p.length)
            val client = p.socketAddress
            try {
                workers.execute { handle(socket, data, client) }
            } catch (_: RejectedExecutionException) {
                return
            }
        }
    }

    private fun handle(socket: DatagramSocket, data: ByteArray, client: java.net.SocketAddress) {
        val query = DnsMessage.parseQuery(data) ?: return // not a valid query: ignore silently
        val response = respond(query, data)
        try {
            socket.send(DatagramPacket(response, response.size, client))
        } catch (_: Exception) {
            // client went away
        }
    }

    internal fun respond(query: DnsQuery, raw: ByteArray): ByteArray =
        when (val v = filterRef.get().evaluate(query)) {
            is DnsVerdict.Block -> {
                blocked.incrementAndGet()
                DnsMessage.buildBlockedResponse(query)
            }
            is DnsVerdict.SafeSearch -> {
                val addrs = upstream.resolveA(v.target)
                if (addrs.isNotEmpty()) {
                    safe.incrementAndGet()
                    DnsMessage.buildResponse(query, ipv4Answers = addrs, ttlSeconds = 300)
                } else {
                    failed.incrementAndGet()
                    DnsMessage.buildResponse(query, rcode = RCODE_SERVFAIL) // fail closed
                }
            }
            DnsVerdict.Forward -> {
                val r = upstream.forward(raw)
                if (r != null) {
                    forwarded.incrementAndGet()
                    r
                } else {
                    failed.incrementAndGet()
                    DnsMessage.buildResponse(query, rcode = RCODE_SERVFAIL)
                }
            }
        }

    @Synchronized
    override fun close() {
        if (!running) return
        running = false
        sockets.forEach { runCatching { it.close() } }
        workers.shutdown()
        workers.awaitTermination(2, TimeUnit.SECONDS)
        threads.forEach { it.join(1_000) }
        sockets.clear()
        threads.clear()
    }

    companion object {
        const val RCODE_SERVFAIL = 2
    }
}
