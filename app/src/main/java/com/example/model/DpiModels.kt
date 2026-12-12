package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DesyncMethod(val cliName: String, val displayName: String) {
  MULTISPLIT("multisplit", "Multisplit (TCP + SNI)"),
  SPLIT("split", "Split (TCP Segment)"),
  DISORDER("multidisorder", "Multidisorder (zapret2)"),
  FAKE_TLS_SPLIT("fake,multisplit", "Fake TLS + Multisplit"),
  OOB("fake,oob", "Urgent OOB + Split"),
  TLS_REC_ONLY("tlsrec", "TLS Record Frag"),
}

enum class IpsetMode(val title: String, val subtitle: String) {
  LOADED("Loaded", "Списки 2.0.0 (Discord, YouTube, Cloudflare)"),
  ANY("Any", "Все TLS/HTTP соединения без фильтрации"),
  NONE("None", "Отключить IPSet (только DNS / DoH)"),
}

enum class DnsProvider(val label: String, val ip: String, val dohHost: String) {
  CLOUDFLARE("Cloudflare", "1.1.1.1", "cloudflare-dns.com"),
  GOOGLE("Google", "8.8.8.8", "dns.google"),
  QUAD9("Quad9", "9.9.9.9", "dns.quad9.net"),
  ADGUARD("AdGuard", "94.140.14.14", "dns.adguard-dns.com"),
}

enum class ListCategory(val fileName: String, val description: String) {
  GENERAL("list-general.txt", "Discord, Cloudflare ECH, DNS, стриминг"),
  GOOGLE("list-google.txt", "YouTube, googlevideo (WS Mode), Google APIs"),
  GENERAL_USER("list-general-user.txt", "Пользовательские домены для обхода"),
  EXCLUDE("list-exclude.txt", "Системные исключения (банки, локальные сайты)"),
  EXCLUDE_USER("list-exclude-user.txt", "Пользовательские исключения"),
  IPSET_ALL("ipset-all.txt", "Целевые CIDR-диапазоны (Discord / Google / CF)"),
  IPSET_EXCLUDE("ipset-exclude.txt", "Исключённые подсети (LAN / Loopback / CGNAT)"),
}

enum class TunnelState {
  DISCONNECTED,
  CONNECTING,
  CONNECTED,
}

@Entity(tableName = "strategies")
data class StrategyEntity(
  @PrimaryKey val id: String,
  val name: String,
  val subtitle: String,
  val isRecommended: Boolean = false,
  val isCustom: Boolean = false,
  val desyncMethod: DesyncMethod = DesyncMethod.FAKE_TLS_SPLIT,
  val splitPos: Int = 1,
  val tlsRecordSplit: Boolean = true,
  val tlsRecordSplitChunks: Int = 4,
  val quicRepeats: Int = 6,
  val fakeTtl: Int = 4,
  val splitDelayMs: Int = 3,
  val useOob: Boolean = false,
  val httpHostCase: Boolean = true,
  val httpHostNoSpace: Boolean = false,
  val cliFlagsPreview: String,
  val sortOrder: Int = 0,
)

@Entity(tableName = "filter_rules")
data class FilterRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val category: ListCategory,
  val pattern: String,
  val note: String = "",
  val enabled: Boolean = true,
)

data class SniHit(
  val host: String,
  val technique: String,
  val timestampMs: Long,
  val desyncApplied: Boolean,
)

data class LogEntry(
  val id: Long,
  val timestampMs: Long,
  val level: LogLevel,
  val tag: String,
  val message: String,
)

enum class LogLevel {
  INFO,
  DESYNC,
  WARN,
  ERROR,
}

data class TunnelTelemetry(
  val state: TunnelState = TunnelState.DISCONNECTED,
  val activeStrategyName: String = "general (ALT11)",
  val startedAtMs: Long = 0L,
  val uptimeSeconds: Long = 0L,
  val bytesRx: Long = 0L,
  val bytesTx: Long = 0L,
  val activeFlows: Int = 0,
  val desyncedPackets: Long = 0L,
  val quicFakePackets: Long = 0L,
  val dohQueries: Long = 0L,
  val recentSniHits: List<SniHit> = emptyList(),
)

data class DiagnosticTargetResult(
  val id: String,
  val name: String,
  val host: String,
  val port: Int = 443,
  val category: String,
  val dnsMs: Long? = null,
  val tcpMs: Long? = null,
  val tlsMs: Long? = null,
  val httpStatus: Int? = null,
  val reachable: Boolean = false,
  val statusMessage: String = "Ожидает проверки",
  val isRunning: Boolean = false,
)

data class BenchmarkResult(
  val strategyId: String,
  val strategyName: String,
  val passedTargets: Int,
  val totalTargets: Int,
  val avgLatencyMs: Long,
)

data class AppFilterItem(
  val packageName: String,
  val label: String,
  val isGameLikely: Boolean,
  val excluded: Boolean,
)

data class ZapretSettings(
  val selectedStrategyId: String = "alt11",
  val ipsetMode: IpsetMode = IpsetMode.LOADED,
  val gameFilterEnabled: Boolean = true,
  val youtubeWsMode: Boolean = true,
  val quicDesyncEnabled: Boolean = true,
  val dohEnabled: Boolean = true,
  val blockQuicUdp: Boolean = false,
  val dnsProvider: DnsProvider = DnsProvider.CLOUDFLARE,
  val excludedApps: Set<String> = emptySet(),
)
