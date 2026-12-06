package com.seventeenpi.engine.dns

/**
 * Minimal IPv4 + UDP codec for the local DNS-filtering VPN. Only what is needed
 * to read DNS queries from the TUN interface and write answers back.
 */
class Ipv4UdpPacket(
    val sourceAddress: ByteArray,
    val destinationAddress: ByteArray,
    val sourcePort: Int,
    val destinationPort: Int,
    val payload: ByteArray,
) {
    companion object {
        private const val PROTO_UDP = 17

        fun parse(buf: ByteArray, length: Int): Ipv4UdpPacket? {
            if (length < 28) return null
            val version = (buf[0].toInt() and 0xF0) ushr 4
            if (version != 4) return null
            val ihl = (buf[0].toInt() and 0x0F) * 4
            if (ihl < 20 || length < ihl + 8) return null
            val totalLength = u16(buf, 2)
            if (totalLength > length || totalLength < ihl + 8) return null
            if ((buf[9].toInt() and 0xFF) != PROTO_UDP) return null
            // Fragmented packets are not handled (DNS queries are never fragmented in practice).
            val fragment = u16(buf, 6)
            if ((fragment and 0x2000) != 0 || (fragment and 0x1FFF) != 0) return null

            val src = buf.copyOfRange(12, 16)
            val dst = buf.copyOfRange(16, 20)
            val srcPort = u16(buf, ihl)
            val dstPort = u16(buf, ihl + 2)
            val udpLen = u16(buf, ihl + 4)
            if (udpLen < 8 || ihl + udpLen > totalLength) return null
            val payload = buf.copyOfRange(ihl + 8, ihl + udpLen)
            return Ipv4UdpPacket(src, dst, srcPort, dstPort, payload)
        }

        /** Builds a reply packet going back to the original sender of [request]. */
        fun buildReply(request: Ipv4UdpPacket, payload: ByteArray): ByteArray {
            val total = 20 + 8 + payload.size
            val out = ByteArray(total)
            out[0] = 0x45
            out[1] = 0
            w16(out, 2, total)
            w16(out, 4, 0)        // identification
            w16(out, 6, 0x4000)   // don't fragment
            out[8] = 64           // TTL
            out[9] = PROTO_UDP.toByte()
            System.arraycopy(request.destinationAddress, 0, out, 12, 4)
            System.arraycopy(request.sourceAddress, 0, out, 16, 4)
            w16(out, 10, ipChecksum(out, 0, 20))

            w16(out, 20, request.destinationPort)
            w16(out, 22, request.sourcePort)
            w16(out, 24, 8 + payload.size)
            w16(out, 26, 0)       // UDP checksum is optional over IPv4
            System.arraycopy(payload, 0, out, 28, payload.size)
            return out
        }

        /** Builds a request packet — used by tests. */
        fun buildRequest(src: ByteArray, dst: ByteArray, srcPort: Int, dstPort: Int, payload: ByteArray): ByteArray {
            val fake = Ipv4UdpPacket(dst, src, dstPort, srcPort, ByteArray(0))
            return buildReply(fake, payload)
        }

        fun ipChecksum(buf: ByteArray, offset: Int, length: Int): Int {
            var sum = 0L
            var i = offset
            while (i < offset + length - 1) {
                if (i != offset + 10) sum += u16(buf, i) // skip the checksum field itself
                i += 2
            }
            if (length % 2 == 1) sum += (buf[offset + length - 1].toInt() and 0xFF) shl 8
            while (sum ushr 16 != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
            return (sum.inv() and 0xFFFF).toInt()
        }

        private fun u16(b: ByteArray, p: Int) = ((b[p].toInt() and 0xFF) shl 8) or (b[p + 1].toInt() and 0xFF)
        private fun w16(b: ByteArray, p: Int, v: Int) { b[p] = (v shr 8).toByte(); b[p + 1] = v.toByte() }
    }
}
