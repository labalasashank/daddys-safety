package com.daddyssafety.core.model

/**
 * Pure Kotlin IPv4/UDP/DNS packet codec for Daddy's Safety's opt-in local DNS web filter.
 * Parses queried domain names and builds minimal RFC-1035 NXDOMAIN responses for blocked domains.
 * Zero external dependencies; fully unit-tested.
 */
object DnsPacketCodec {

    data class ParsedDnsQuery(
        val domain: String,
        val ipHeaderLen: Int,
        val udpOffset: Int,
        val dnsOffset: Int,
        val dnsLength: Int,
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int
    )

    fun parseIpv4UdpDnsQuery(packet: ByteArray, length: Int): ParsedDnsQuery? {
        if (length < 28) return null
        val version = (packet[0].toInt() shr 4) and 0x0F
        if (version != 4) return null
        val ipHeaderLen = (packet[0].toInt() and 0x0F) * 4
        if (ipHeaderLen < 20 || length < ipHeaderLen + 20) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP only

        val udpOffset = ipHeaderLen
        val srcPort = readU16(packet, udpOffset)
        val dstPort = readU16(packet, udpOffset + 2)
        if (dstPort != 53) return null

        val udpLen = readU16(packet, udpOffset + 4)
        val dnsOffset = udpOffset + 8
        val dnsLength = udpLen - 8
        if (dnsLength < 12 || dnsOffset + dnsLength > length) return null

        val flags = readU16(packet, dnsOffset + 2)
        val isResponse = (flags and 0x8000) != 0
        if (isResponse) return null

        val domain = parseQName(packet, dnsOffset, dnsOffset + 12, dnsOffset + dnsLength) ?: return null
        return ParsedDnsQuery(
            domain = domain.lowercase(),
            ipHeaderLen = ipHeaderLen,
            udpOffset = udpOffset,
            dnsOffset = dnsOffset,
            dnsLength = dnsLength,
            srcIp = packet.copyOfRange(12, 16),
            dstIp = packet.copyOfRange(16, 20),
            srcPort = srcPort,
            dstPort = dstPort
        )
    }

    /**
     * Checks whether [domain] should be blocked by [blockDomains] / [allowDomains].
     * Explicit allow rules win over block rules; matches exact domain or subdomain.
     */
    fun shouldBlock(
        domain: String,
        allowDomains: Set<String>,
        blockDomains: Set<String>
    ): Boolean {
        val clean = domain.trim().lowercase().removeSuffix(".")
        if (allowDomains.any { matchesDomainOrSubdomain(clean, it) }) return false
        return blockDomains.any { matchesDomainOrSubdomain(clean, it) }
    }

    private fun matchesDomainOrSubdomain(host: String, rule: String): Boolean {
        val r = rule.trim().lowercase().removeSuffix(".")
        if (r.isEmpty()) return false
        return host == r || host.endsWith(".$r")
    }

    /**
     * Builds a complete IPv4 + UDP + DNS NXDOMAIN (RCODE=3) response packet mirroring [query].
     */
    fun buildNxDomainResponse(requestPacket: ByteArray, query: ParsedDnsQuery): ByteArray {
        val dnsPayload = requestPacket.copyOfRange(query.dnsOffset, query.dnsOffset + query.dnsLength)
        // Set QR=1 (response), AA=1, keep RD, set RA=1, RCODE=3 (NXDOMAIN)
        val reqFlags = readU16(dnsPayload, 2)
        val rd = reqFlags and 0x0100
        val respFlags = 0x8183 or rd
        dnsPayload[2] = ((respFlags shr 8) and 0xFF).toByte()
        dnsPayload[3] = (respFlags and 0xFF).toByte()
        // ANCOUNT = NSCOUNT = ARCOUNT = 0
        for (i in 6 until 12) dnsPayload[i] = 0
        return wrapIpv4UdpPacket(
            srcIp = query.dstIp,
            dstIp = query.srcIp,
            srcPort = query.dstPort,
            dstPort = query.srcPort,
            payload = dnsPayload
        )
    }

    /**
     * Wraps a raw DNS response [payload] inside a valid IPv4 + UDP response packet.
     */
    fun wrapIpv4UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val out = ByteArray(totalLen)

        // IPv4 header
        out[0] = 0x45.toByte()
        out[1] = 0
        writeU16(out, 2, totalLen)
        writeU16(out, 4, 0)
        writeU16(out, 6, 0x4000) // Don't fragment
        out[8] = 64 // TTL
        out[9] = 17 // UDP
        System.arraycopy(srcIp, 0, out, 12, 4)
        System.arraycopy(dstIp, 0, out, 16, 4)
        val ipChecksum = ipv4Checksum(out, 0, 20)
        writeU16(out, 10, ipChecksum)

        // UDP header (checksum 0 allowed in IPv4)
        writeU16(out, 20, srcPort)
        writeU16(out, 22, dstPort)
        writeU16(out, 24, udpLen)
        writeU16(out, 26, 0)

        System.arraycopy(payload, 0, out, 28, payload.size)
        return out
    }

    private fun parseQName(packet: ByteArray, dnsStart: Int, start: Int, limit: Int): String? {
        var idx = start
        val labels = mutableListOf<String>()
        var jumps = 0
        while (idx < limit && jumps < 10) {
            val len = packet[idx].toInt() and 0xFF
            if (len == 0) break
            if ((len and 0xC0) == 0xC0) {
                if (idx + 1 >= limit) return null
                val ptr = ((len and 0x3F) shl 8) or (packet[idx + 1].toInt() and 0xFF)
                idx = dnsStart + ptr
                jumps++
                continue
            }
            if (idx + 1 + len > limit) return null
            val label = String(packet, idx + 1, len, Charsets.US_ASCII)
            labels.add(label)
            idx += 1 + len
        }
        return if (labels.isEmpty()) null else labels.joinToString(".")
    }

    private fun ipv4Checksum(buf: ByteArray, offset: Int, len: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + len) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            if ((sum and 0xFFFF0000.toInt()) != 0) {
                sum = (sum and 0xFFFF) + (sum ushr 16)
            }
            i += 2
        }
        return sum.inv() and 0xFFFF
    }

    private fun readU16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun writeU16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }
}
