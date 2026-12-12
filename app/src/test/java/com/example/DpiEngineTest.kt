package com.example

import com.example.data.ZapretDefaults
import com.example.dpi.DpiDesyncEngine
import com.example.dpi.FilterRuleMatcher
import com.example.dpi.HttpHostInspector
import com.example.dpi.TlsSniExtractor
import com.example.model.FilterRuleEntity
import com.example.model.IpsetMode
import com.example.model.ListCategory
import com.example.vpn.IpPacketUtils
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DpiEngineTest {

  private fun buildMinimalClientHello(hostname: String): ByteArray {
    val hostBytes = hostname.toByteArray(Charsets.US_ASCII)
    val sniPayload = ByteArrayOutputStream().apply {
      val listLen = hostBytes.size + 3
      write((listLen shr 8) and 0xFF)
      write(listLen and 0xFF)
      write(0x00)
      write((hostBytes.size shr 8) and 0xFF)
      write(hostBytes.size and 0xFF)
      write(hostBytes)
    }.toByteArray()

    val extensions = ByteArrayOutputStream().apply {
      write(0x00); write(0x00)
      write((sniPayload.size shr 8) and 0xFF)
      write(sniPayload.size and 0xFF)
      write(sniPayload)
    }.toByteArray()

    val body = ByteArrayOutputStream().apply {
      write(0x03); write(0x03)
      write(ByteArray(32) { 0x11 })
      write(0x00)
      write(0x00); write(0x02); write(0x13); write(0x01)
      write(0x01); write(0x00)
      write((extensions.size shr 8) and 0xFF)
      write(extensions.size and 0xFF)
      write(extensions)
    }.toByteArray()

    val handshake = ByteArrayOutputStream().apply {
      write(0x01)
      write((body.size shr 16) and 0xFF)
      write((body.size shr 8) and 0xFF)
      write(body.size and 0xFF)
      write(body)
    }.toByteArray()

    return ByteArrayOutputStream().apply {
      write(0x16)
      write(0x03); write(0x01)
      write((handshake.size shr 8) and 0xFF)
      write(handshake.size and 0xFF)
      write(handshake)
    }.toByteArray()
  }

  @Test
  fun `tls sni extraction and v2 alt14 desync plan`() {
    val clientHello = buildMinimalClientHello("discord.com")
    val sni = TlsSniExtractor.extractSni(clientHello)
    assertNotNull(sni)
    assertEquals("discord.com", sni!!.hostname)

    val strategies = ZapretDefaults.defaultStrategies()
    assertTrue(strategies.any { it.id == "alt14" })
    assertTrue(strategies.any { it.id == "fake_tls_auto_alt4" })

    val alt14 = strategies.first { it.id == "alt14" }
    val plan = DpiDesyncEngine.planTlsDesync(clientHello, sni, alt14)
    assertTrue("Expected multiple TCP segments", plan.segments.size >= 3)

    val fragmented = DpiDesyncEngine.splitIntoMultipleTlsRecords(clientHello, sni, 4)
    assertTrue(fragmented.size > clientHello.size)
    assertEquals(0x16, fragmented[0].toInt() and 0xFF)
  }

  @Test
  fun `http host case transform preserves request validity`() {
    val req = "GET / HTTP/1.1\r\nHost: youtube.com\r\nConnection: close\r\n\r\n".toByteArray()
    assertEquals("youtube.com", HttpHostInspector.extractHost(req))
    val transformed = String(HttpHostInspector.transformHttp(req, hostCase = true, hostNoSpace = false))
    assertTrue(transformed.contains("\r\nhOsT: youtube.com\r\n"))
  }

  @Test
  fun `filter rule matcher honors v2 user lists google video and game filter`() {
    val rules =
      ZapretDefaults.defaultFilterRules() +
        listOf(
          FilterRuleEntity(category = ListCategory.GENERAL_USER, pattern = "custom-app.io"),
          FilterRuleEntity(category = ListCategory.EXCLUDE_USER, pattern = "local-bank.ru"),
        )
    val matcher = FilterRuleMatcher(rules)
    val cfIp = (162 shl 24) or (159 shl 16) or (135 shl 8) or 1
    val lanIp = (192 shl 24) or (168 shl 16) or (1 shl 8) or 10

    assertTrue(matcher.shouldDesync("discord.com", cfIp, 443, IpsetMode.LOADED, true))
    assertTrue(matcher.shouldDesync("custom-app.io", 0x01010101, 443, IpsetMode.LOADED, true))
    assertTrue(matcher.isGoogleVideoHost("rr1---sn.googlevideo.com"))
    assertFalse(matcher.isGoogleVideoHost("discord.com"))
    assertFalse(matcher.shouldDesync("local-bank.ru", cfIp, 443, IpsetMode.LOADED, true))
    assertFalse(matcher.shouldDesync("discord.com", lanIp, 443, IpsetMode.LOADED, true))
    assertFalse(matcher.shouldDesync(null, cfIp, 27015, IpsetMode.ANY, gameFilterEnabled = true))
    assertFalse(matcher.shouldDesync("discord.com", cfIp, 443, IpsetMode.NONE, true))
  }

  @Test
  fun `ipv4 packet builders set valid headers`() {
    val src = byteArrayOf(10, 10, 0, 2)
    val dst = byteArrayOf(1, 1, 1, 1)
    val udp = IpPacketUtils.buildIpv4UdpPacket(src, dst, 51000, 53, byteArrayOf(1, 2, 3, 4), 1)
    assertEquals(4, IpPacketUtils.getIpVersion(udp, udp.size))
    assertEquals(IpPacketUtils.PROTO_UDP, IpPacketUtils.getProtocol(udp))
    assertEquals(53, IpPacketUtils.getDstPort(udp, 20))

    val tcp = IpPacketUtils.buildIpv4TcpPacket(src, dst, 52000, 443, 100L, 200L, IpPacketUtils.TCP_SYN or IpPacketUtils.TCP_ACK, ipId = 2)
    assertEquals(IpPacketUtils.PROTO_TCP, IpPacketUtils.getProtocol(tcp))
    assertEquals(443, IpPacketUtils.getDstPort(tcp, 20))
    assertEquals(100L, IpPacketUtils.getTcpSeq(tcp, 20))
  }
}
