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
    fun `parseWireGuardConf extracts endpoint host port and address`() {
        val conf = """
            [Interface]
            PrivateKey = dummy
            Address = 10.7.0.2/32

            [Peer]
            PublicKey = dummyPeer
            Endpoint = 185.10.20.30:51820
        """.trimIndent()

        val parsed = RelaySupport.parseWireGuardConf(conf)
        assertNotNull(parsed)
        assertEquals("185.10.20.30", parsed!!.endpointHost)
        assertEquals(51820, parsed.endpointPort)
        assertEquals("10.7.0.2/32", parsed.interfaceAddress)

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
