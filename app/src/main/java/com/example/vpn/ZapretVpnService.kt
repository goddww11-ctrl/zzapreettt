package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TunnelRuntimeState
import com.example.data.ZapretRepository
import com.example.dpi.DpiDesyncEngine
import com.example.dpi.FilterRuleMatcher
import com.example.dpi.HttpHostInspector
import com.example.dpi.TlsSniExtractor
import com.example.model.LogLevel
import com.example.model.StrategyEntity
import com.example.model.TunnelState
import com.example.model.ZapretSettings
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.SocketChannel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ZapretVpnService : VpnService() {

  companion object {
    const val ACTION_START = "com.example.vpn.START"
    const val ACTION_STOP = "com.example.vpn.STOP"
    const val ACTION_RELOAD = "com.example.vpn.RELOAD"
    private const val CHANNEL_ID = "zapret_vpn_channel"
    private const val NOTIFICATION_ID = 1041
    private const val MTU = 1500
    private const val MAX_TCP_PAYLOAD = 1360

    fun start(context: Context) {
      val intent = Intent(context, ZapretVpnService::class.java).apply { action = ACTION_START }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      val intent = Intent(context, ZapretVpnService::class.java).apply { action = ACTION_STOP }
      context.startService(intent)
    }

    fun reload(context: Context) {
      val intent = Intent(context, ZapretVpnService::class.java).apply { action = ACTION_RELOAD }
      context.startService(intent)
    }
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private lateinit var repository: ZapretRepository

  private var tunInterface: ParcelFileDescriptor? = null
  private var engineJob: Job? = null
  private var uptimeJob: Job? = null

  private val ipIdCounter = AtomicInteger(1)
  private val tunWriteChannel = Channel<ByteArray>(capacity = 512)
  private val selectorTasks = ConcurrentLinkedQueue<() -> Unit>()

  @Volatile private var activeSettings: ZapretSettings = ZapretSettings()
  @Volatile private var activeStrategy: StrategyEntity? = null
  @Volatile private var matcher: FilterRuleMatcher = FilterRuleMatcher(emptyList())

  private val protectedSocketFactory =
    object : SocketFactory() {
      override fun createSocket(): Socket = Socket().also { protect(it) }

      override fun createSocket(host: String?, port: Int): Socket =
        Socket(host, port).also { protect(it) }

      override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
        Socket(host, port, localHost, localPort).also { protect(it) }

      override fun createSocket(host: InetAddress?, port: Int): Socket =
        Socket(host, port).also { protect(it) }

      override fun createSocket(
        address: InetAddress?,
        port: Int,
        localAddress: InetAddress?,
        localPort: Int,
      ): Socket = Socket(address, port, localAddress, localPort).also { protect(it) }
    }

  private val dohClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .socketFactory(protectedSocketFactory)
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(4, TimeUnit.SECONDS)
      .build()
  }

  private data class FlowKey(
    val protocol: Int,
    val srcIpInt: Int,
    val srcPort: Int,
    val dstIpInt: Int,
    val dstPort: Int,
  )

  private data class ScheduledWrite(
    val data: ByteArray,
    val sendAtMs: Long,
    val sendUrgentBefore: Boolean = false,
  )

  private enum class TcpState {
    CONNECTING,
    ESTABLISHED,
    CLOSED,
  }

  private class TcpSession(
    val key: FlowKey,
    val clientIp: ByteArray,
    val serverIp: ByteArray,
    val channel: SocketChannel,
    var state: TcpState,
    var clientNextSeq: Long,
    var serverSeq: Long,
    var firstOutboundProcessed: Boolean = false,
    var isYoutubeWsFlow: Boolean = false,
    var clientFinReceived: Boolean = false,
    var serverEofSent: Boolean = false,
    val writeQueue: ArrayDeque<ScheduledWrite> = ArrayDeque(),
    var lastActivityMs: Long = System.currentTimeMillis(),
  )

  private class UdpSession(
    val key: FlowKey,
    val clientIp: ByteArray,
    val serverIp: ByteArray,
    val channel: DatagramChannel,
    var lastActivityMs: Long = System.currentTimeMillis(),
  )

  private val tcpSessions = ConcurrentHashMap<FlowKey, TcpSession>()
  private val udpSessions = ConcurrentHashMap<FlowKey, UdpSession>()
  @Volatile private var nioSelector: Selector? = null

  override fun onCreate() {
    super.onCreate()
    repository = ZapretRepository(applicationContext)
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        TunnelRuntimeState.log(LogLevel.INFO, "VPN", "Получена команда остановки туннеля")
        stopTunnel()
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_RELOAD -> {
        scope.launch {
          loadConfiguration()
          TunnelRuntimeState.log(
            LogLevel.INFO,
            "WINWS2",
            "Обновлена конфигурация: ${activeStrategy?.name ?: "ALT11"} | IPSet: ${activeSettings.ipsetMode.title}",
          )
        }
        return START_STICKY
      }
      else -> {
        startForegroundNotification()
        if (engineJob?.isActive != true) {
          startTunnel()
        }
        return START_STICKY
      }
    }
  }

  override fun onRevoke() {
    TunnelRuntimeState.log(LogLevel.WARN, "VPN", "Системное разрешение VPN отозвано")
    stopTunnel()
    stopSelf()
    super.onRevoke()
  }

  override fun onDestroy() {
    stopTunnel()
    scope.cancel()
    super.onDestroy()
  }

  private suspend fun loadConfiguration() {
    repository.ensureSeeded()
    val settings = repository.getCurrentSettings()
    val strategy = repository.getStrategyById(settings.selectedStrategyId)
    val rules = repository.getEnabledFilterRules()
    activeSettings = settings
    activeStrategy = strategy
    matcher = FilterRuleMatcher(rules)
    TunnelRuntimeState.updateState(
      state = TunnelRuntimeState.telemetry.value.state,
      strategyName = strategy?.name ?: "general (ALT11)",
    )
  }

  private fun startTunnel() {
    TunnelRuntimeState.updateState(TunnelState.CONNECTING)
    engineJob =
      scope.launch {
        try {
          loadConfiguration()
          val builder =
            Builder()
              .setSession("Zapret 2.0.0")
              .setMtu(MTU)
              .addAddress("10.10.0.2", 32)
              .addRoute("0.0.0.0", 0)
              .addDnsServer(activeSettings.dnsProvider.ip)

          // NOTE: Do NOT exclude our own packageName because all ZapretVpnService sockets
          // call protect(), allowing in-app Diagnostics to test through the active DPI tunnel.
          if (activeSettings.gameFilterEnabled) {
            for (pkg in activeSettings.excludedApps) {
              try {
                builder.addDisallowedApplication(pkg)
              } catch (_: PackageManager.NameNotFoundException) {
              }
            }
          }

          val pfd = builder.establish()
          if (pfd == null) {
            TunnelRuntimeState.log(LogLevel.ERROR, "VPN", "Не удалось создать TUN-интерфейс (нет прав VPN)")
            TunnelRuntimeState.updateState(TunnelState.DISCONNECTED)
            stopSelf()
            return@launch
          }
          tunInterface = pfd
          val stratName = activeStrategy?.name ?: "general (ALT11)"
          TunnelRuntimeState.updateState(TunnelState.CONNECTED, stratName)
          TunnelRuntimeState.log(
            LogLevel.INFO,
            "WINWS2",
            "Туннель v2.0.0 активен | $stratName | DoH=${activeSettings.dohEnabled} | YT-WS=${activeSettings.youtubeWsMode}",
          )
          updateNotification("v2.0.0 • $stratName")

          val selector = Selector.open()
          nioSelector = selector

          val readerJob = launch { runTunReader(pfd, selector) }
          val writerJob = launch { runTunWriter(pfd) }
          val selectorJob = launch { runSelectorLoop(selector) }
          uptimeJob =
            launch {
              while (isActive) {
                delay(1000)
                TunnelRuntimeState.tickUptime()
                TunnelRuntimeState.setActiveFlows(tcpSessions.size + udpSessions.size)
                cleanupStaleSessions()
              }
            }

          readerJob.join()
          writerJob.cancel()
          selectorJob.cancel()
        } catch (e: Exception) {
          TunnelRuntimeState.log(LogLevel.ERROR, "VPN", "Ошибка ядра туннеля: ${e.message}")
        } finally {
          closeAllResources()
          TunnelRuntimeState.updateState(TunnelState.DISCONNECTED)
        }
      }
  }

  private fun stopTunnel() {
    uptimeJob?.cancel()
    engineJob?.cancel()
    closeAllResources()
    TunnelRuntimeState.updateState(TunnelState.DISCONNECTED)
  }

  private fun closeAllResources() {
    selectorTasks.clear()
    try {
      nioSelector?.close()
    } catch (_: Exception) {
    }
    nioSelector = null
    tcpSessions.values.forEach {
      try {
        it.channel.close()
      } catch (_: Exception) {
      }
    }
    tcpSessions.clear()
    udpSessions.values.forEach {
      try {
        it.channel.close()
      } catch (_: Exception) {
      }
    }
    udpSessions.clear()
    try {
      tunInterface?.close()
    } catch (_: Exception) {
    }
    tunInterface = null
  }

  private fun postToSelector(selector: Selector, task: () -> Unit) {
    selectorTasks.add(task)
    selector.wakeup()
  }

  private suspend fun runTunWriter(pfd: ParcelFileDescriptor) {
    val outStream = FileOutputStream(pfd.fileDescriptor)
    for (pkt in tunWriteChannel) {
      try {
        outStream.write(pkt)
        TunnelRuntimeState.addTraffic(rxBytes = pkt.size.toLong())
      } catch (_: Exception) {
        break
      }
    }
  }

  private fun enqueueTunPacket(pkt: ByteArray) {
    tunWriteChannel.trySend(pkt)
  }

  private fun runTunReader(pfd: ParcelFileDescriptor, selector: Selector) {
    val inStream = FileInputStream(pfd.fileDescriptor)
    val buffer = ByteArray(32768)
    while (scope.isActive) {
      val len =
        try {
          inStream.read(buffer)
        } catch (_: Exception) {
          break
        }
      if (len < 0) break
      if (len < 20) continue
      if (IpPacketUtils.getIpVersion(buffer, len) != 4) continue

      TunnelRuntimeState.addTraffic(txBytes = len.toLong())
      val ipHdrLen = IpPacketUtils.getIpHeaderLength(buffer)
      if (len < ipHdrLen + 8) continue

      val proto = IpPacketUtils.getProtocol(buffer)
      if (proto == IpPacketUtils.PROTO_UDP) {
        handleOutboundUdp(buffer, len, ipHdrLen, selector)
      } else if (proto == IpPacketUtils.PROTO_TCP && len >= ipHdrLen + 20) {
        handleOutboundTcp(buffer, len, ipHdrLen, selector)
      }
    }
  }

  private fun handleOutboundUdp(
    packet: ByteArray,
    totalLen: Int,
    ipHdrLen: Int,
    selector: Selector,
  ) {
    val srcIp = IpPacketUtils.getSrcIpBytes(packet)
    val dstIp = IpPacketUtils.getDstIpBytes(packet)
    val dstIpInt = IpPacketUtils.getDstIpInt(packet)
    val srcIpInt = FilterRuleMatcher.ipBytesToInt(srcIp, 0)
    val srcPort = IpPacketUtils.getSrcPort(packet, ipHdrLen)
    val dstPort = IpPacketUtils.getDstPort(packet, ipHdrLen)
    val payloadOffset = ipHdrLen + 8
    if (totalLen <= payloadOffset) return
    val payload = packet.copyOfRange(payloadOffset, totalLen)

    val settings = activeSettings

    // Intercept DNS UDP/53 via DoH (anti-DNS-poisoning in zapret2)
    if (dstPort == 53 && settings.dohEnabled) {
      scope.launch {
        val dnsReply = resolveViaDoh(payload, settings.dnsProvider.ip)
        if (dnsReply != null) {
          TunnelRuntimeState.recordDohQuery()
          val pkt =
            IpPacketUtils.buildIpv4UdpPacket(
              srcIp = dstIp,
              dstIp = srcIp,
              srcPort = dstPort,
              dstPort = srcPort,
              payload = dnsReply,
              ipId = ipIdCounter.getAndIncrement() and 0xFFFF,
            )
          enqueueTunPacket(pkt)
        } else {
          forwardRawUdp(srcIp, dstIp, srcIpInt, dstIpInt, srcPort, dstPort, payload, selector)
        }
      }
      return
    }

    if (settings.blockQuicUdp && dstPort == 443) {
      TunnelRuntimeState.log(LogLevel.DESYNC, "QUIC", "UDP/443 сброшен -> переход на TCP/TLS")
      return
    }

    forwardRawUdp(srcIp, dstIp, srcIpInt, dstIpInt, srcPort, dstPort, payload, selector)
  }

  private fun resolveViaDoh(dnsQuery: ByteArray, dnsIp: String): ByteArray? {
    return try {
      val mediaType = "application/dns-message".toMediaType()
      val request =
        Request.Builder()
          .url("https://$dnsIp/dns-query")
          .header("Accept", "application/dns-message")
          .post(dnsQuery.toRequestBody(mediaType))
          .build()
      dohClient.newCall(request).execute().use { resp ->
        if (resp.isSuccessful) resp.body?.bytes() else null
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun forwardRawUdp(
    srcIp: ByteArray,
    dstIp: ByteArray,
    srcIpInt: Int,
    dstIpInt: Int,
    srcPort: Int,
    dstPort: Int,
    payload: ByteArray,
    selector: Selector,
  ) {
    val key = FlowKey(IpPacketUtils.PROTO_UDP, srcIpInt, srcPort, dstIpInt, dstPort)
    var createdNew = false
    val session =
      udpSessions.getOrPut(key) {
        createdNew = true
        val ch = DatagramChannel.open()
        protect(ch.socket())
        ch.configureBlocking(false)
        ch.connect(InetSocketAddress(InetAddress.getByAddress(dstIp), dstPort))
        UdpSession(key, srcIp, dstIp, ch)
      }
    if (createdNew) {
      postToSelector(selector) {
        if (session.channel.isOpen) {
          try {
            session.channel.register(selector, SelectionKey.OP_READ, session)
          } catch (_: Exception) {
          }
        }
      }
    }
    session.lastActivityMs = System.currentTimeMillis()

    try {
      val settings = activeSettings
      val strategy = activeStrategy
      val isQuicInitial = dstPort == 443 && payload.size >= 1200 && (payload[0].toInt() and 0x80) != 0
      if (
        isQuicInitial &&
          settings.quicDesyncEnabled &&
          strategy != null &&
          matcher.shouldDesync(null, dstIpInt, dstPort, settings.ipsetMode, settings.gameFilterEnabled)
      ) {
        val repeats = strategy.quicRepeats.coerceIn(1, 10)
        repeat(repeats) {
          val fakeQuic = ByteArray(64)
          Random.nextBytes(fakeQuic)
          fakeQuic[0] = 0xC0.toByte()
          session.channel.write(ByteBuffer.wrap(fakeQuic))
        }
        TunnelRuntimeState.recordDesync(
          host = "QUIC ${IpPacketUtils.formatIp(dstIp)}:443",
          technique = "fake-quic x$repeats",
          isQuic = true,
        )
        TunnelRuntimeState.log(
          LogLevel.DESYNC,
          "QUIC",
          "Фейк x$repeats -> ${IpPacketUtils.formatIp(dstIp)}:443",
        )
      }
      session.channel.write(ByteBuffer.wrap(payload))
    } catch (_: Exception) {
      udpSessions.remove(key)
      try {
        session.channel.close()
      } catch (_: Exception) {
      }
    }
  }

  private fun handleOutboundTcp(
    packet: ByteArray,
    totalLen: Int,
    ipHdrLen: Int,
    selector: Selector,
  ) {
    val srcIp = IpPacketUtils.getSrcIpBytes(packet)
    val dstIp = IpPacketUtils.getDstIpBytes(packet)
    val srcIpInt = FilterRuleMatcher.ipBytesToInt(srcIp, 0)
    val dstIpInt = IpPacketUtils.getDstIpInt(packet)
    val srcPort = IpPacketUtils.getSrcPort(packet, ipHdrLen)
    val dstPort = IpPacketUtils.getDstPort(packet, ipHdrLen)
    val tcpHdrLen = IpPacketUtils.getTcpHeaderLength(packet, ipHdrLen)
    val flags = IpPacketUtils.getTcpFlags(packet, ipHdrLen)
    val seq = IpPacketUtils.getTcpSeq(packet, ipHdrLen)
    val payloadOffset = ipHdrLen + tcpHdrLen
    val payload =
      if (totalLen > payloadOffset) packet.copyOfRange(payloadOffset, totalLen) else ByteArray(0)

    val key = FlowKey(IpPacketUtils.PROTO_TCP, srcIpInt, srcPort, dstIpInt, dstPort)

    if ((flags and IpPacketUtils.TCP_RST) != 0) {
      tcpSessions.remove(key)?.let {
        try {
          it.channel.close()
        } catch (_: Exception) {
        }
      }
      return
    }

    if ((flags and IpPacketUtils.TCP_SYN) != 0 && (flags and IpPacketUtils.TCP_ACK) == 0) {
      if (tcpSessions.containsKey(key)) return
      try {
        val ch = SocketChannel.open()
        protect(ch.socket())
        ch.configureBlocking(false)
        ch.socket().tcpNoDelay = true
        val initialServerSeq = (Random.nextInt(1, 0x3FFFFFFF)).toLong()
        val session =
          TcpSession(
            key = key,
            clientIp = srcIp,
            serverIp = dstIp,
            channel = ch,
            state = TcpState.CONNECTING,
            clientNextSeq = (seq + 1) and 0xFFFFFFFFL,
            serverSeq = initialServerSeq,
          )
        tcpSessions[key] = session
        postToSelector(selector) {
          if (ch.isOpen) {
            try {
              val connected =
                ch.connect(InetSocketAddress(InetAddress.getByAddress(dstIp), dstPort))
              if (connected) {
                onTcpConnected(session, selector)
              } else {
                ch.register(selector, SelectionKey.OP_CONNECT, session)
              }
            } catch (_: Exception) {
              closeTcpWithReset(session)
            }
          }
        }
      } catch (_: Exception) {
        sendTcpPacket(
          srcIp = dstIp,
          dstIp = srcIp,
          srcPort = dstPort,
          dstPort = srcPort,
          seq = 0L,
          ack = (seq + 1) and 0xFFFFFFFFL,
          flags = IpPacketUtils.TCP_RST or IpPacketUtils.TCP_ACK,
        )
      }
      return
    }

    val session = tcpSessions[key] ?: return
    session.lastActivityMs = System.currentTimeMillis()

    if (payload.isNotEmpty() && session.state == TcpState.ESTABLISHED) {
      if (seq == session.clientNextSeq) {
        session.clientNextSeq = (session.clientNextSeq + payload.size) and 0xFFFFFFFFL
        val win = if (session.isYoutubeWsFlow) 8192 else 65535
        sendTcpPacket(
          srcIp = session.serverIp,
          dstIp = session.clientIp,
          srcPort = key.dstPort,
          dstPort = key.srcPort,
          seq = session.serverSeq,
          ack = session.clientNextSeq,
          flags = IpPacketUtils.TCP_ACK,
          window = win,
        )
        enqueueOutboundTcpPayload(session, payload, selector)
      } else {
        sendTcpPacket(
          srcIp = session.serverIp,
          dstIp = session.clientIp,
          srcPort = key.dstPort,
          dstPort = key.srcPort,
          seq = session.serverSeq,
          ack = session.clientNextSeq,
          flags = IpPacketUtils.TCP_ACK,
        )
      }
    }

    if ((flags and IpPacketUtils.TCP_FIN) != 0 && !session.clientFinReceived) {
      session.clientFinReceived = true
      session.clientNextSeq = (session.clientNextSeq + 1) and 0xFFFFFFFFL
      sendTcpPacket(
        srcIp = session.serverIp,
        dstIp = session.clientIp,
        srcPort = key.dstPort,
        dstPort = key.srcPort,
        seq = session.serverSeq,
        ack = session.clientNextSeq,
        flags = IpPacketUtils.TCP_ACK,
      )
      postToSelector(selector) {
        try {
          if (session.writeQueue.isEmpty() && session.channel.isOpen) {
            session.channel.shutdownOutput()
          }
        } catch (_: Exception) {
        }
      }
    }
  }

  private fun enqueueOutboundTcpPayload(
    session: TcpSession,
    payload: ByteArray,
    selector: Selector,
  ) {
    if (!session.firstOutboundProcessed) {
      session.firstOutboundProcessed = true
      val strategy = activeStrategy
      val settings = activeSettings
      if (strategy != null) {
        val sni = TlsSniExtractor.extractSni(payload)
        if (sni != null) {
          if (settings.youtubeWsMode && matcher.isGoogleVideoHost(sni.hostname)) {
            session.isYoutubeWsFlow = true
            try {
              session.channel.socket().receiveBufferSize = 8192
            } catch (_: Exception) {
            }
          }
          val match =
            matcher.shouldDesync(
              host = sni.hostname,
              dstIpInt = session.key.dstIpInt,
              dstPort = session.key.dstPort,
              ipsetMode = settings.ipsetMode,
              gameFilterEnabled = settings.gameFilterEnabled,
            )
          if (match) {
            val plan = DpiDesyncEngine.planTlsDesync(payload, sni, strategy)
            val now = System.currentTimeMillis()
            val wsSuffix = if (session.isYoutubeWsFlow) "+wssize" else ""
            postToSelector(selector) {
              plan.segments.forEachIndexed { index, chunk ->
                session.writeQueue.addLast(
                  ScheduledWrite(
                    data = chunk,
                    sendAtMs = now + index * plan.delayBetweenMs,
                    sendUrgentBefore = plan.sendOobUrgent && index == 1,
                  )
                )
              }
              updateInterestOps(session, selector, addWrite = true)
            }
            TunnelRuntimeState.recordDesync(sni.hostname, "${plan.techniqueLabel}$wsSuffix", isQuic = false)
            TunnelRuntimeState.log(
              LogLevel.DESYNC,
              "TLS",
              "${sni.hostname} -> ${plan.techniqueLabel}$wsSuffix (${plan.segments.size} сегм.)",
            )
            return
          }
        } else if (HttpHostInspector.isHttpRequest(payload)) {
          val host = HttpHostInspector.extractHost(payload)
          val match =
            matcher.shouldDesync(
              host = host,
              dstIpInt = session.key.dstIpInt,
              dstPort = session.key.dstPort,
              ipsetMode = settings.ipsetMode,
              gameFilterEnabled = settings.gameFilterEnabled,
            )
          if (match) {
            val plan = DpiDesyncEngine.planHttpDesync(payload, strategy)
            val now = System.currentTimeMillis()
            postToSelector(selector) {
              plan.segments.forEachIndexed { index, chunk ->
                session.writeQueue.addLast(
                  ScheduledWrite(data = chunk, sendAtMs = now + index * plan.delayBetweenMs)
                )
              }
              updateInterestOps(session, selector, addWrite = true)
            }
            TunnelRuntimeState.recordDesync(host ?: "HTTP:80", plan.techniqueLabel, isQuic = false)
            TunnelRuntimeState.log(LogLevel.DESYNC, "HTTP", "${host ?: "80"} -> ${plan.techniqueLabel}")
            return
          }
        }
      }
    }

    postToSelector(selector) {
      session.writeQueue.addLast(ScheduledWrite(payload, System.currentTimeMillis()))
      updateInterestOps(session, selector, addWrite = true)
    }
  }

  private fun updateInterestOps(session: TcpSession, selector: Selector, addWrite: Boolean) {
    val key = session.channel.keyFor(selector) ?: return
    if (!key.isValid) return
    val targetOps =
      if (addWrite) SelectionKey.OP_READ or SelectionKey.OP_WRITE else SelectionKey.OP_READ
    if (key.interestOps() != targetOps) {
      key.interestOps(targetOps)
    }
  }

  private fun onTcpConnected(session: TcpSession, selector: Selector) {
    session.state = TcpState.ESTABLISHED
    sendTcpPacket(
      srcIp = session.serverIp,
      dstIp = session.clientIp,
      srcPort = session.key.dstPort,
      dstPort = session.key.srcPort,
      seq = session.serverSeq,
      ack = session.clientNextSeq,
      flags = IpPacketUtils.TCP_SYN or IpPacketUtils.TCP_ACK,
    )
    session.serverSeq = (session.serverSeq + 1) and 0xFFFFFFFFL
    session.channel.register(selector, SelectionKey.OP_READ, session)
  }

  private fun runSelectorLoop(selector: Selector) {
    val readBuf = ByteBuffer.allocate(MAX_TCP_PAYLOAD)
    val udpBuf = ByteBuffer.allocate(4096)

    while (scope.isActive && selector.isOpen) {
      try {
        while (true) {
          val task = selectorTasks.poll() ?: break
          task()
        }

        val now = System.currentTimeMillis()
        var nextScheduledAt = Long.MAX_VALUE
        for (session in tcpSessions.values) {
          val first = session.writeQueue.firstOrNull()
          if (first != null) {
            if (first.sendAtMs <= now) {
              updateInterestOps(session, selector, addWrite = true)
              nextScheduledAt = now
            } else if (first.sendAtMs < nextScheduledAt) {
              nextScheduledAt = first.sendAtMs
            }
          }
        }

        val waitMs =
          if (nextScheduledAt == Long.MAX_VALUE) 25L
          else (nextScheduledAt - now).coerceIn(1L, 15L)

        selector.select(waitMs)

        val keys = selector.selectedKeys().iterator()
        while (keys.hasNext()) {
          val sk = keys.next()
          keys.remove()
          if (!sk.isValid) continue

          when (val attachment = sk.attachment()) {
            is UdpSession -> {
              if (sk.isReadable) {
                readUdpFromRemote(attachment, udpBuf)
              }
            }
            is TcpSession -> {
              if (sk.isConnectable) {
                try {
                  if (attachment.channel.finishConnect()) {
                    onTcpConnected(attachment, selector)
                  }
                } catch (_: Exception) {
                  closeTcpWithReset(attachment)
                }
              } else {
                if (sk.isValid && sk.isReadable) {
                  readTcpFromRemote(attachment, readBuf)
                }
                if (sk.isValid && sk.isWritable) {
                  flushTcpWriteQueue(attachment, sk)
                }
              }
            }
          }
        }
      } catch (_: Exception) {
        if (!selector.isOpen) break
      }
    }
  }

  private fun readUdpFromRemote(session: UdpSession, buf: ByteBuffer) {
    try {
      buf.clear()
      val read = session.channel.read(buf)
      if (read > 0) {
        session.lastActivityMs = System.currentTimeMillis()
        val payload = ByteArray(read)
        buf.flip()
        buf.get(payload)
        val pkt =
          IpPacketUtils.buildIpv4UdpPacket(
            srcIp = session.serverIp,
            dstIp = session.clientIp,
            srcPort = session.key.dstPort,
            dstPort = session.key.srcPort,
            payload = payload,
            ipId = ipIdCounter.getAndIncrement() and 0xFFFF,
          )
        enqueueTunPacket(pkt)
      }
    } catch (_: Exception) {
      udpSessions.remove(session.key)
      try {
        session.channel.close()
      } catch (_: Exception) {
      }
    }
  }

  private fun readTcpFromRemote(session: TcpSession, buf: ByteBuffer) {
    try {
      buf.clear()
      val read = session.channel.read(buf)
      if (read > 0) {
        session.lastActivityMs = System.currentTimeMillis()
        val data = ByteArray(read)
        buf.flip()
        buf.get(data)
        val win = if (session.isYoutubeWsFlow) 8192 else 65535
        sendTcpPacket(
          srcIp = session.serverIp,
          dstIp = session.clientIp,
          srcPort = session.key.dstPort,
          dstPort = session.key.srcPort,
          seq = session.serverSeq,
          ack = session.clientNextSeq,
          flags = IpPacketUtils.TCP_PSH or IpPacketUtils.TCP_ACK,
          window = win,
          payload = data,
        )
        session.serverSeq = (session.serverSeq + read) and 0xFFFFFFFFL
      } else if (read < 0 && !session.serverEofSent) {
        session.serverEofSent = true
        sendTcpPacket(
          srcIp = session.serverIp,
          dstIp = session.clientIp,
          srcPort = session.key.dstPort,
          dstPort = session.key.srcPort,
          seq = session.serverSeq,
          ack = session.clientNextSeq,
          flags = IpPacketUtils.TCP_FIN or IpPacketUtils.TCP_ACK,
        )
        session.serverSeq = (session.serverSeq + 1) and 0xFFFFFFFFL
        session.state = TcpState.CLOSED
        tcpSessions.remove(session.key)
        try {
          session.channel.close()
        } catch (_: Exception) {
        }
      }
    } catch (_: Exception) {
      closeTcpWithReset(session)
    }
  }

  private fun flushTcpWriteQueue(session: TcpSession, sk: SelectionKey) {
    val now = System.currentTimeMillis()
    try {
      while (session.writeQueue.isNotEmpty()) {
        val next = session.writeQueue.first()
        if (next.sendAtMs > now) {
          // Avoid busy-spinning OP_WRITE while waiting for segment delay
          sk.interestOps(SelectionKey.OP_READ)
          return
        }
        if (next.sendUrgentBefore) {
          try {
            session.channel.socket().sendUrgentData(0x61)
          } catch (_: Exception) {
          }
        }
        val bb = ByteBuffer.wrap(next.data)
        val written = session.channel.write(bb)
        if (written < next.data.size) {
          val remaining = next.data.copyOfRange(written, next.data.size)
          session.writeQueue.removeFirst()
          session.writeQueue.addFirst(ScheduledWrite(remaining, now))
          return
        } else {
          session.writeQueue.removeFirst()
        }
      }
      if (session.writeQueue.isEmpty()) {
        sk.interestOps(SelectionKey.OP_READ)
        if (session.clientFinReceived) {
          session.channel.shutdownOutput()
        }
      }
    } catch (_: Exception) {
      closeTcpWithReset(session)
    }
  }

  private fun closeTcpWithReset(session: TcpSession) {
    tcpSessions.remove(session.key)
    try {
      session.channel.close()
    } catch (_: Exception) {
    }
    sendTcpPacket(
      srcIp = session.serverIp,
      dstIp = session.clientIp,
      srcPort = session.key.dstPort,
      dstPort = session.key.srcPort,
      seq = session.serverSeq,
      ack = session.clientNextSeq,
      flags = IpPacketUtils.TCP_RST or IpPacketUtils.TCP_ACK,
    )
  }

  private fun sendTcpPacket(
    srcIp: ByteArray,
    dstIp: ByteArray,
    srcPort: Int,
    dstPort: Int,
    seq: Long,
    ack: Long,
    flags: Int,
    window: Int = 65535,
    payload: ByteArray = ByteArray(0),
  ) {
    val pkt =
      IpPacketUtils.buildIpv4TcpPacket(
        srcIp = srcIp,
        dstIp = dstIp,
        srcPort = srcPort,
        dstPort = dstPort,
        seq = seq,
        ack = ack,
        flags = flags,
        window = window,
        payload = payload,
        ipId = ipIdCounter.getAndIncrement() and 0xFFFF,
      )
    enqueueTunPacket(pkt)
  }

  private fun cleanupStaleSessions() {
    val now = System.currentTimeMillis()
    val udpIter = udpSessions.entries.iterator()
    while (udpIter.hasNext()) {
      val entry = udpIter.next()
      if (now - entry.value.lastActivityMs > 45_000L) {
        udpIter.remove()
        try {
          entry.value.channel.close()
        } catch (_: Exception) {
        }
      }
    }
    val tcpIter = tcpSessions.entries.iterator()
    while (tcpIter.hasNext()) {
      val entry = tcpIter.next()
      if (now - entry.value.lastActivityMs > 90_000L) {
        tcpIter.remove()
        try {
          entry.value.channel.close()
        } catch (_: Exception) {
        }
      }
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.vpn_notification_channel),
          NotificationManager.IMPORTANCE_LOW,
        )
      val nm = getSystemService(NotificationManager::class.java)
      nm.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(contentText: String): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        1,
        Intent(this, ZapretVpnService::class.java).apply { action = ACTION_STOP },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle(getString(R.string.vpn_notification_title))
      .setContentText(contentText)
      .setOngoing(true)
      .setContentIntent(openIntent)
      .addAction(0, getString(R.string.vpn_notification_stop), stopIntent)
      .build()
  }

  private fun startForegroundNotification() {
    val notification = buildNotification("Запуск ядра zapret2…")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun updateNotification(contentText: String) {
    val nm = getSystemService(NotificationManager::class.java)
    nm.notify(NOTIFICATION_ID, buildNotification(contentText))
  }
}
