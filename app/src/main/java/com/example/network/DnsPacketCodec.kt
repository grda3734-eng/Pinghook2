package com.example.network

import java.util.concurrent.atomic.AtomicInteger

data class ParsedDnsPacket(
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val dnsPayload: ByteArray,
    val ipVersion: Int = 4
)

object DnsPacketCodec {

    private val txIdCounter = AtomicInteger(1000)

    fun parseUdpDns(packet: ByteArray, length: Int): ParsedDnsPacket? {
        if (length < 1) return null
        return when ((packet[0].toInt() ushr 4) and 0x0F) {
            4 -> parseIpv4UdpDns(packet, length)
            6 -> parseIpv6UdpDns(packet, length)
            else -> null
        }
    }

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
            dnsPayload = dnsPayload,
            ipVersion = 4
        )
    }

    fun parseIpv6UdpDns(packet: ByteArray, length: Int): ParsedDnsPacket? {
        if (length < 48) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 6) return null

        val nextHeader = packet[6].toInt() and 0xFF
        if (nextHeader != 17) return null // UDP directly after fixed 40-byte header

        val ipHeaderLen = 40
        val ipv6PayloadLen = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)
        val boundedPacketLen = length.coerceAtMost(ipHeaderLen + ipv6PayloadLen)
        if (boundedPacketLen < ipHeaderLen + 8) return null

        val srcPort = ((packet[ipHeaderLen].toInt() and 0xFF) shl 8) or
            (packet[ipHeaderLen + 1].toInt() and 0xFF)
        val dstPort = ((packet[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or
            (packet[ipHeaderLen + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLength = ((packet[ipHeaderLen + 4].toInt() and 0xFF) shl 8) or
            (packet[ipHeaderLen + 5].toInt() and 0xFF)
        val payloadOffset = ipHeaderLen + 8
        val payloadLength = (udpLength - 8).coerceAtMost(boundedPacketLen - payloadOffset)
        if (payloadLength <= 0) return null

        val srcIp = packet.copyOfRange(8, 24)
        val dstIp = packet.copyOfRange(24, 40)
        val dnsPayload = packet.copyOfRange(payloadOffset, payloadOffset + payloadLength)

        return ParsedDnsPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            ipVersion = 6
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

    fun extractQueryCacheKey(dnsPayload: ByteArray): String? {
        val domain = extractQueryDomain(dnsPayload) ?: return null
        var idx = 12
        idx = skipDnsName(dnsPayload, idx) ?: return domain
        if (idx + 4 > dnsPayload.size) return domain
        val qType = ((dnsPayload[idx].toInt() and 0xFF) shl 8) or (dnsPayload[idx + 1].toInt() and 0xFF)
        val qClass = ((dnsPayload[idx + 2].toInt() and 0xFF) shl 8) or (dnsPayload[idx + 3].toInt() and 0xFF)
        return "$domain:$qType:$qClass"
    }

    fun rewriteTransactionId(cachedResponse: ByteArray, incomingQuery: ByteArray): ByteArray {
        if (cachedResponse.size < 2 || incomingQuery.size < 2) return cachedResponse
        val copy = cachedResponse.copyOf()
        copy[0] = incomingQuery[0]
        copy[1] = incomingQuery[1]
        return copy
    }

    fun buildDomainQueryPacket(domain: String, qType: Int = 1): ByteArray {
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
        packet[offset++] = ((qType ushr 8) and 0xFF).toByte()
        packet[offset++] = (qType and 0xFF).toByte()
        packet[offset++] = 0x00
        packet[offset] = 0x01 // QCLASS = IN (1)
        return packet
    }

    fun hasValidNonSinkholeAnswer(dnsResponse: ByteArray): Boolean {
        if (dnsResponse.size < 12) return false
        val rcode = dnsResponse[3].toInt() and 0x0F
        if (rcode != 0) return false
        val anCount = ((dnsResponse[6].toInt() and 0xFF) shl 8) or (dnsResponse[7].toInt() and 0xFF)
        if (anCount <= 0) return false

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
            } else if (type == 28 && rdLength == 16) {
                var allZero = true
                for (k in 0 until 16) {
                    if (dnsResponse[idx + k].toInt() != 0) {
                        allZero = false
                        break
                    }
                }
                val isLoopback = (0 until 15).all { dnsResponse[idx + it].toInt() == 0 } &&
                    dnsResponse[idx + 15].toInt() == 1
                if (allZero || isLoopback) return false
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

    fun buildUdpDnsResponse(request: ParsedDnsPacket, dnsResponse: ByteArray): ByteArray {
        return if (request.ipVersion == 6 || request.srcIp.size == 16) {
            buildIpv6UdpResponse(request, dnsResponse)
        } else {
            buildIpv4UdpResponse(request, dnsResponse)
        }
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

    fun buildIpv6UdpResponse(request: ParsedDnsPacket, dnsResponse: ByteArray): ByteArray {
        val ipHeaderLen = 40
        val udpHeaderLen = 8
        val udpLen = udpHeaderLen + dnsResponse.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)

        out[0] = 0x60.toByte() // Version 6
        out[1] = 0x00
        out[2] = 0x00
        out[3] = 0x00
        out[4] = ((udpLen ushr 8) and 0xFF).toByte()
        out[5] = (udpLen and 0xFF).toByte()
        out[6] = 17.toByte() // Next Header: UDP
        out[7] = 64.toByte() // Hop Limit

        System.arraycopy(request.dstIp, 0, out, 8, 16)
        System.arraycopy(request.srcIp, 0, out, 24, 16)

        out[40] = ((request.dstPort ushr 8) and 0xFF).toByte()
        out[41] = (request.dstPort and 0xFF).toByte()
        out[42] = ((request.srcPort ushr 8) and 0xFF).toByte()
        out[43] = (request.srcPort and 0xFF).toByte()
        out[44] = ((udpLen ushr 8) and 0xFF).toByte()
        out[45] = (udpLen and 0xFF).toByte()
        out[46] = 0x00
        out[47] = 0x00

        System.arraycopy(dnsResponse, 0, out, 48, dnsResponse.size)

        val udpChecksum = computeIpv6UdpChecksum(out, request.dstIp, request.srcIp, ipHeaderLen, udpLen)
        out[46] = ((udpChecksum ushr 8) and 0xFF).toByte()
        out[47] = (udpChecksum and 0xFF).toByte()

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

        return finalizeUdpChecksum(sum, packet, udpOffset, udpLength)
    }

    private fun computeIpv6UdpChecksum(
        packet: ByteArray,
        srcIp: ByteArray,
        dstIp: ByteArray,
        udpOffset: Int,
        udpLength: Int
    ): Int {
        var sum = 0
        var i = 0
        while (i < 16) {
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
            i += 2
        }
        sum += (udpLength ushr 16) and 0xFFFF
        sum += udpLength and 0xFFFF
        sum += 17

        return finalizeUdpChecksum(sum, packet, udpOffset, udpLength)
    }

    private fun finalizeUdpChecksum(
        initialSum: Int,
        packet: ByteArray,
        udpOffset: Int,
        udpLength: Int
    ): Int {
        var sum = initialSum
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
