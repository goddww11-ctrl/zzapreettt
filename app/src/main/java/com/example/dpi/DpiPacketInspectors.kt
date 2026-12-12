package com.example.dpi

import com.example.model.DesyncMethod
import com.example.model.FilterRuleEntity
import com.example.model.IpsetMode
import com.example.model.ListCategory
import com.example.model.StrategyEntity
import java.io.ByteArrayOutputStream
import kotlin.math.min

data class SniParseResult(
  val hostname: String,
  val sniStartOffset: Int,
  val sniEndOffset: Int,
)

object TlsSniExtractor {
  fun extractSni(data: ByteArray): SniParseResult? {
    if (data.size < 43) return null
    if ((data[0].toInt() and 0xFF) != 0x16) return null
    if ((data[1].toInt() and 0xFF) != 0x03) return null
    if ((data[5].toInt() and 0xFF) != 0x01) return null

    var pos = 5 + 4
    if (pos + 34 > data.size) return null
    pos += 2 + 32

    if (pos + 1 > data.size) return null
    val sessionIdLen = data[pos].toInt() and 0xFF
    pos += 1 + sessionIdLen

    if (pos + 2 > data.size) return null
    val cipherLen = ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
    pos += 2 + cipherLen

    if (pos + 1 > data.size) return null
    val compLen = data[pos].toInt() and 0xFF
    pos += 1 + compLen

    if (pos + 2 > data.size) return null
    val extTotalLen = ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
    pos += 2
    val extEnd = min(data.size, pos + extTotalLen)

    while (pos + 4 <= extEnd) {
      val extType = ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
      val extLen = ((data[pos + 2].toInt() and 0xFF) shl 8) or (data[pos + 3].toInt() and 0xFF)
      pos += 4
      if (pos + extLen > extEnd) break

      if (extType == 0x0000 && extLen >= 5) {
        var sniPos = pos + 2
        while (sniPos + 3 <= pos + extLen) {
          val nameType = data[sniPos].toInt() and 0xFF
          val nameLen = ((data[sniPos + 1].toInt() and 0xFF) shl 8) or (data[sniPos + 2].toInt() and 0xFF)
          sniPos += 3
          if (sniPos + nameLen > pos + extLen) break
          if (nameType == 0x00 && nameLen > 0) {
            val host = String(data, sniPos, nameLen, Charsets.US_ASCII)
            return SniParseResult(
              hostname = host,
              sniStartOffset = sniPos,
              sniEndOffset = sniPos + nameLen,
            )
          }
          sniPos += nameLen
        }
      }
      pos += extLen
    }
    return null
  }
}

object HttpHostInspector {
  private val httpMethods = listOf("GET ", "POST ", "HEAD ", "PUT ", "DELETE ", "OPTIONS ", "PATCH ")

  fun isHttpRequest(data: ByteArray): Boolean {
    if (data.size < 16) return false
    val head = String(data, 0, min(10, data.size), Charsets.US_ASCII)
    return httpMethods.any { head.startsWith(it) }
  }

  fun extractHost(data: ByteArray): String? {
    if (!isHttpRequest(data)) return null
    val text = String(data, 0, min(1024, data.size), Charsets.ISO_8859_1)
    for (line in text.split("\r\n")) {
      if (line.startsWith("Host:", ignoreCase = true)) {
        return line.substringAfter(":").trim().substringBefore(":")
      }
    }
    return null
  }

  fun transformHttp(data: ByteArray, hostCase: Boolean, hostNoSpace: Boolean): ByteArray {
    if (!hostCase && !hostNoSpace) return data
    val text = String(data, Charsets.ISO_8859_1)
    val idx = text.indexOf("\r\nHost:", ignoreCase = true)
    if (idx < 0) return data
    val headerStart = idx + 2
    val replacement =
      when {
        hostCase && hostNoSpace -> "hOsT:"
        hostCase -> "hOsT: "
        else -> "Host:"
      }
    val colonIdx = text.indexOf(':', headerStart)
    if (colonIdx < 0) return data
    var valueStart = colonIdx + 1
    if (hostNoSpace) {
      while (valueStart < text.length && text[valueStart] == ' ') valueStart++
    } else if (valueStart < text.length && text[valueStart] == ' ') {
      valueStart++
    }
    val out = text.substring(0, headerStart) + replacement + text.substring(valueStart)
    return out.toByteArray(Charsets.ISO_8859_1)
  }
}

data class DesyncPlan(
  val segments: List<ByteArray>,
  val delayBetweenMs: Long,
  val sendOobUrgent: Boolean,
  val techniqueLabel: String,
)

object DpiDesyncEngine {

  fun planTlsDesync(
    payload: ByteArray,
    sni: SniParseResult?,
    strategy: StrategyEntity,
  ): DesyncPlan {
    val transformed =
      if (strategy.tlsRecordSplit && payload.size > 10 && (payload[0].toInt() and 0xFF) == 0x16) {
        splitIntoMultipleTlsRecords(payload, sni, strategy.tlsRecordSplitChunks.coerceIn(2, 6))
      } else {
        payload
      }

    val cutPoints = computeTcpSplitPoints(transformed.size, sni, strategy)
    val segments = sliceAtPoints(transformed, cutPoints)
    val sendOob = strategy.useOob || strategy.desyncMethod == DesyncMethod.OOB
    val label = buildString {
      append(strategy.desyncMethod.cliName)
      if (strategy.tlsRecordSplit) append("+tlsrec(${strategy.tlsRecordSplitChunks})")
      if (sendOob) append("+oob")
    }
    return DesyncPlan(
      segments = segments,
      delayBetweenMs = strategy.splitDelayMs.coerceIn(0, 15).toLong(),
      sendOobUrgent = sendOob,
      techniqueLabel = label,
    )
  }

  fun planHttpDesync(payload: ByteArray, strategy: StrategyEntity): DesyncPlan {
    val transformed =
      HttpHostInspector.transformHttp(
        data = payload,
        hostCase = strategy.httpHostCase,
        hostNoSpace = strategy.httpHostNoSpace,
      )
    val splitIndex = strategy.splitPos.coerceIn(1, (transformed.size - 1).coerceAtLeast(1))
    val segments =
      if (transformed.size > splitIndex + 1) {
        listOf(
          transformed.copyOfRange(0, splitIndex),
          transformed.copyOfRange(splitIndex, transformed.size),
        )
      } else {
        listOf(transformed)
      }
    val label = if (strategy.httpHostCase) "http-split+hostcase" else "http-split"
    return DesyncPlan(
      segments = segments,
      delayBetweenMs = strategy.splitDelayMs.coerceIn(0, 10).toLong(),
      sendOobUrgent = false,
      techniqueLabel = label,
    )
  }

  fun splitIntoMultipleTlsRecords(
    record: ByteArray,
    sni: SniParseResult?,
    chunks: Int,
  ): ByteArray {
    if (record.size <= 12) return record
    val recLen = ((record[3].toInt() and 0xFF) shl 8) or (record[4].toInt() and 0xFF)
    if (5 + recLen > record.size) return record

    val verMajor = record[1]
    val verMinor = record[2]
    val body = record.copyOfRange(5, 5 + recLen)
    val trailing =
      if (5 + recLen < record.size) record.copyOfRange(5 + recLen, record.size) else ByteArray(0)

    val splitOffsets = sortedSetOf<Int>()
    if (sni != null) {
      val sniBodyStart = (sni.sniStartOffset - 5).coerceIn(2, body.size - 2)
      val sniBodyMid = ((sni.sniStartOffset + sni.sniEndOffset) / 2) - 5
      if (sniBodyStart in 2 until body.size - 1) splitOffsets.add(sniBodyStart)
      if (sniBodyMid in 2 until body.size - 1) splitOffsets.add(sniBodyMid)
    }
    var step = 1
    while (splitOffsets.size < chunks - 1 && step < chunks) {
      val candidate = ((body.size * step) / chunks).coerceIn(2, (body.size - 1).coerceAtLeast(2))
      if (candidate in 2 until body.size) {
        splitOffsets.add(candidate)
      }
      step++
    }

    if (splitOffsets.isEmpty()) return record

    val out = ByteArrayOutputStream(record.size + splitOffsets.size * 5)
    var prev = 0
    for (cut in splitOffsets) {
      if (cut <= prev || cut >= body.size) continue
      writeTlsRecord(out, verMajor, verMinor, body, prev, cut)
      prev = cut
    }
    if (prev < body.size) {
      writeTlsRecord(out, verMajor, verMinor, body, prev, body.size)
    }
    if (trailing.isNotEmpty()) {
      out.write(trailing)
    }
    return out.toByteArray()
  }

  private fun writeTlsRecord(
    out: ByteArrayOutputStream,
    verMajor: Byte,
    verMinor: Byte,
    body: ByteArray,
    from: Int,
    to: Int,
  ) {
    val len = to - from
    out.write(0x16)
    out.write(verMajor.toInt() and 0xFF)
    out.write(verMinor.toInt() and 0xFF)
    out.write((len shr 8) and 0xFF)
    out.write(len and 0xFF)
    out.write(body, from, len)
  }

  private fun computeTcpSplitPoints(
    totalLen: Int,
    sni: SniParseResult?,
    strategy: StrategyEntity,
  ): List<Int> {
    if (totalLen < 8) return emptyList()
    val pts = sortedSetOf<Int>()
    val p1 = strategy.splitPos.coerceIn(1, totalLen - 2)
    pts.add(p1)
    if (totalLen > 6 && p1 < 5) pts.add(5)

    when (strategy.desyncMethod) {
      DesyncMethod.MULTISPLIT,
      DesyncMethod.FAKE_TLS_SPLIT,
      DesyncMethod.DISORDER -> {
        if (sni != null) {
          val sniMid = ((sni.sniStartOffset + sni.sniEndOffset) / 2).coerceIn(2, totalLen - 1)
          pts.add(sniMid)
        } else {
          pts.add((totalLen / 3).coerceIn(2, totalLen - 1))
        }
        val third = ((totalLen * 2) / 3).coerceIn(3, totalLen - 1)
        if (third > p1) pts.add(third)
      }
      DesyncMethod.SPLIT,
      DesyncMethod.OOB,
      DesyncMethod.TLS_REC_ONLY -> {
        if (sni != null) {
          val sniMid = ((sni.sniStartOffset + sni.sniEndOffset) / 2).coerceIn(2, totalLen - 1)
          pts.add(sniMid)
        }
      }
    }
    return pts.toList()
  }

  private fun sliceAtPoints(data: ByteArray, points: List<Int>): List<ByteArray> {
    if (points.isEmpty()) return listOf(data)
    val result = ArrayList<ByteArray>(points.size + 1)
    var start = 0
    for (pt in points) {
      if (pt in (start + 1) until data.size) {
        result.add(data.copyOfRange(start, pt))
        start = pt
      }
    }
    if (start < data.size) {
      result.add(data.copyOfRange(start, data.size))
    }
    return result
  }
}

class FilterRuleMatcher(rules: List<FilterRuleEntity>) {
  private data class CidrBlock(val network: Int, val mask: Int)

  private val generalDomains: List<String>
  private val googleDomains: List<String>
  private val excludeDomains: List<String>
  private val ipsetAll: List<CidrBlock>
  private val ipsetExclude: List<CidrBlock>

  init {
    val enabled = rules.filter { it.enabled }
    generalDomains =
      enabled
        .filter {
          it.category == ListCategory.GENERAL ||
            it.category == ListCategory.GOOGLE ||
            it.category == ListCategory.GENERAL_USER
        }
        .map { it.pattern.lowercase().trim() }
    googleDomains =
      enabled.filter { it.category == ListCategory.GOOGLE }.map { it.pattern.lowercase().trim() }
    excludeDomains =
      enabled
        .filter { it.category == ListCategory.EXCLUDE || it.category == ListCategory.EXCLUDE_USER }
        .map { it.pattern.lowercase().trim() }
    ipsetAll =
      enabled.filter { it.category == ListCategory.IPSET_ALL }.mapNotNull { parseCidr(it.pattern) }
    ipsetExclude =
      enabled.filter { it.category == ListCategory.IPSET_EXCLUDE }.mapNotNull { parseCidr(it.pattern) }
  }

  fun isGoogleVideoHost(host: String?): Boolean {
    val clean = host?.lowercase()?.trim() ?: return false
    return googleDomains.any { matchesDomain(clean, it) }
  }

  fun shouldDesync(
    host: String?,
    dstIpInt: Int,
    dstPort: Int,
    ipsetMode: IpsetMode,
    gameFilterEnabled: Boolean,
  ): Boolean {
    if (ipsetMode == IpsetMode.NONE) return false
    if (ipsetExclude.any { (dstIpInt and it.mask) == it.network }) return false
    val cleanHost = host?.lowercase()?.trim()
    if (cleanHost != null && excludeDomains.any { matchesDomain(cleanHost, it) }) return false

    if (gameFilterEnabled && dstPort in 1024..65535 && dstPort != 443 && dstPort != 80 && dstPort != 53) {
      return false
    }

    if (ipsetMode == IpsetMode.ANY) return true

    if (cleanHost != null && generalDomains.any { matchesDomain(cleanHost, it) }) return true
    if (ipsetAll.any { (dstIpInt and it.mask) == it.network }) return true
    return false
  }

  private fun matchesDomain(host: String, pattern: String): Boolean {
    if (pattern.isEmpty()) return false
    return host == pattern || host.endsWith(".$pattern")
  }

  companion object {
    fun ipBytesToInt(bytes: ByteArray, offset: Int): Int =
      ((bytes[offset].toInt() and 0xFF) shl 24) or
        ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
        ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
        (bytes[offset + 3].toInt() and 0xFF)

    private fun parseCidr(cidr: String): CidrBlock? {
      val parts = cidr.trim().split("/")
      if (parts.isEmpty()) return null
      val octets = parts[0].split(".")
      if (octets.size != 4) return null
      var ip = 0
      for (o in octets) {
        val v = o.toIntOrNull() ?: return null
        if (v !in 0..255) return null
        ip = (ip shl 8) or v
      }
      val prefix = if (parts.size == 2) (parts[1].toIntOrNull() ?: return null) else 32
      if (prefix !in 0..32) return null
      val mask = if (prefix == 0) 0 else (-1 shl (32 - prefix))
      return CidrBlock(network = ip and mask, mask = mask)
    }
  }
}
