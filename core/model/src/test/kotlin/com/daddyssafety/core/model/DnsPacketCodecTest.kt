package com.daddyssafety.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsPacketCodecTest {

    private fun buildSampleIpv4DnsQuery(domain: String): ByteArray {
        val dns = mutableListOf<Byte>()
        // Header (12 bytes): ID=0x1234, RD=1, QDCOUNT=1
        dns.addAll(listOf(0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00).map { it.toByte() })
        domain.split('.').forEach { label ->
            dns.add(label.length.toByte())
            label.forEach { dns.add(it.code.toByte()) }
        }
        dns.add(0) // root
        dns.addAll(listOf(0x00, 0x01, 0x00, 0x01).map { it.toByte() }) // QTYPE=A, QCLASS=IN

        val dnsBytes = dns.toByteArray()
        val udpLen = 8 + dnsBytes.size
        val totalLen = 20 + udpLen
        val pkt = ByteArray(totalLen)
        pkt[0] = 0x45
        pkt[2] = (totalLen shr 8).toByte()
        pkt[3] = totalLen.toByte()
        pkt[9] = 17 // UDP
        pkt[12] = 10; pkt[13] = 8; pkt[14] = 0; pkt[15] = 2 // src 10.8.0.2
        pkt[16] = 10; pkt[17] = 8; pkt[18] = 0; pkt[19] = 1 // dst 10.8.0.1
        pkt[20] = 0xC0.toByte(); pkt[21] = 0x01 // srcPort 49153
        pkt[22] = 0; pkt[23] = 53 // dstPort 53
        pkt[24] = (udpLen shr 8).toByte(); pkt[25] = udpLen.toByte()
        System.arraycopy(dnsBytes, 0, pkt, 28, dnsBytes.size)
        return pkt
    }

    @Test
    fun parseAndBuildNxDomain_roundTripsDomainAndRcode3() {
        val pkt = buildSampleIpv4DnsQuery("sub.blocked.example")
        val q = DnsPacketCodec.parseIpv4UdpDnsQuery(pkt, pkt.size)
        assertNotNull(q)
        assertEquals("sub.blocked.example", q!!.domain)
        assertEquals(53, q.dstPort)

        val resp = DnsPacketCodec.buildNxDomainResponse(pkt, q)
        // QR=1, RCODE=3 (NXDOMAIN)
        val rcode = resp[28 + 3].toInt() and 0x0F
        assertEquals(3, rcode)
        assertTrue((resp[28 + 2].toInt() and 0x80) != 0)
        // Swapped ports: response comes from port 53
        assertEquals(53, ((resp[20].toInt() and 0xFF) shl 8) or (resp[21].toInt() and 0xFF))
    }

    @Test
    fun shouldBlock_matchesSubdomainsAndPrefersAllow() {
        assertTrue(DnsPacketCodec.shouldBlock("m.tiktok.com", emptySet(), setOf("tiktok.com")))
        assertFalse(DnsPacketCodec.shouldBlock("edu.tiktok.com", setOf("edu.tiktok.com"), setOf("tiktok.com")))
        assertFalse(DnsPacketCodec.shouldBlock("wikipedia.org", emptySet(), setOf("tiktok.com")))
    }
}
