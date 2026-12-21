package com.seventeenpi.engine.dns

import java.io.ByteArrayOutputStream

/** A parsed DNS query (first question only — real resolvers send exactly one). */
class DnsQuery(
    val id: Int,
    val flags: Int,
    val name: String,
    val type: Int,
    val qclass: Int,
    /** Raw bytes of the question section, re-used verbatim in responses. */
    val questionBytes: ByteArray,
) {
    val recursionDesired: Boolean get() = (flags and 0x0100) != 0
    val isQuery: Boolean get() = (flags and 0x8000) == 0
}

object DnsMessage {
    const val TYPE_A = 1
    const val TYPE_AAAA = 28
    const val CLASS_IN = 1
    const val RCODE_NOERROR = 0
    const val RCODE_NXDOMAIN = 3

    private const val HEADER = 12

    /** Returns null for anything that is not a well-formed single-question query. */
    /**
     * True only if [response] really answers [query]: same transaction ID, the response flag set,
     * same opcode, one question, and the same question (name compared case-insensitively, type, class).
     * Used to reject spoofed or stray UDP packets from the network.
     */
    fun isResponseTo(query: ByteArray, response: ByteArray): Boolean {
        if (query.size < HEADER + 5 || response.size < HEADER + 5) return false
        fun u16(b: ByteArray, p: Int) = ((b[p].toInt() and 0xFF) shl 8) or (b[p + 1].toInt() and 0xFF)
        if (u16(query, 0) != u16(response, 0)) return false
        val qf = u16(query, 2)
        val rf = u16(response, 2)
        if ((rf and 0x8000) == 0 || (qf and 0x8000) != 0) return false
        if (((qf shr 11) and 0xF) != ((rf shr 11) and 0xF)) return false
        if (u16(response, 4) != 1) return false
        val qEnd = questionEnd(query) ?: return false
        if (response.size < qEnd) return false
        for (i in HEADER until qEnd) {
            val x = query[i].toInt() and 0xFF
            val y = response[i].toInt() and 0xFF
            val lx = if (x in 'A'.code..'Z'.code) x + 32 else x
            val ly = if (y in 'A'.code..'Z'.code) y + 32 else y
            if (lx != ly) return false
        }
        return true
    }

    /** Offset just after the first question (name + type + class), or null if malformed or compressed. */
    private fun questionEnd(msg: ByteArray): Int? {
        var p = HEADER
        while (true) {
            if (p >= msg.size) return null
            val len = msg[p].toInt() and 0xFF
            if (len == 0) { p++; break }
            if (len and 0xC0 != 0) return null
            p += 1 + len
        }
        return if (p + 4 <= msg.size) p + 4 else null
    }

    fun parseQuery(msg: ByteArray, offset: Int = 0, length: Int = msg.size - offset): DnsQuery? {
        if (length < HEADER + 5) return null
        val end = offset + length
        fun u16(p: Int) = ((msg[p].toInt() and 0xFF) shl 8) or (msg[p + 1].toInt() and 0xFF)
        val id = u16(offset)
        val flags = u16(offset + 2)
        if ((flags and 0x8000) != 0) return null // a response, not a query
        val qd = u16(offset + 4)
        if (qd < 1) return null

        val labels = ArrayList<String>()
        var p = offset + HEADER
        var total = 0
        while (true) {
            if (p >= end) return null
            val len = msg[p].toInt() and 0xFF
            if (len == 0) { p++; break }
            if (len and 0xC0 != 0) return null // compression is not used in question names of queries
            if (len > 63 || p + 1 + len > end) return null
            total += len + 1
            if (total > 255) return null
            labels += String(msg, p + 1, len, Charsets.US_ASCII)
            p += 1 + len
        }
        if (p + 4 > end) return null
        val type = u16(p)
        val qclass = u16(p + 2)
        p += 4
        val question = msg.copyOfRange(offset + HEADER, p)
        return DnsQuery(id, flags, labels.joinToString(".").lowercase(), type, qclass, question)
    }

    /**
     * Builds a response to [query].
     * [ipv4Answers] / [ipv6Answers] are raw 4- or 16-byte addresses; only those
     * matching the query type are included.
     */
    fun buildResponse(
        query: DnsQuery,
        rcode: Int = RCODE_NOERROR,
        ipv4Answers: List<ByteArray> = emptyList(),
        ipv6Answers: List<ByteArray> = emptyList(),
        ttlSeconds: Int = 300,
    ): ByteArray {
        val answers: List<Pair<Int, ByteArray>> = when (query.type) {
            TYPE_A -> ipv4Answers.filter { it.size == 4 }.map { TYPE_A to it }
            TYPE_AAAA -> ipv6Answers.filter { it.size == 16 }.map { TYPE_AAAA to it }
            else -> emptyList()
        }
        val out = ByteArrayOutputStream(64 + answers.size * 32)
        fun w16(v: Int) { out.write((v shr 8) and 0xFF); out.write(v and 0xFF) }
        fun w32(v: Int) { w16((v ushr 16) and 0xFFFF); w16(v and 0xFFFF) }

        w16(query.id)
        val opcode = query.flags and 0x7800
        val rd = query.flags and 0x0100
        w16(0x8000 or opcode or rd or 0x0080 or (rcode and 0xF)) // QR | opcode | RD | RA | rcode
        w16(1)              // QDCOUNT
        w16(answers.size)   // ANCOUNT
        w16(0); w16(0)      // NSCOUNT, ARCOUNT
        out.write(query.questionBytes)
        for ((type, rdata) in answers) {
            w16(0xC00C)     // pointer to the name in the question
            w16(type)
            w16(CLASS_IN)
            w32(ttlSeconds)
            w16(rdata.size)
            out.write(rdata)
        }
        return out.toByteArray()
    }

    /** "Sinkhole" answer for a blocked domain: 0.0.0.0 / :: so apps fail fast instead of retrying. */
    fun buildBlockedResponse(query: DnsQuery): ByteArray = buildResponse(
        query,
        RCODE_NOERROR,
        ipv4Answers = listOf(ByteArray(4)),
        ipv6Answers = listOf(ByteArray(16)),
        ttlSeconds = 60,
    )

    /** Builds a query packet — used by tests and by the upstream resolver for safe-search targets. */
    fun buildQuery(id: Int, name: String, type: Int, recursionDesired: Boolean = true): ByteArray {
        val out = ByteArrayOutputStream()
        fun w16(v: Int) { out.write((v shr 8) and 0xFF); out.write(v and 0xFF) }
        w16(id and 0xFFFF)
        w16(if (recursionDesired) 0x0100 else 0)
        w16(1); w16(0); w16(0); w16(0)
        for (label in name.trimEnd('.').split('.')) {
            val b = label.toByteArray(Charsets.US_ASCII)
            require(b.size in 1..63) { "invalid label '$label'" }
            out.write(b.size); out.write(b)
        }
        out.write(0)
        w16(type); w16(CLASS_IN)
        return out.toByteArray()
    }

    /** Extracts A-record addresses from a response (handles name compression). */
    fun parseARecords(msg: ByteArray): List<ByteArray> {
        if (msg.size < HEADER) return emptyList()
        fun u16(p: Int) = ((msg[p].toInt() and 0xFF) shl 8) or (msg[p + 1].toInt() and 0xFF)
        val qd = u16(4)
        val an = u16(6)
        var p = HEADER
        fun skipName(): Boolean {
            var guard = 0
            while (p < msg.size && guard++ < 128) {
                val len = msg[p].toInt() and 0xFF
                when {
                    len == 0 -> { p += 1; return true }
                    len and 0xC0 == 0xC0 -> { p += 2; return true }
                    else -> p += 1 + len
                }
            }
            return false
        }
        repeat(qd) { if (!skipName() || p + 4 > msg.size) return emptyList(); p += 4 }
        val result = ArrayList<ByteArray>()
        repeat(an) {
            if (!skipName() || p + 10 > msg.size) return result
            val type = u16(p)
            val rdLen = u16(p + 8)
            p += 10
            if (p + rdLen > msg.size) return result
            if (type == TYPE_A && rdLen == 4) result += msg.copyOfRange(p, p + 4)
            p += rdLen
        }
        return result
    }
}
