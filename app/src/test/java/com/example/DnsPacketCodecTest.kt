package com.example

import com.example.data.model.BuiltInDnsProfiles
import com.example.network.DnsPacketCodec
import com.example.network.RelaySupport
import com.example.network.SplitDnsRules
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsPacketCodecTest {

    @Test
    fun `parseIpv4UdpDns and buildIpv4UdpResponse roundtrip preserves payload and swaps endpoints`() {
        val dnsQuery = byteArrayOf(0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
        val totalLen = 20 + 8 + dnsQuery.size
        val pkt = ByteArray(totalLen)
        pkt[0] = 0x45.toByte()
        pkt[2] = ((totalLen ushr 8) and 0xFF).toByte()
        pkt[3] = (totalLen and 0xFF).toByte()
        pkt[8] = 64
        pkt[9] = 17 // UDP
        // srcIp 10.10.10.1
        pkt[12] = 10; pkt[13] = 10; pkt[14] = 10; pkt[15] = 1
        // dstIp 10.10.10.2
        pkt[16] = 10; pkt[17] = 10; pkt[18] = 10; pkt[19] = 2
        // srcPort 54321
        pkt[20] = (54321 ushr 8).toByte(); pkt[21] = (54321 and 0xFF).toByte()
        // dstPort 53
        pkt[22] = 0; pkt[23] = 53
        // udp len
        val udpLen = 8 + dnsQuery.size
        pkt[24] = (udpLen ushr 8).toByte(); pkt[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(dnsQuery, 0, pkt, 28, dnsQuery.size)

        val parsed = DnsPacketCodec.parseIpv4UdpDns(pkt, pkt.size)
        assertNotNull(parsed)
        assertEquals(54321, parsed!!.srcPort)
        assertEquals(53, parsed.dstPort)
        assertArrayEquals(dnsQuery, parsed.dnsPayload)

        val dnsReply = byteArrayOf(0x12, 0x34, 0x81.toByte(), 0x80.toByte(), 0x00, 0x01)
        val respPkt = DnsPacketCodec.buildIpv4UdpResponse(parsed, dnsReply)
        assertEquals(20 + 8 + dnsReply.size, respPkt.size)
        // Swapped src/dst IP
        assertEquals(2, respPkt[15].toInt())
        assertEquals(1, respPkt[19].toInt())
        // Swapped src/dst port: src=53, dst=54321
        val respSrcPort = ((respPkt[20].toInt() and 0xFF) shl 8) or (respPkt[21].toInt() and 0xFF)
        val respDstPort = ((respPkt[22].toInt() and 0xFF) shl 8) or (respPkt[23].toInt() and 0xFF)
        assertEquals(53, respSrcPort)
        assertEquals(54321, respDstPort)
    }

    @Test
    fun `parseIpv4UdpDns ignores non-DNS port`() {
        val pkt = ByteArray(32)
        pkt[0] = 0x45.toByte()
        pkt[9] = 17
        pkt[22] = 0x01
        pkt[23] = 0xBB.toByte() // 443
        assertNull(DnsPacketCodec.parseIpv4UdpDns(pkt, pkt.size))
    }

    @Test
    fun `buildDomainQueryPacket and extractQueryDomain roundtrip`() {
        val query = DnsPacketCodec.buildDomainQueryPacket("auth.riotgames.com")
        val extracted = DnsPacketCodec.extractQueryDomain(query)
        assertEquals("auth.riotgames.com", extracted)
    }

    @Test
    fun `hasValidNonSinkholeAnswer rejects sinkhole IPs and accepts public IPs`() {
        val query = DnsPacketCodec.buildDomainQueryPacket("pubgmobile.com")
        val sinkholeResp = buildMinimalAResponse(query, byteArrayOf(10, 10, 34, 35))
        assertFalse(DnsPacketCodec.hasValidNonSinkholeAnswer(sinkholeResp))

        val loopbackResp = buildMinimalAResponse(query, byteArrayOf(127, 0, 0, 1))
        assertFalse(DnsPacketCodec.hasValidNonSinkholeAnswer(loopbackResp))

        val validResp = buildMinimalAResponse(query, byteArrayOf(104, 21, 48, 10))
        assertTrue(DnsPacketCodec.hasValidNonSinkholeAnswer(validResp))
    }

    @Test
    fun `parseWireGuardConf extracts endpoint host port keys and address`() {
        val conf = """
            [Interface]
            PrivateKey = dummyPrivateKeyBase64==
            Address = 10.7.0.2/32, fd00:7::2/64
            DNS = 1.1.1.1, 2606:4700:4700::1111
            MTU = 1380

            [Peer]
            PublicKey = dummyPeerPublicKeyBase64==
            Endpoint = 185.10.20.30:51820
        """.trimIndent()

        val parsed = RelaySupport.parseWireGuardConf(conf)
        assertNotNull(parsed)
        assertEquals("185.10.20.30", parsed!!.endpointHost)
        assertEquals(51820, parsed.endpointPort)
        assertEquals("10.7.0.2/32, fd00:7::2/64", parsed.interfaceAddress)
        assertEquals("dummyPrivateKeyBase64==", parsed.privateKey)
        assertEquals("dummyPeerPublicKeyBase64==", parsed.publicKey)
        assertEquals(listOf("1.1.1.1", "2606:4700:4700::1111"), parsed.dnsServers)
        assertEquals(1380, parsed.mtu)

        val ipv6Conf = """
            [Interface]
            PrivateKey = key1
            Address = fd00::2/64
            [Peer]
            PublicKey = key2
            Endpoint = [2001:db8::1]:51820
        """.trimIndent()
        val parsedV6 = RelaySupport.parseWireGuardConf(ipv6Conf)
        assertNotNull(parsedV6)
        assertEquals("2001:db8::1", parsedV6!!.endpointHost)
        assertEquals(51820, parsedV6.endpointPort)

        assertNull(RelaySupport.parseWireGuardConf("[Interface]\nAddress = 10.0.0.2/32"))
    }

    @Test
    fun `SplitDnsRules classifies sanctioned game domains vs general domains`() {
        assertTrue(SplitDnsRules.isSanctionedOrAuthDomain("auth.riotgames.com"))
        assertTrue(SplitDnsRules.isSanctionedOrAuthDomain("login.epicgames.com"))
        assertFalse(SplitDnsRules.isSanctionedOrAuthDomain("static.cdn.example.org"))
    }

    @Test
    fun `BuiltInDnsProfiles contains valid unique verified presets`() {
        val presets = BuiltInDnsProfiles.presets
        assertTrue("Expected at least 25 concrete DNS presets", presets.size >= 26)
        assertEquals(presets.size, presets.map { it.id }.distinct().size)

        val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        presets.forEach { profile ->
            assertTrue("Missing name for ${profile.id}", profile.name.isNotBlank())
            assertTrue("Invalid primaryIp for ${profile.id}", ipv4Regex.matches(profile.primaryIp))
            assertTrue("Invalid secondaryIp for ${profile.id}", ipv4Regex.matches(profile.secondaryIp))
            assertTrue(
                "Preset ${profile.id} must define an endpoint",
                profile.dohUrl.isNotBlank() || profile.dotHostname.isNotBlank() || profile.primaryIp.isNotBlank()
            )
        }

        assertEquals("shelter_gaming", BuiltInDnsProfiles.findById("shelter_gaming", emptyList()).id)
        assertEquals("dns4eu_unfiltered", BuiltInDnsProfiles.findById("dns4eu_unfiltered", emptyList()).id)
        assertEquals("controld_unfiltered", BuiltInDnsProfiles.findById("controld_unfiltered", emptyList()).id)
    }

    @Test
    fun `parseIpv6UdpDns and buildIpv6UdpResponse roundtrip preserves payload and builds valid IPv6 packet`() {
        val dnsQuery = DnsPacketCodec.buildDomainQueryPacket("auth.riotgames.com", qType = 28)
        val udpLen = 8 + dnsQuery.size
        val pkt = ByteArray(40 + udpLen)
        pkt[0] = 0x60.toByte() // IPv6
        pkt[4] = ((udpLen ushr 8) and 0xFF).toByte()
        pkt[5] = (udpLen and 0xFF).toByte()
        pkt[6] = 17 // UDP
        pkt[7] = 64
        // srcIp fd00:10:10:10::1
        pkt[8] = 0xFD.toByte(); pkt[23] = 0x01
        // dstIp fd00:10:10:10::2
        pkt[24] = 0xFD.toByte(); pkt[39] = 0x02
        // srcPort 49152
        pkt[40] = (49152 ushr 8).toByte(); pkt[41] = (49152 and 0xFF).toByte()
        // dstPort 53
        pkt[42] = 0; pkt[43] = 53
        // udpLen
        pkt[44] = ((udpLen ushr 8) and 0xFF).toByte(); pkt[45] = (udpLen and 0xFF).toByte()
        System.arraycopy(dnsQuery, 0, pkt, 48, dnsQuery.size)

        val parsed = DnsPacketCodec.parseUdpDns(pkt, pkt.size)
        assertNotNull(parsed)
        assertEquals(6, parsed!!.ipVersion)
        assertEquals(49152, parsed.srcPort)
        assertEquals(53, parsed.dstPort)
        assertArrayEquals(dnsQuery, parsed.dnsPayload)

        val dnsReply = byteArrayOf(dnsQuery[0], dnsQuery[1], 0x81.toByte(), 0x80.toByte(), 0x00, 0x01)
        val respPkt = DnsPacketCodec.buildUdpDnsResponse(parsed, dnsReply)
        assertEquals(40 + 8 + dnsReply.size, respPkt.size)
        assertEquals(6, (respPkt[0].toInt() ushr 4) and 0x0F)
        assertEquals(17, respPkt[6].toInt() and 0xFF)
        assertEquals(0x02, respPkt[23].toInt() and 0xFF) // swapped src
        assertEquals(0x01, respPkt[39].toInt() and 0xFF) // swapped dst
        val udpChecksum = ((respPkt[46].toInt() and 0xFF) shl 8) or (respPkt[47].toInt() and 0xFF)
        assertTrue("IPv6 UDP checksum must be non-zero", udpChecksum != 0)
    }

    @Test
    fun `rewriteTransactionId and hasValidNonSinkholeAnswer validate IPv6 and cache keys`() {
        val query = DnsPacketCodec.buildDomainQueryPacket("pubgmobile.com", qType = 28)
        val cacheKey = DnsPacketCodec.extractQueryCacheKey(query)
        assertEquals("pubgmobile.com:28:1", cacheKey)

        val cachedReply = buildMinimalAAAAResponse(
            query,
            byteArrayOf(0x26, 0x06, 0x47, 0x00, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0x11, 0x11)
        )
        assertTrue(DnsPacketCodec.hasValidNonSinkholeAnswer(cachedReply))

        val loopbackV6Reply = buildMinimalAAAAResponse(
            query,
            ByteArray(16).also { it[15] = 1 }
        )
        assertFalse(DnsPacketCodec.hasValidNonSinkholeAnswer(loopbackV6Reply))

        val newQuery = query.copyOf().also { it[0] = 0x42; it[1] = 0x24 }
        val rewritten = DnsPacketCodec.rewriteTransactionId(cachedReply, newQuery)
        assertEquals(0x42, rewritten[0].toInt() and 0xFF)
        assertEquals(0x24, rewritten[1].toInt() and 0xFF)
    }

    private fun buildMinimalAAAAResponse(query: ByteArray, ipv6: ByteArray): ByteArray {
        val out = ByteArray(query.size + 12 + 16)
        System.arraycopy(query, 0, out, 0, query.size)
        out[2] = 0x81.toByte()
        out[3] = 0x80.toByte()
        out[6] = 0x00
        out[7] = 0x01
        val ansStart = query.size
        out[ansStart] = 0xC0.toByte()
        out[ansStart + 1] = 0x0C
        out[ansStart + 2] = 0x00
        out[ansStart + 3] = 28 // TYPE AAAA
        out[ansStart + 4] = 0x00
        out[ansStart + 5] = 0x01 // CLASS IN
        out[ansStart + 9] = 0x3C // TTL 60
        out[ansStart + 10] = 0x00
        out[ansStart + 11] = 16 // RDLENGTH 16
        System.arraycopy(ipv6, 0, out, ansStart + 12, 16)
        return out
    }

    private fun buildMinimalAResponse(query: ByteArray, ip: ByteArray): ByteArray {
        val out = ByteArray(query.size + 16)
        System.arraycopy(query, 0, out, 0, query.size)
        // Standard response flags + ANCOUNT = 1
        out[2] = 0x81.toByte()
        out[3] = 0x80.toByte()
        out[6] = 0x00
        out[7] = 0x01
        val ansStart = query.size
        out[ansStart] = 0xC0.toByte()
        out[ansStart + 1] = 0x0C // pointer to offset 12
        out[ansStart + 2] = 0x00
        out[ansStart + 3] = 0x01 // TYPE A
        out[ansStart + 4] = 0x00
        out[ansStart + 5] = 0x01 // CLASS IN
        out[ansStart + 6] = 0x00
        out[ansStart + 7] = 0x00
        out[ansStart + 8] = 0x00
        out[ansStart + 9] = 0x3C // TTL 60
        out[ansStart + 10] = 0x00
        out[ansStart + 11] = 0x04 // RDLENGTH 4
        System.arraycopy(ip, 0, out, ansStart + 12, 4)
        return out
    }
}
