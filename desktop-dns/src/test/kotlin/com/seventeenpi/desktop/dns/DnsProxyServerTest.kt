package com.seventeenpi.desktop.dns

import com.seventeenpi.engine.DomainMatcher
import com.seventeenpi.engine.dns.DnsFilter
import com.seventeenpi.engine.dns.DnsMessage
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class DnsProxyServerTest {

    /** A fake resolver: answers every A query with 10.0.0.42, safe-search hosts with 10.9.9.9. */
    private class FakeUpstream(val wrongId: Boolean = false) : AutoCloseable {
        val socket = DatagramSocket(InetSocketAddress(InetAddress.getLoopbackAddress(), 0))
        @Volatile var received = 0
        private val t = Thread {
            val buf = ByteArray(4096)
            while (!socket.isClosed) {
                val p = DatagramPacket(buf, buf.size)
                try { socket.receive(p) } catch (e: Exception) { return@Thread }
                received++
                val q = DnsMessage.parseQuery(buf.copyOf(p.length)) ?: continue
                val ip = if (q.name.startsWith("forcesafesearch") || q.name.startsWith("restrict")) byteArrayOf(10, 9, 9, 9) else byteArrayOf(10, 0, 0, 42)
                val resp = DnsMessage.buildResponse(q, ipv4Answers = listOf(ip))
                if (wrongId) resp[0] = (resp[0].toInt() xor 0x55).toByte()
                socket.send(DatagramPacket(resp, resp.size, p.socketAddress))
            }
        }.apply { isDaemon = true; start() }
        val port get() = socket.localPort
        override fun close() = socket.close()
    }

    private lateinit var upstream: FakeUpstream
    private lateinit var server: DnsProxyServer

    private val matcher = DomainMatcher(listOf("adult.example", "blocked.test"), listOf("health.adult.example"))

    private fun startServer(up: UpstreamClient, safeSearch: Boolean = true) =
        DnsProxyServer(
            listOf(InetSocketAddress(InetAddress.getLoopbackAddress(), 0)),
            DnsFilter(matcher, safeSearch), up,
        ).start()

    @Before fun setUp() {
        upstream = FakeUpstream()
        server = startServer(UpstreamClient.of(listOf("127.0.0.1"), upstream.port, timeoutMs = 800))
    }

    @After fun tearDown() {
        server.close()
        upstream.close()
    }

    private fun ask(name: String, id: Int = 0x1234, type: Int = DnsMessage.TYPE_A, srv: DnsProxyServer = server): ByteArray? {
        DatagramSocket().use { s ->
            s.soTimeout = 2_000
            val q = DnsMessage.buildQuery(id, name, type)
            s.send(DatagramPacket(q, q.size, srv.boundAddresses.first()))
            val buf = ByteArray(4096)
            val p = DatagramPacket(buf, buf.size)
            return try { s.receive(p); buf.copyOf(p.length) } catch (e: SocketTimeoutException) { null }
        }
    }

    private fun rcode(r: ByteArray) = r[3].toInt() and 0xF
    private fun id(r: ByteArray) = ((r[0].toInt() and 0xFF) shl 8) or (r[1].toInt() and 0xFF)

    @Test fun blockedDomainGetsSinkholeWithoutContactingUpstream() {
        val r = ask("www.adult.example")!!
        assertEquals(0x1234, id(r))
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), DnsMessage.parseARecords(r).single())
        assertEquals(0, upstream.received)
        assertEquals(1, server.stats.blocked)
    }

    @Test fun ordinaryDomainIsForwardedUnchanged() {
        val r = ask("wikipedia.org", id = 0x0BEE)!!
        assertEquals(0x0BEE, id(r))
        assertArrayEquals(byteArrayOf(10, 0, 0, 42), DnsMessage.parseARecords(r).single())
        assertEquals(1, server.stats.forwarded)
    }

    @Test fun allowListOverridesBlockList() {
        val r = ask("health.adult.example")!!
        assertArrayEquals(byteArrayOf(10, 0, 0, 42), DnsMessage.parseARecords(r).single())
    }

    @Test fun safeSearchPointsGoogleAndYoutubeToStrictHosts() {
        assertArrayEquals(byteArrayOf(10, 9, 9, 9), DnsMessage.parseARecords(ask("www.google.com")!!).single())
        assertArrayEquals(byteArrayOf(10, 9, 9, 9), DnsMessage.parseARecords(ask("www.youtube.com")!!).single())
        assertEquals(2, server.stats.safeSearch)
    }

    @Test fun safeSearchCanBeDisabled() {
        val s2 = startServer(UpstreamClient.of(listOf("127.0.0.1"), upstream.port, 800), safeSearch = false)
        try {
            assertArrayEquals(byteArrayOf(10, 0, 0, 42), DnsMessage.parseARecords(ask("www.google.com", srv = s2)!!).single())
        } finally { s2.close() }
    }

    @Test fun deadUpstreamFailsClosedWithServfail() {
        val deadPort = DatagramSocket().use { it.localPort } // nothing listens here any more
        val s2 = startServer(UpstreamClient.of(listOf("127.0.0.1"), deadPort, 300))
        try {
            assertEquals(DnsProxyServer.RCODE_SERVFAIL, rcode(ask("wikipedia.org", srv = s2)!!))
            // Safe search must not silently fall back to the normal Google answer.
            val g = ask("www.google.com", srv = s2)!!
            assertEquals(DnsProxyServer.RCODE_SERVFAIL, rcode(g))
            assertTrue(DnsMessage.parseARecords(g).isEmpty())
        } finally { s2.close() }
    }

    @Test fun spoofedUpstreamAnswerWithWrongIdIsRejected() {
        FakeUpstream(wrongId = true).use { bad ->
            val s2 = startServer(UpstreamClient.of(listOf("127.0.0.1"), bad.port, 300))
            try {
                assertEquals(DnsProxyServer.RCODE_SERVFAIL, rcode(ask("wikipedia.org", srv = s2)!!))
            } finally { s2.close() }
        }
    }

    @Test fun garbageIsIgnoredAndServerKeepsWorking() {
        DatagramSocket().use { s ->
            s.soTimeout = 400
            val junk = byteArrayOf(1, 2, 3, 4, 5)
            s.send(DatagramPacket(junk, junk.size, server.boundAddresses.first()))
            val buf = ByteArray(512)
            val got = try { s.receive(DatagramPacket(buf, buf.size)); true } catch (e: SocketTimeoutException) { false }
            assertTrue("garbage must not be answered", !got)
        }
        assertArrayEquals(byteArrayOf(10, 0, 0, 42), DnsMessage.parseARecords(ask("example.org")!!).single())
    }

    @Test fun manyParallelQueriesAreAllAnswered() {
        val pool = Executors.newFixedThreadPool(16)
        try {
            val results = (0 until 64).map { i ->
                pool.submit(Callable { ask(if (i % 2 == 0) "x$i.blocked.test" else "site$i.example.org", id = i) })
            }.map { it.get() }
            results.forEachIndexed { i, r ->
                r!!
                assertEquals(i, id(r))
                val expected = if (i % 2 == 0) byteArrayOf(0, 0, 0, 0) else byteArrayOf(10, 0, 0, 42)
                assertArrayEquals(expected, DnsMessage.parseARecords(r).single())
            }
            assertEquals(32, server.stats.blocked)
            assertEquals(32, server.stats.forwarded)
        } finally { pool.shutdownNow() }
    }

    @Test fun filterCanBeUpdatedLive() {
        assertArrayEquals(byteArrayOf(10, 0, 0, 42), DnsMessage.parseARecords(ask("newsite.example")!!).single())
        server.updateFilter(DnsFilter(DomainMatcher(listOf("newsite.example")), true))
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), DnsMessage.parseARecords(ask("newsite.example")!!).single())
    }

    @Test fun closeReleasesThePort() {
        val addr = server.boundAddresses.first()
        server.close()
        DatagramSocket(addr).close() // would throw if still bound
        assertNull(null)
    }
}
