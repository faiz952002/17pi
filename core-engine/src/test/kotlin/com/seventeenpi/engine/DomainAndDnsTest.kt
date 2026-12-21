package com.seventeenpi.engine

import com.seventeenpi.engine.dns.DnsFilter
import com.seventeenpi.engine.dns.DnsMessage
import com.seventeenpi.engine.dns.DnsVerdict
import com.seventeenpi.engine.dns.Ipv4UdpPacket
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainAndDnsTest {

    private val matcher = DomainMatcher(
        blocked = listOf("blocked-example.test", "adult.example"),
        allowed = listOf("health.adult.example"),
    )

    @Test fun exactAndSubdomainsAreBlocked() {
        assertTrue(matcher.isBlocked("blocked-example.test"))
        assertTrue(matcher.isBlocked("www.blocked-example.test"))
        assertTrue(matcher.isBlocked("CDN.Blocked-Example.Test."))
    }

    @Test fun lookalikeAndOrdinarySitesAreAllowed() {
        assertFalse(matcher.isBlocked("notblocked-example.test"))
        assertFalse(matcher.isBlocked("wikipedia.org"))
        assertFalse(matcher.isBlocked("example"))
    }

    @Test fun allowListWins() {
        assertTrue(matcher.isBlocked("www.adult.example"))
        assertFalse(matcher.isBlocked("health.adult.example"))
    }

    @Test fun hostsFileParsing() {
        val parsed = DomainMatcher.parseList(
            sequenceOf("# comment", "", "0.0.0.0 a.example", "127.0.0.1 b.example # x", "c.example", "0.0.0.0 localhost", "bad host!"),
        )
        assertEquals(listOf("a.example", "b.example", "c.example"), parsed)
    }

    @Test fun safeSearchTargets() {
        assertEquals("forcesafesearch.google.com", SafeSearchRules.safeTargetFor("www.google.com"))
        assertEquals("forcesafesearch.google.com", SafeSearchRules.safeTargetFor("www.google.co.in"))
        assertNull(SafeSearchRules.safeTargetFor("mail.google.com"))
        assertEquals("restrict.youtube.com", SafeSearchRules.safeTargetFor("m.youtube.com"))
        assertEquals("strict.bing.com", SafeSearchRules.safeTargetFor("www.bing.com"))
        assertNull(SafeSearchRules.safeTargetFor("example.com"))
    }

    @Test fun dnsQueryRoundTrip() {
        val q = DnsMessage.buildQuery(0x1234, "WWW.Adult.Example", DnsMessage.TYPE_A)
        val parsed = DnsMessage.parseQuery(q)
        assertNotNull(parsed)
        parsed!!
        assertEquals(0x1234, parsed.id)
        assertEquals("www.adult.example", parsed.name)
        assertEquals(DnsMessage.TYPE_A, parsed.type)
        assertTrue(parsed.recursionDesired)
    }

    @Test fun blockedResponseIsSinkhole() {
        val q = DnsMessage.parseQuery(DnsMessage.buildQuery(7, "adult.example", DnsMessage.TYPE_A))!!
        val resp = DnsMessage.buildBlockedResponse(q)
        assertEquals(7, ((resp[0].toInt() and 0xFF) shl 8) or (resp[1].toInt() and 0xFF))
        assertTrue((resp[2].toInt() and 0x80) != 0) // QR bit
        val answers = DnsMessage.parseARecords(resp)
        assertEquals(1, answers.size)
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), answers[0])
    }

    @Test fun responsesAreRejectedAsQueries() {
        val q = DnsMessage.parseQuery(DnsMessage.buildQuery(9, "a.example", DnsMessage.TYPE_A))!!
        assertNull(DnsMessage.parseQuery(DnsMessage.buildBlockedResponse(q)))
    }

    @Test fun malformedQueriesAreRejected() {
        assertNull(DnsMessage.parseQuery(ByteArray(5)))
        val q = DnsMessage.buildQuery(1, "a.example", DnsMessage.TYPE_A)
        assertNull(DnsMessage.parseQuery(q.copyOf(q.size - 3)))
    }

    @Test fun safeSearchResponseCarriesAddresses() {
        val q = DnsMessage.parseQuery(DnsMessage.buildQuery(3, "www.google.com", DnsMessage.TYPE_A))!!
        val ip = byteArrayOf(10, 1, 2, 3)
        val resp = DnsMessage.buildResponse(q, ipv4Answers = listOf(ip))
        assertArrayEquals(ip, DnsMessage.parseARecords(resp).single())
        // AAAA queries get an empty NOERROR answer so clients fall back to IPv4.
        val q6 = DnsMessage.parseQuery(DnsMessage.buildQuery(4, "www.google.com", DnsMessage.TYPE_AAAA))!!
        assertTrue(DnsMessage.parseARecords(DnsMessage.buildResponse(q6, ipv4Answers = listOf(ip))).isEmpty())
    }

    @Test fun dnsFilterVerdicts() {
        val f = DnsFilter(matcher, safeSearchEnabled = true)
        fun v(host: String) = f.evaluate(DnsMessage.parseQuery(DnsMessage.buildQuery(1, host, DnsMessage.TYPE_A))!!)
        assertTrue(v("x.adult.example") is DnsVerdict.Block)
        assertEquals(DnsVerdict.SafeSearch("www.google.com", "forcesafesearch.google.com"), v("www.google.com"))
        assertEquals(DnsVerdict.Forward, v("wikipedia.org"))
        val noSafe = DnsFilter(matcher, safeSearchEnabled = false)
        assertEquals(DnsVerdict.Forward, noSafe.evaluate(DnsMessage.parseQuery(DnsMessage.buildQuery(1, "www.google.com", 1))!!))
    }

    @Test fun ipv4UdpRoundTripAndChecksum() {
        val src = byteArrayOf(10, 0, 0, 2)
        val dst = byteArrayOf(10, 111, 222.toByte(), 1)
        val payload = DnsMessage.buildQuery(0x55, "a.example", DnsMessage.TYPE_A)
        val pkt = Ipv4UdpPacket.buildRequest(src, dst, 40000, 53, payload)
        val parsed = Ipv4UdpPacket.parse(pkt, pkt.size)!!
        assertArrayEquals(src, parsed.sourceAddress)
        assertArrayEquals(dst, parsed.destinationAddress)
        assertEquals(40000, parsed.sourcePort)
        assertEquals(53, parsed.destinationPort)
        assertArrayEquals(payload, parsed.payload)

        // Verifying a header that includes its checksum must yield 0 with the full one's-complement sum.
        var sum = 0L
        for (i in 0 until 20 step 2) sum += ((pkt[i].toInt() and 0xFF) shl 8) or (pkt[i + 1].toInt() and 0xFF)
        while (sum ushr 16 != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        assertEquals(0xFFFF, sum.toInt())

        val reply = Ipv4UdpPacket.buildReply(parsed, byteArrayOf(1, 2, 3))
        val r = Ipv4UdpPacket.parse(reply, reply.size)!!
        assertArrayEquals(dst, r.sourceAddress)
        assertArrayEquals(src, r.destinationAddress)
        assertEquals(53, r.sourcePort)
        assertEquals(40000, r.destinationPort)
    }

    @Test fun nonUdpOrIpv6PacketsAreIgnored() {
        val pkt = Ipv4UdpPacket.buildRequest(byteArrayOf(1, 1, 1, 1), byteArrayOf(2, 2, 2, 2), 1, 53, ByteArray(4))
        pkt[9] = 6 // TCP
        assertNull(Ipv4UdpPacket.parse(pkt, pkt.size))
        val v6 = ByteArray(60).also { it[0] = 0x60 }
        assertNull(Ipv4UdpPacket.parse(v6, v6.size))
    }

    @Test fun youTubeRestrictedModeIsSeparateFromSafeSearch() {
        val matcher = DomainMatcher(listOf("blocked.example"))
        fun v(f: DnsFilter, host: String) = f.evaluate(DnsMessage.parseQuery(DnsMessage.buildQuery(1, host, DnsMessage.TYPE_A))!!)
        val ytOff = DnsFilter(matcher, safeSearchEnabled = true, youtubeRestricted = false)
        assertEquals(DnsVerdict.Forward, v(ytOff, "www.youtube.com"))
        assertEquals(DnsVerdict.Forward, v(ytOff, "youtubei.googleapis.com"))
        assertEquals(DnsVerdict.SafeSearch("www.google.com", "forcesafesearch.google.com"), v(ytOff, "www.google.com"))
        val ytOnly = DnsFilter(matcher, safeSearchEnabled = false, youtubeRestricted = true)
        assertEquals(DnsVerdict.SafeSearch("www.youtube.com", "restrict.youtube.com"), v(ytOnly, "www.youtube.com"))
        assertEquals(DnsVerdict.Forward, v(ytOnly, "www.google.com"))
        // Default (desktop and older callers): YouTube follows Safe Search.
        assertEquals(DnsVerdict.SafeSearch("m.youtube.com", "restrict.youtube.com"), v(DnsFilter(matcher, true), "m.youtube.com"))
        // Blocking always wins.
        assertEquals(DnsVerdict.Block("blocked.example"), v(ytOff, "blocked.example"))
    }

    @Test fun upstreamResponsesAreValidated() {
        val q = DnsMessage.buildQuery(0x1234, "Example.COM", DnsMessage.TYPE_A)
        val parsed = DnsMessage.parseQuery(q)!!
        val good = DnsMessage.buildResponse(parsed, ipv4Answers = listOf(byteArrayOf(1, 2, 3, 4)))
        assertTrue(DnsMessage.isResponseTo(q, good))
        // Wrong transaction ID (a spoofing attempt has to guess it).
        val wrongId = good.copyOf().also { it[1] = 0x35 }
        assertFalse(DnsMessage.isResponseTo(q, wrongId))
        // A query echoed back is not a response.
        assertFalse(DnsMessage.isResponseTo(q, q))
        // Answer for a different name.
        val other = DnsMessage.buildResponse(DnsMessage.parseQuery(DnsMessage.buildQuery(0x1234, "evil.com", 1))!!, ipv4Answers = listOf(byteArrayOf(6, 6, 6, 6)))
        assertFalse(DnsMessage.isResponseTo(q, other))
        // Different type.
        val aaaa = DnsMessage.buildResponse(DnsMessage.parseQuery(DnsMessage.buildQuery(0x1234, "example.com", DnsMessage.TYPE_AAAA))!!)
        assertFalse(DnsMessage.isResponseTo(q, aaaa))
        // Case differences in the name are fine (resolvers may echo 0x20 case).
        val lower = DnsMessage.buildResponse(DnsMessage.parseQuery(DnsMessage.buildQuery(0x1234, "example.com", 1))!!)
        assertTrue(DnsMessage.isResponseTo(q, lower))
        // Truncated garbage.
        assertFalse(DnsMessage.isResponseTo(q, good.copyOf(10)))
    }
}
