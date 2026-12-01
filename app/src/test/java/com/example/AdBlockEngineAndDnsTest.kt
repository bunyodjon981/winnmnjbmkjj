package com.example

import com.example.data.db.FilterRuleEntity
import com.example.domain.AdBlockEngine
import com.example.domain.AdCategory
import com.example.domain.FilterConfig
import com.example.domain.FilterDecision
import com.example.vpn.DnsPacketCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockEngineAndDnsTest {

    @Test
    fun `blocks major mobile and web ad domains while allowing clean domains`() {
        val engine = AdBlockEngine()
        engine.updateConfig(FilterConfig(blockAppAds = true, blockWebAds = true, blockTrackers = true))

        val d1 = engine.evaluateDomain("googleads.g.doubleclick.net")
        assertTrue(d1 is FilterDecision.Blocked)
        assertEquals(AdCategory.APP_AD, (d1 as FilterDecision.Blocked).category)

        val d2 = engine.evaluateDomain("pagead2.googlesyndication.com")
        assertTrue(d2 is FilterDecision.Blocked)
        assertEquals(AdCategory.WEB_AD, (d2 as FilterDecision.Blocked).category)

        val d3 = engine.evaluateDomain("ads.yandex.ru")
        assertTrue(d3 is FilterDecision.Blocked)

        val d4 = engine.evaluateDomain("mc.yandex.ru")
        assertTrue(d4 is FilterDecision.Blocked)
        assertEquals(AdCategory.TRACKER, (d4 as FilterDecision.Blocked).category)

        val d5 = engine.evaluateDomain("ads.someportal.uz")
        assertTrue(d5 is FilterDecision.Blocked)

        val clean1 = engine.evaluateDomain("kun.uz")
        assertTrue(clean1 is FilterDecision.Allowed)

        val clean2 = engine.evaluateDomain("wikipedia.org")
        assertTrue(clean2 is FilterDecision.Allowed)
    }

    @Test
    fun `custom allowlist overrides built-in blocklist and custom blocklist blocks domain`() {
        val engine = AdBlockEngine()
        engine.updateRules(
            listOf(
                FilterRuleEntity(domain = "doubleclick.net", isAllowlist = true),
                FilterRuleEntity(domain = "annoying-sponsor.uz", isAllowlist = false)
            )
        )

        assertTrue(engine.evaluateDomain("g.doubleclick.net") is FilterDecision.Allowed)
        val customBlocked = engine.evaluateDomain("sub.annoying-sponsor.uz")
        assertTrue(customBlocked is FilterDecision.Blocked)
        assertEquals(AdCategory.CUSTOM, (customBlocked as FilterDecision.Blocked).category)
    }

    @Test
    fun `dns packet codec parses ipv4 udp dns query and synthesizes zero-ip response`() {
        // Construct minimal IPv4 + UDP + DNS A query for "ads.test.com"
        val qname = byteArrayOf(
            3, 'a'.code.toByte(), 'd'.code.toByte(), 's'.code.toByte(),
            4, 't'.code.toByte(), 'e'.code.toByte(), 's'.code.toByte(), 't'.code.toByte(),
            3, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0
        )
        val dnsLen = 12 + qname.size + 4
        val udpLen = 8 + dnsLen
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)

        // IPv4 header
        packet[0] = 0x45
        packet[2] = ((totalLen ushr 8) and 0xFF).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[8] = 64
        packet[9] = 17 // UDP
        packet[12] = 10; packet[13] = 111; packet[14] = 222.toByte(); packet[15] = 1
        packet[16] = 10; packet[17] = 111; packet[18] = 222.toByte(); packet[19] = 2

        // UDP header (srcPort 54321, dstPort 53)
        packet[20] = (54321 ushr 8).toByte()
        packet[21] = (54321 and 0xFF).toByte()
        packet[22] = 0x00
        packet[23] = 53
        packet[24] = ((udpLen ushr 8) and 0xFF).toByte()
        packet[25] = (udpLen and 0xFF).toByte()

        // DNS header (TxID 0x1234, standard query, QDCOUNT = 1)
        packet[28] = 0x12
        packet[29] = 0x34
        packet[30] = 0x01
        packet[31] = 0x00
        packet[32] = 0x00
        packet[33] = 0x01

        System.arraycopy(qname, 0, packet, 40, qname.size)
        val qTypePos = 40 + qname.size
        packet[qTypePos] = 0x00; packet[qTypePos + 1] = 0x01 // Type A
        packet[qTypePos + 2] = 0x00; packet[qTypePos + 3] = 0x01 // Class IN

        val parsed = DnsPacketCodec.parseIpv4UdpDnsQuery(packet, totalLen)
        assertNotNull(parsed)
        assertEquals("ads.test.com", parsed!!.domain)
        assertEquals(1, parsed.qType)

        val response = DnsPacketCodec.buildBlockedDnsResponsePacket(parsed)
        // Verify swapped ports: srcPort == 53, dstPort == 54321
        val respSrcPort = ((response[20].toInt() and 0xFF) shl 8) or (response[21].toInt() and 0xFF)
        val respDstPort = ((response[22].toInt() and 0xFF) shl 8) or (response[23].toInt() and 0xFF)
        assertEquals(53, respSrcPort)
        assertEquals(54321, respDstPort)

        // Verify DNS QR=1 (0x81) and ANCOUNT=1
        assertEquals(0x81.toByte(), response[30])
        assertEquals(0x01.toByte(), response[35])

        // Last 4 bytes must be 0.0.0.0
        assertEquals(0.toByte(), response[response.size - 4])
        assertEquals(0.toByte(), response[response.size - 3])
        assertEquals(0.toByte(), response[response.size - 2])
        assertEquals(0.toByte(), response[response.size - 1])
    }
}
