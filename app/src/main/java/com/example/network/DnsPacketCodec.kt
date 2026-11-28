package com.example.network

import java.util.concurrent.atomic.AtomicInteger

data class ParsedDnsPacket(
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val dnsPayload: ByteArray
)

object DnsPacketCodec {

    private val txIdCounter = AtomicInteger(1000)

    fun parseIpv4UdpDns(packet: ByteArray, length: Int): ParsedDnsPacket? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihlBytes = (packet[0].toInt() and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes + 8) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null

        val srcPort = ((packet[ihlBytes].toInt() and 0xFF) shl 8) or
            (packet[ihlBytes + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihlBytes + 2].toInt() and 0xFF) shl 8) or
            (packet[ihlBytes + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLength = ((packet[ihlBytes + 4].toInt() and 0xFF) shl 8) or
            (packet[ihlBytes + 5].toInt() and 0xFF)
        val payloadOffset = ihlBytes + 8
        val payloadLength = (udpLength - 8).coerceAtMost(length - payloadOffset)
        if (payloadLength <= 0) return null

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        val dnsPayload = packet.copyOfRange(payloadOffset, payloadOffset + payloadLength)

        return ParsedDnsPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload
        )
    }

    fun extractQueryDomain(dnsPayload: ByteArray): String? {
        if (dnsPayload.size < 14) return null
        val qdCount = ((dnsPayload[4].toInt() and 0xFF) shl 8) or (dnsPayload[5].toInt() and 0xFF)
        if (qdCount <= 0) return null

        var idx = 12
        val labels = mutableListOf<String>()
        while (idx < dnsPayload.size) {
            val len = dnsPayload[idx].toInt() and 0xFF
            if (len == 0) {
                break
            }
            if ((len and 0xC0) != 0) {
                break
            }
            idx++
            if (idx + len > dnsPayload.size) return null
            labels.add(String(dnsPayload, idx, len, Charsets.US_ASCII))
            idx += len
        }
        return if (labels.isEmpty()) null else labels.joinToString(".").lowercase()
    }

    fun buildDomainQueryPacket(domain: String): ByteArray {
        val labels = domain.trim('.').split('.').filter { it.isNotEmpty() }
        val qnameLen = labels.sumOf { 1 + it.length } + 1
        val packet = ByteArray(12 + qnameLen + 4)

        val txId = txIdCounter.incrementAndGet() and 0xFFFF
        packet[0] = ((txId ushr 8) and 0xFF).toByte()
        packet[1] = (txId and 0xFF).toByte()
        packet[2] = 0x01 // Standard query, recursion desired
        packet[3] = 0x00
        packet[4] = 0x00
        packet[5] = 0x01 // QDCOUNT = 1

        var offset = 12
        for (label in labels) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            packet[offset++] = (bytes.size and 0x3F).toByte()
            System.arraycopy(bytes, 0, packet, offset, bytes.size)
            offset += bytes.size
        }
        packet[offset++] = 0x00
        // QTYPE = A (1)
        packet[offset++] = 0x00
        packet[offset++] = 0x01
        // QCLASS = IN (1)
        packet[offset++] = 0x00
        packet[offset] = 0x01
        return packet
    }

    fun hasValidNonSinkholeAnswer(dnsResponse: ByteArray): Boolean {
        if (dnsResponse.size < 12) return false
        val rcode = dnsResponse[3].toInt() and 0x0F
        if (rcode != 0) return false
        val anCount = ((dnsResponse[6].toInt() and 0xFF) shl 8) or (dnsResponse[7].toInt() and 0xFF)
        if (anCount <= 0) return false

        // Scan A records at end/body if present to reject common ISP sinkholes like 10.10.34.x
        var idx = 12
        val qdCount = ((dnsResponse[4].toInt() and 0xFF) shl 8) or (dnsResponse[5].toInt() and 0xFF)
        repeat(qdCount) {
            idx = skipDnsName(dnsResponse, idx) ?: return true
            idx += 4 // QTYPE + QCLASS
            if (idx > dnsResponse.size) return true
        }

        var validPublicFound = false
        repeat(anCount) {
            idx = skipDnsName(dnsResponse, idx) ?: return validPublicFound
            if (idx + 10 > dnsResponse.size) return validPublicFound
            val type = ((dnsResponse[idx].toInt() and 0xFF) shl 8) or (dnsResponse[idx + 1].toInt() and 0xFF)
            val rdLength = ((dnsResponse[idx + 8].toInt() and 0xFF) shl 8) or (dnsResponse[idx + 9].toInt() and 0xFF)
            idx += 10
            if (idx + rdLength > dnsResponse.size) return validPublicFound
            if (type == 1 && rdLength == 4) {
                val a = dnsResponse[idx].toInt() and 0xFF
                val b = dnsResponse[idx + 1].toInt() and 0xFF
                val c = dnsResponse[idx + 2].toInt() and 0xFF
                val d = dnsResponse[idx + 3].toInt() and 0xFF
                val isSinkhole = (a == 10 && b == 10 && c == 34) ||
                    (a == 127) ||
                    (a == 0 && b == 0 && c == 0 && d == 0)
                if (isSinkhole) return false
                validPublicFound = true
            }
            idx += rdLength
        }
        return validPublicFound || anCount > 0
    }

    private fun skipDnsName(buf: ByteArray, start: Int): Int? {
        var idx = start
        while (idx < buf.size) {
            val len = buf[idx].toInt() and 0xFF
            if (len == 0) return idx + 1
            if ((len and 0xC0) == 0xC0) {
                return if (idx + 2 <= buf.size) idx + 2 else null
            }
            idx += 1 + len
        }
        return null
    }

    fun buildIpv4UdpResponse(request: ParsedDnsPacket, dnsResponse: ByteArray): ByteArray {
        val ipHeaderLen = 20
        val udpHeaderLen = 8
        val udpLen = udpHeaderLen + dnsResponse.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)

        out[0] = 0x45.toByte()
        out[1] = 0x00
        out[2] = ((totalLen ushr 8) and 0xFF).toByte()
        out[3] = (totalLen and 0xFF).toByte()
        out[4] = 0x00
        out[5] = 0x01
        out[6] = 0x40.toByte()
        out[7] = 0x00
        out[8] = 64.toByte()
        out[9] = 17.toByte()
        out[10] = 0x00
        out[11] = 0x00

        System.arraycopy(request.dstIp, 0, out, 12, 4)
        System.arraycopy(request.srcIp, 0, out, 16, 4)

        val ipChecksum = computeChecksum(out, 0, ipHeaderLen)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        out[20] = ((request.dstPort ushr 8) and 0xFF).toByte()
        out[21] = (request.dstPort and 0xFF).toByte()
        out[22] = ((request.srcPort ushr 8) and 0xFF).toByte()
        out[23] = (request.srcPort and 0xFF).toByte()
        out[24] = ((udpLen ushr 8) and 0xFF).toByte()
        out[25] = (udpLen and 0xFF).toByte()
        out[26] = 0x00
        out[27] = 0x00

        System.arraycopy(dnsResponse, 0, out, 28, dnsResponse.size)

        val udpChecksum = computeUdpChecksum(out, request.dstIp, request.srcIp, 20, udpLen)
        out[26] = ((udpChecksum ushr 8) and 0xFF).toByte()
        out[27] = (udpChecksum and 0xFF).toByte()

        return out
    }

    private fun computeChecksum(buf: ByteArray, offset: Int, len: Int): Int {
        var sum = 0
        var i = offset
        val end = offset + len
        while (i + 1 < end) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (buf[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun computeUdpChecksum(
        packet: ByteArray,
        srcIp: ByteArray,
        dstIp: ByteArray,
        udpOffset: Int,
        udpLength: Int
    ): Int {
        var sum = 0
        sum += ((srcIp[0].toInt() and 0xFF) shl 8) or (srcIp[1].toInt() and 0xFF)
        sum += ((srcIp[2].toInt() and 0xFF) shl 8) or (srcIp[3].toInt() and 0xFF)
        sum += ((dstIp[0].toInt() and 0xFF) shl 8) or (dstIp[1].toInt() and 0xFF)
        sum += ((dstIp[2].toInt() and 0xFF) shl 8) or (dstIp[3].toInt() and 0xFF)
        sum += 17
        sum += udpLength

        var i = udpOffset
        val end = udpOffset + udpLength
        while (i + 1 < end) {
            val word = ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val result = sum.inv() and 0xFFFF
        return if (result == 0) 0xFFFF else result
    }
}
