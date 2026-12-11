package com.example.diagnostics

import com.example.data.TunnelRuntimeState
import com.example.model.BenchmarkResult
import com.example.model.DiagnosticTargetResult
import com.example.model.DnsProvider
import com.example.model.LogLevel
import com.example.model.StrategyEntity
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

object DiagnosticsRunner {

  private val okHttp =
    OkHttpClient.Builder()
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(4, TimeUnit.SECONDS)
      .build()

  fun defaultTargets(dnsProvider: DnsProvider): List<DiagnosticTargetResult> =
    listOf(
      DiagnosticTargetResult("discord_web", "Discord Gateway / Web", "discord.com", 443, "Discord"),
      DiagnosticTargetResult("discord_media", "Discord CDN / Media", "cdn.discordapp.com", 443, "Discord"),
      DiagnosticTargetResult("youtube_web", "YouTube Web", "www.youtube.com", 443, "YouTube"),
      DiagnosticTargetResult("youtube_cdn", "YouTube Video CDN", "redirector.googlevideo.com", 443, "YouTube"),
      DiagnosticTargetResult("cf_ech", "Cloudflare ECH", "cloudflare-ech.com", 443, "Cloudflare"),
      DiagnosticTargetResult("dns_doh", "DNS (${dnsProvider.label})", dnsProvider.dohHost, 443, "DNS"),
    )

  suspend fun checkTarget(target: DiagnosticTargetResult): DiagnosticTargetResult =
    withContext(Dispatchers.IO) {
      try {
        val dnsStart = System.nanoTime()
        val address = InetAddress.getByName(target.host)
        val dnsMs = ((System.nanoTime() - dnsStart) / 1_000_000L).coerceAtLeast(1L)

        val tcpStart = System.nanoTime()
        Socket().use { socket ->
          socket.connect(InetSocketAddress(address, target.port), 3500)
        }
        val tcpMs = ((System.nanoTime() - tcpStart) / 1_000_000L).coerceAtLeast(1L)

        val tlsStart = System.nanoTime()
        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
        var cipher = ""
        (factory.createSocket(address, target.port) as SSLSocket).use { ssl ->
          ssl.soTimeout = 4000
          ssl.startHandshake()
          cipher = ssl.session.protocol
        }
        val tlsMs = ((System.nanoTime() - tlsStart) / 1_000_000L).coerceAtLeast(1L)

        val httpStatus =
          try {
            val req = Request.Builder().url("https://${target.host}").head().build()
            okHttp.newCall(req).execute().use { it.code }
          } catch (_: Exception) {
            null
          }

        TunnelRuntimeState.log(
          LogLevel.INFO,
          "DIAG",
          "${target.host}: DNS ${dnsMs}ms | TCP ${tcpMs}ms | TLS ${tlsMs}ms ($cipher)",
        )

        target.copy(
          dnsMs = dnsMs,
          tcpMs = tcpMs,
          tlsMs = tlsMs,
          httpStatus = httpStatus,
          reachable = true,
          statusMessage = "Доступен ($cipher)",
          isRunning = false,
        )
      } catch (e: Exception) {
        TunnelRuntimeState.log(
          LogLevel.WARN,
          "DIAG",
          "${target.host} недоступен: ${e.javaClass.simpleName}",
        )
        target.copy(
          reachable = false,
          statusMessage = e.message?.take(48) ?: "Таймаут / Сброс DPI",
          isRunning = false,
        )
      }
    }

  suspend fun benchmarkStrategies(
    strategies: List<StrategyEntity>,
    onProgress: suspend (StrategyEntity) -> Unit,
  ): List<BenchmarkResult> =
    withContext(Dispatchers.IO) {
      val probeHosts = listOf("discord.com", "www.youtube.com", "cloudflare-ech.com")
      val results = ArrayList<BenchmarkResult>()

      for (strategy in strategies) {
        onProgress(strategy)
        var passed = 0
        var totalLatency = 0L

        for (host in probeHosts) {
          val start = System.nanoTime()
          val ok =
            try {
              val addr = InetAddress.getByName(host)
              val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
              (factory.createSocket(addr, 443) as SSLSocket).use { ssl ->
                ssl.soTimeout = 2500
                ssl.startHandshake()
              }
              true
            } catch (_: Exception) {
              false
            }
          val elapsed = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
          if (ok) {
            passed++
            totalLatency += elapsed
          }
        }
        val avg = if (passed > 0) totalLatency / passed else 0L
        results.add(
          BenchmarkResult(
            strategyId = strategy.id,
            strategyName = strategy.name,
            passedTargets = passed,
            totalTargets = probeHosts.size,
            avgLatencyMs = avg,
          )
        )
      }
      results.sortedWith(
        compareByDescending<BenchmarkResult> { it.passedTargets }.thenBy {
          if (it.avgLatencyMs == 0L) Long.MAX_VALUE else it.avgLatencyMs
        }
      )
    }
}
