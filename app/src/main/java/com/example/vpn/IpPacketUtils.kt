package com.example.vpn

import java.net.InetAddress

object IpPacketUtils {
  const val PROTO_TCP = 6
  const val PROTO_UDP = 17

  const val TCP_FIN = 0x01
  const val TCP_SYN = 0x02
  const val TCP_RST = 0x04
  const val TCP_PSH = 0x08
  const val TCP_ACK = 0x10

  fun getIpVersion(packet: ByteArray, length: Int): Int =
    if (length < 1) 0 else (packet[0].toInt() ushr 4) and 0x0F

  fun getIpHeaderLength(packet: ByteArray): Int = (packet[0].toInt() and 0x0F) * 4

  fun getProtocol(packet: ByteArray): Int = packet[9].toInt() and 0xFF

  fun getSrcIpBytes(packet: ByteArray): ByteArray = packet.copyOfRange(12, 16)

  fun getDstIpBytes(packet: ByteArray): ByteArray = packet.copyOfRange(16, 20)

  fun getDstIpInt(packet: ByteArray): Int =
    ((packet[16].toInt() and 0xFF) shl 24) or
      ((packet[17].toInt() and 0xFF) shl 16) or
      ((packet[18].toInt() and 0xFF) shl 8) or
      (packet[19].toInt() and 0xFF)

  fun getSrcPort(packet: ByteArray, ipHeaderLen: Int): Int =
    ((packet[ipHeaderLen].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 1].toInt() and 0xFF)

  fun getDstPort(packet: ByteArray, ipHeaderLen: Int): Int =
    ((packet[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 3].toInt() and 0xFF)

  fun getTcpSeq(packet: ByteArray, ipHeaderLen: Int): Long =
    ((packet[ipHeaderLen + 4].toLong() and 0xFF) shl 24) or
      ((packet[ipHeaderLen + 5].toLong() and 0xFF) shl 16) or
      ((packet[ipHeaderLen + 6].toLong() and 0xFF) shl 8) or
      (packet[ipHeaderLen + 7].toLong() and 0xFF)

  fun getTcpAck(packet: ByteArray, ipHeaderLen: Int): Long =
    ((packet[ipHeaderLen + 8].toLong() and 0xFF) shl 24) or
      ((packet[ipHeaderLen + 9].toLong() and 0xFF) shl 16) or
      ((packet[ipHeaderLen + 10].toLong() and 0xFF) shl 8) or
      (packet[ipHeaderLen + 11].toLong() and 0xFF)

  fun getTcpHeaderLength(packet: ByteArray, ipHeaderLen: Int): Int =
    ((packet[ipHeaderLen + 12].toInt() ushr 4) and 0x0F) * 4

  fun getTcpFlags(packet: ByteArray, ipHeaderLen: Int): Int =
    packet[ipHeaderLen + 13].toInt() and 0xFF

  fun buildIpv4UdpPacket(
    srcIp: ByteArray,
    dstIp: ByteArray,
    srcPort: Int,
    dstPort: Int,
    payload: ByteArray,
    ipId: Int,
  ): ByteArray {
    val udpLen = 8 + payload.size
    val totalLen = 20 + udpLen
    val pkt = ByteArray(totalLen)

    // IPv4 Header
    pkt[0] = 0x45.toByte()
    pkt[1] = 0x00
    pkt[2] = ((totalLen ushr 8) and 0xFF).toByte()
    pkt[3] = (totalLen and 0xFF).toByte()
    pkt[4] = ((ipId ushr 8) and 0xFF).toByte()
    pkt[5] = (ipId and 0xFF).toByte()
    pkt[6] = 0x40.toByte() // DF
    pkt[7] = 0x00
    pkt[8] = 64.toByte() // TTL
    pkt[9] = PROTO_UDP.toByte()
    System.arraycopy(srcIp, 0, pkt, 12, 4)
    System.arraycopy(dstIp, 0, pkt, 16, 4)
    writeChecksum(pkt, 10, computeIpChecksum(pkt))

    // UDP Header
    pkt[20] = ((srcPort ushr 8) and 0xFF).toByte()
    pkt[21] = (srcPort and 0xFF).toByte()
    pkt[22] = ((dstPort ushr 8) and 0xFF).toByte()
    pkt[23] = (dstPort and 0xFF).toByte()
    pkt[24] = ((udpLen ushr 8) and 0xFF).toByte()
    pkt[25] = (udpLen and 0xFF).toByte()
    System.arraycopy(payload, 0, pkt, 28, payload.size)

    var udpSum = computeTransportChecksum(pkt, PROTO_UDP, 20, udpLen)
    if (udpSum == 0) udpSum = 0xFFFF
    writeChecksum(pkt, 26, udpSum)
    return pkt
  }

  fun buildIpv4TcpPacket(
    srcIp: ByteArray,
    dstIp: ByteArray,
    srcPort: Int,
    dstPort: Int,
    seq: Long,
    ack: Long,
    flags: Int,
    window: Int = 65535,
    payload: ByteArray = ByteArray(0),
    ipId: Int,
  ): ByteArray {
    val tcpLen = 20 + payload.size
    val totalLen = 20 + tcpLen
    val pkt = ByteArray(totalLen)

    // IPv4 Header
    pkt[0] = 0x45.toByte()
    pkt[1] = 0x00
    pkt[2] = ((totalLen ushr 8) and 0xFF).toByte()
    pkt[3] = (totalLen and 0xFF).toByte()
    pkt[4] = ((ipId ushr 8) and 0xFF).toByte()
    pkt[5] = (ipId and 0xFF).toByte()
    pkt[6] = 0x40.toByte()
    pkt[7] = 0x00
    pkt[8] = 64.toByte()
    pkt[9] = PROTO_TCP.toByte()
    System.arraycopy(srcIp, 0, pkt, 12, 4)
    System.arraycopy(dstIp, 0, pkt, 16, 4)
    writeChecksum(pkt, 10, computeIpChecksum(pkt))

    // TCP Header (20 bytes)
    pkt[20] = ((srcPort ushr 8) and 0xFF).toByte()
    pkt[21] = (srcPort and 0xFF).toByte()
    pkt[22] = ((dstPort ushr 8) and 0xFF).toByte()
    pkt[23] = (dstPort and 0xFF).toByte()

    pkt[24] = ((seq ushr 24) and 0xFF).toByte()
    pkt[25] = ((seq ushr 16) and 0xFF).toByte()
    pkt[26] = ((seq ushr 8) and 0xFF).toByte()
    pkt[27] = (seq and 0xFF).toByte()

    pkt[28] = ((ack ushr 24) and 0xFF).toByte()
    pkt[29] = ((ack ushr 16) and 0xFF).toByte()
    pkt[30] = ((ack ushr 8) and 0xFF).toByte()
    pkt[31] = (ack and 0xFF).toByte()

    pkt[32] = 0x50.toByte() // data offset = 5 (20 bytes)
    pkt[33] = (flags and 0xFF).toByte()
    pkt[34] = ((window ushr 8) and 0xFF).toByte()
    pkt[35] = (window and 0xFF).toByte()

    if (payload.isNotEmpty()) {
      System.arraycopy(payload, 0, pkt, 40, payload.size)
    }

    val tcpSum = computeTransportChecksum(pkt, PROTO_TCP, 20, tcpLen)
    writeChecksum(pkt, 36, tcpSum)
    return pkt
  }

  private fun computeIpChecksum(pkt: ByteArray): Int {
    var sum = 0
    for (i in 0 until 20 step 2) {
      if (i == 10) continue
      sum += ((pkt[i].toInt() and 0xFF) shl 8) or (pkt[i + 1].toInt() and 0xFF)
    }
    while ((sum ushr 16) != 0) {
      sum = (sum and 0xFFFF) + (sum ushr 16)
    }
    return sum.inv() and 0xFFFF
  }

  private fun computeTransportChecksum(pkt: ByteArray, proto: Int, start: Int, len: Int): Int {
    var sum = 0
    // Pseudo-header: srcIp(12..15), dstIp(16..19)
    for (i in 12 until 20 step 2) {
      sum += ((pkt[i].toInt() and 0xFF) shl 8) or (pkt[i + 1].toInt() and 0xFF)
    }
    sum += proto
    sum += len

    var i = start
    val end = start + len
    while (i + 1 < end) {
      sum += ((pkt[i].toInt() and 0xFF) shl 8) or (pkt[i + 1].toInt() and 0xFF)
      i += 2
    }
    if (i < end) {
      sum += (pkt[i].toInt() and 0xFF) shl 8
    }
    while ((sum ushr 16) != 0) {
      sum = (sum and 0xFFFF) + (sum ushr 16)
    }
    return sum.inv() and 0xFFFF
  }

  private fun writeChecksum(pkt: ByteArray, offset: Int, checksum: Int) {
    pkt[offset] = ((checksum ushr 8) and 0xFF).toByte()
    pkt[offset + 1] = (checksum and 0xFF).toByte()
  }

  fun formatIp(bytes: ByteArray): String =
    InetAddress.getByAddress(bytes).hostAddress ?: "0.0.0.0"
}
