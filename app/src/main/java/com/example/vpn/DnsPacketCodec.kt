package com.example.vpn

/**
 * Pure-Kotlin IPv4 + UDP + DNS packet parser and response builder for local DNS sinkhole filtering.
 */
object DnsPacketCodec {

    data class ParsedDnsQuery(
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val dnsPayload: ByteArray,
        val domain: String,
        val qType: Int,
        val questionEndOffsetInDns: Int
    ) {
        val queryTypeLabel: String
            get() = when (qType) {
                1 -> "A"
                28 -> "AAAA"
                65 -> "HTTPS"
                5 -> "CNAME"
                16 -> "TXT"
                else -> "DNS($qType)"
            }
    }

    fun parseIpv4UdpDnsQuery(packet: ByteArray, length: Int): ParsedDnsQuery? {
        if (length < 40) return null

        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihlBytes = (packet[0].toInt() and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes + 20) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // Only UDP

        val totalLen = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        val effectiveLen = minOf(length, totalLen)
        if (effectiveLen < ihlBytes + 20) return null

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)

        val srcPort = ((packet[ihlBytes].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihlBytes + 2].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLen = ((packet[ihlBytes + 4].toInt() and 0xFF) shl 8) or (packet[ihlBytes + 5].toInt() and 0xFF)
        val dnsOffset = ihlBytes + 8
        val dnsLen = minOf(effectiveLen - dnsOffset, udpLen - 8)
        if (dnsLen < 12) return null

        val dnsPayload = packet.copyOfRange(dnsOffset, dnsOffset + dnsLen)

        // Check QR bit (must be 0 = query) and QDCOUNT >= 1
        val flags = ((dnsPayload[2].toInt() and 0xFF) shl 8) or (dnsPayload[3].toInt() and 0xFF)
        if ((flags and 0x8000) != 0) return null
        val qdCount = ((dnsPayload[4].toInt() and 0xFF) shl 8) or (dnsPayload[5].toInt() and 0xFF)
        if (qdCount < 1) return null

        val parsedQname = parseQname(dnsPayload, 12) ?: return null
        val domain = parsedQname.first
        val qTypeOffset = parsedQname.second
        if (qTypeOffset + 4 > dnsPayload.size) return null

        val qType = ((dnsPayload[qTypeOffset].toInt() and 0xFF) shl 8) or
            (dnsPayload[qTypeOffset + 1].toInt() and 0xFF)

        return ParsedDnsQuery(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            domain = domain,
            qType = qType,
            questionEndOffsetInDns = qTypeOffset + 4
        )
    }

    private fun parseQname(dns: ByteArray, startOffset: Int): Pair<String, Int>? {
        val sb = StringBuilder()
        var pos = startOffset
        var endPos = -1
        var jumped = false
        var safety = 0

        while (pos < dns.size && safety < 128) {
            safety++
            val len = dns[pos].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endPos = pos + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (pos + 1 >= dns.size) return null
                if (!jumped) endPos = pos + 2
                val ptr = ((len and 0x3F) shl 8) or (dns[pos + 1].toInt() and 0xFF)
                if (ptr >= dns.size) return null
                pos = ptr
                jumped = true
                continue
            }
            if (len > 63 || pos + 1 + len > dns.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 1..len) {
                sb.append((dns[pos + i].toInt() and 0xFF).toChar())
            }
            pos += 1 + len
        }

        if (endPos < 0 || sb.isEmpty()) return null
        return sb.toString().lowercase() to endPos
    }

    /**
     * Synthesizes a fast-fail DNS response:
     * - A (1): 0.0.0.0 with 120s TTL
     * - AAAA (28): :: with 120s TTL
     * - Other (e.g., HTTPS 65): NXDOMAIN (RCODE=3)
     */
    fun buildBlockedDnsResponsePacket(query: ParsedDnsQuery): ByteArray {
        val questionLen = query.questionEndOffsetInDns.coerceIn(12, query.dnsPayload.size)

        val dnsResponse: ByteArray = when (query.qType) {
            1 -> {
                // Header (12) + Question + Answer RR (16 bytes for A record 0.0.0.0)
                val out = ByteArray(questionLen + 16)
                System.arraycopy(query.dnsPayload, 0, out, 0, questionLen)
                out[2] = 0x81.toByte()
                out[3] = 0x80.toByte()
                out[4] = 0x00; out[5] = 0x01 // QDCOUNT = 1
                out[6] = 0x00; out[7] = 0x01 // ANCOUNT = 1
                out[8] = 0x00; out[9] = 0x00
                out[10] = 0x00; out[11] = 0x00

                var p = questionLen
                out[p++] = 0xC0.toByte(); out[p++] = 0x0C // Name pointer to offset 12
                out[p++] = 0x00; out[p++] = 0x01 // Type A
                out[p++] = 0x00; out[p++] = 0x01 // Class IN
                out[p++] = 0x00; out[p++] = 0x00; out[p++] = 0x00; out[p++] = 0x78 // TTL 120s
                out[p++] = 0x00; out[p++] = 0x04 // RDLENGTH = 4
                out[p++] = 0x00; out[p++] = 0x00; out[p++] = 0x00; out[p] = 0x00 // 0.0.0.0
                out
            }

            28 -> {
                // Header (12) + Question + Answer RR (28 bytes for AAAA record ::)
                val out = ByteArray(questionLen + 28)
                System.arraycopy(query.dnsPayload, 0, out, 0, questionLen)
                out[2] = 0x81.toByte()
                out[3] = 0x80.toByte()
                out[4] = 0x00; out[5] = 0x01
                out[6] = 0x00; out[7] = 0x01
                out[8] = 0x00; out[9] = 0x00
                out[10] = 0x00; out[11] = 0x00

                var p = questionLen
                out[p++] = 0xC0.toByte(); out[p++] = 0x0C
                out[p++] = 0x00; out[p++] = 0x1C // Type AAAA (28)
                out[p++] = 0x00; out[p++] = 0x01 // Class IN
                out[p++] = 0x00; out[p++] = 0x00; out[p++] = 0x00; out[p++] = 0x78 // TTL 120s
                out[p++] = 0x00; out[p++] = 0x10 // RDLENGTH = 16
                // Remaining 16 bytes default to 0x00 (::)
                out
            }

            else -> {
                // NXDOMAIN response
                val out = ByteArray(questionLen)
                System.arraycopy(query.dnsPayload, 0, out, 0, questionLen)
                out[2] = 0x81.toByte()
                out[3] = 0x83.toByte() // RCODE = 3 (NXDOMAIN)
                out[4] = 0x00; out[5] = 0x01
                out[6] = 0x00; out[7] = 0x00
                out[8] = 0x00; out[9] = 0x00
                out[10] = 0x00; out[11] = 0x00
                out
            }
        }

        return wrapDnsResponsePacket(query, dnsResponse, dnsResponse.size)
    }

    /**
     * Wraps a DNS response payload into a valid IPv4 + UDP packet addressed back to the querying app.
     */
    fun wrapDnsResponsePacket(
        query: ParsedDnsQuery,
        dnsResponse: ByteArray,
        dnsLength: Int
    ): ByteArray {
        val ipHeaderLen = 20
        val udpHeaderLen = 8
        val udpLen = udpHeaderLen + dnsLength
        val totalLen = ipHeaderLen + udpLen

        val packet = ByteArray(totalLen)

        // IPv4 Header
        packet[0] = 0x45 // Version 4, IHL 5 (20 bytes)
        packet[1] = 0x00 // TOS
        packet[2] = ((totalLen ushr 8) and 0xFF).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[4] = 0x00; packet[5] = 0x01 // Identification
        packet[6] = 0x40; packet[7] = 0x00 // Don't Fragment
        packet[8] = 64 // TTL
        packet[9] = 17 // UDP
        // Checksum at [10..11] computed below
        // Swap source and destination IPs
        System.arraycopy(query.dstIp, 0, packet, 12, 4)
        System.arraycopy(query.srcIp, 0, packet, 16, 4)

        val ipChecksum = computeIpv4Checksum(packet, ipHeaderLen)
        packet[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()

        // UDP Header (swap source and destination ports)
        packet[20] = ((query.dstPort ushr 8) and 0xFF).toByte()
        packet[21] = (query.dstPort and 0xFF).toByte()
        packet[22] = ((query.srcPort ushr 8) and 0xFF).toByte()
        packet[23] = (query.srcPort and 0xFF).toByte()
        packet[24] = ((udpLen ushr 8) and 0xFF).toByte()
        packet[25] = (udpLen and 0xFF).toByte()
        // UDP checksum at [26..27] computed below

        System.arraycopy(dnsResponse, 0, packet, 28, dnsLength)

        val udpChecksum = computeUdpChecksum(packet, ipHeaderLen, udpLen)
        packet[26] = ((udpChecksum ushr 8) and 0xFF).toByte()
        packet[27] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    private fun computeIpv4Checksum(packet: ByteArray, length: Int): Int {
        var sum = 0
        var i = 0
        while (i < length) {
            if (i == 10) {
                i += 2
                continue
            }
            val word = ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun computeUdpChecksum(packet: ByteArray, udpOffset: Int, udpLen: Int): Int {
        var sum = 0
        // Pseudo-header: srcIp (4 bytes) + dstIp (4 bytes)
        for (i in 12 until 20 step 2) {
            sum += ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
        }
        // Protocol (17) + UDP length
        sum += 17
        sum += udpLen

        // UDP header + payload
        var i = 0
        while (i + 1 < udpLen) {
            val pos = udpOffset + i
            if (i == 6) { // Skip checksum field
                i += 2
                continue
            }
            sum += ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < udpLen) {
            sum += (packet[udpOffset + i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val result = sum.inv() and 0xFFFF
        return if (result == 0) 0xFFFF else result
    }
}
