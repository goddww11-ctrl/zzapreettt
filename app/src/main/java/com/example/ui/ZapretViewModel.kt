package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TunnelRuntimeState
import com.example.data.ZapretRepository
import com.example.diagnostics.DiagnosticsRunner
import com.example.model.AppFilterItem
import com.example.model.BenchmarkResult
import com.example.model.DesyncMethod
import com.example.model.DiagnosticTargetResult
import com.example.model.DnsProvider
import com.example.model.FilterRuleEntity
import com.example.model.IpsetMode
import com.example.model.ListCategory
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.model.StrategyEntity
import com.example.model.TunnelState
import com.example.model.TunnelTelemetry
import com.example.model.ZapretSettings
import com.example.vpn.ZapretVpnService
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ZapretUiState(
  val settings: ZapretSettings = ZapretSettings(),
  val strategies: List<StrategyEntity> = emptyList(),
  val activeStrategy: StrategyEntity? = null,
  val filterRules: List<FilterRuleEntity> = emptyList(),
  val telemetry: TunnelTelemetry = TunnelTelemetry(),
  val logs: List<LogEntry> = emptyList(),
  val diagnosticTargets: List<DiagnosticTargetResult> = DiagnosticsRunner.defaultTargets(DnsProvider.CLOUDFLARE),
  val isRunningDiagnostics: Boolean = false,
  val benchmarkResults: List<BenchmarkResult> = emptyList(),
  val isBenchmarking: Boolean = false,
  val benchmarkingStrategyName: String? = null,
  val launcherApps: List<AppFilterItem> = emptyList(),
  val isDarkTheme: Boolean = true,
)

class ZapretViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = ZapretRepository(application)

  private val _diagnosticTargets =
    MutableStateFlow(DiagnosticsRunner.defaultTargets(DnsProvider.CLOUDFLARE))
  private val _isRunningDiagnostics = MutableStateFlow(false)
  private val _benchmarkResults = MutableStateFlow<List<BenchmarkResult>>(emptyList())
  private val _isBenchmarking = MutableStateFlow(false)
  private val _benchmarkingName = MutableStateFlow<String?>(null)
  private val _launcherApps = MutableStateFlow<List<AppFilterItem>>(emptyList())
  private val _isDarkTheme = MutableStateFlow(true)

  private data class DiagBundle(
    val targets: List<DiagnosticTargetResult>,
    val running: Boolean,
    val benchmarks: List<BenchmarkResult>,
    val benchmarking: Boolean,
    val benchmarkName: String?,
  )

  private val diagBundleFlow =
    combine(
      _diagnosticTargets,
      _isRunningDiagnostics,
      _benchmarkResults,
      _isBenchmarking,
      _benchmarkingName,
    ) { targets, running, benchmarks, benchmarking, benchName ->
      DiagBundle(targets, running, benchmarks, benchmarking, benchName)
    }

  val uiState: StateFlow<ZapretUiState> =
    combine(
      repository.settingsFlow,
      repository.strategiesFlow,
      repository.filterRulesFlow,
      repository.telemetryFlow,
      repository.logsFlow,
      diagBundleFlow,
      _launcherApps,
      _isDarkTheme,
    ) { values ->
      val settings = values[0] as ZapretSettings
      @Suppress("UNCHECKED_CAST")
      val strategies = values[1] as List<StrategyEntity>
      @Suppress("UNCHECKED_CAST")
      val rules = values[2] as List<FilterRuleEntity>
      val telemetry = values[3] as TunnelTelemetry
      @Suppress("UNCHECKED_CAST")
      val logs = values[4] as List<LogEntry>
      val diag = values[5] as DiagBundle
      @Suppress("UNCHECKED_CAST")
      val apps = values[6] as List<AppFilterItem>
      val isDark = values[7] as Boolean

      ZapretUiState(
        settings = settings,
        strategies = strategies,
        activeStrategy = strategies.firstOrNull { it.id == settings.selectedStrategyId } ?: strategies.firstOrNull(),
        filterRules = rules,
        telemetry = telemetry,
        logs = logs,
        diagnosticTargets = diag.targets,
        isRunningDiagnostics = diag.running,
        benchmarkResults = diag.benchmarks,
        isBenchmarking = diag.benchmarking,
        benchmarkingStrategyName = diag.benchmarkName,
        launcherApps = apps,
        isDarkTheme = isDark,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = ZapretUiState(),
    )

  init {
    viewModelScope.launch {
      repository.ensureSeeded()
      val settings = repository.getCurrentSettings()
      _diagnosticTargets.value = DiagnosticsRunner.defaultTargets(settings.dnsProvider)
      _launcherApps.value = repository.loadLauncherApps(settings.excludedApps)
      TunnelRuntimeState.log(
        LogLevel.INFO,
        "INIT",
        "Ядро zapret2 v2.0.0 готово. Включены YouTube WS Mode и DoH.",
      )
    }
  }

  fun startTunnel() {
    TunnelRuntimeState.resetCounters()
    ZapretVpnService.start(getApplication())
  }

  fun stopTunnel() {
    ZapretVpnService.stop(getApplication())
  }

  private fun reloadIfConnected() {
    if (TunnelRuntimeState.telemetry.value.state == TunnelState.CONNECTED) {
      ZapretVpnService.reload(getApplication())
    }
  }

  fun selectStrategy(strategyId: String) {
    viewModelScope.launch {
      repository.selectStrategy(strategyId)
      val strat = repository.getStrategyById(strategyId)
      TunnelRuntimeState.updateState(
        TunnelRuntimeState.telemetry.value.state,
        strat?.name,
      )
      TunnelRuntimeState.log(LogLevel.INFO, "STRATEGY", "Выбрана стратегия: ${strat?.name ?: strategyId}")
      reloadIfConnected()
    }
  }

  fun saveStrategy(
    existingId: String?,
    name: String,
    subtitle: String,
    desyncMethod: DesyncMethod,
    splitPos: Int,
    tlsRecordSplit: Boolean,
    tlsRecordSplitChunks: Int,
    quicRepeats: Int,
    fakeTtl: Int,
    splitDelayMs: Int,
    useOob: Boolean,
    httpHostCase: Boolean,
    httpHostNoSpace: Boolean,
  ) {
    viewModelScope.launch {
      val id = existingId ?: "custom_${UUID.randomUUID().toString().take(8)}"
      val isCustom = existingId == null || uiState.value.strategies.firstOrNull { it.id == existingId }?.isCustom == true
      val flags = buildString {
        append("winws2 --lua-desync=${desyncMethod.cliName}:pos=$splitPos")
        if (tlsRecordSplit) append(",sniext($tlsRecordSplitChunks)")
        if (useOob) append(" --oob")
        if (httpHostCase) append(" --dpi-desync-hostcase")
        append(" --filter-udp=443 --lua-desync=fake:ttl=$fakeTtl:repeats=$quicRepeats")
      }
      val existing = existingId?.let { repository.getStrategyById(it) }
      val entity =
        StrategyEntity(
          id = id,
          name = name.ifBlank { "Custom Strategy" },
          subtitle = subtitle.ifBlank { "Пользовательская конфигурация zapret2" },
          isRecommended = existing?.isRecommended ?: false,
          isCustom = isCustom,
          desyncMethod = desyncMethod,
          splitPos = splitPos,
          tlsRecordSplit = tlsRecordSplit,
          tlsRecordSplitChunks = tlsRecordSplitChunks,
          quicRepeats = quicRepeats,
          fakeTtl = fakeTtl,
          splitDelayMs = splitDelayMs,
          useOob = useOob,
          httpHostCase = httpHostCase,
          httpHostNoSpace = httpHostNoSpace,
          cliFlagsPreview = flags,
          sortOrder = existing?.sortOrder ?: 100,
        )
      repository.saveStrategy(entity)
      repository.selectStrategy(id)
      reloadIfConnected()
    }
  }

  fun deleteCustomStrategy(id: String) {
    viewModelScope.launch {
      repository.deleteCustomStrategy(id)
      reloadIfConnected()
    }
  }

  fun setIpsetMode(mode: IpsetMode) {
    viewModelScope.launch {
      repository.setIpsetMode(mode)
      TunnelRuntimeState.log(LogLevel.INFO, "IPSET", "Режим IPSet изменён на ${mode.title}")
      reloadIfConnected()
    }
  }

  fun setGameFilterEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setGameFilterEnabled(enabled)
      TunnelRuntimeState.log(
        LogLevel.INFO,
        "GAMEFILTER",
        if (enabled) "Game Filter включён" else "Game Filter отключён",
      )
      reloadIfConnected()
    }
  }

  fun setYoutubeWsMode(enabled: Boolean) {
    viewModelScope.launch {
      repository.setYoutubeWsMode(enabled)
      TunnelRuntimeState.log(
        LogLevel.INFO,
        "YT-WS",
        if (enabled) "YouTube WS Mode (wssize) включён" else "YouTube WS Mode отключён",
      )
      reloadIfConnected()
    }
  }

  fun setQuicDesyncEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setQuicDesyncEnabled(enabled)
      reloadIfConnected()
    }
  }

  fun setDohEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setDohEnabled(enabled)
      TunnelRuntimeState.log(
        LogLevel.INFO,
        "DOH",
        if (enabled) "DNS over HTTPS включён" else "DNS over HTTPS отключён",
      )
      reloadIfConnected()
    }
  }

  fun setBlockQuicUdp(blocked: Boolean) {
    viewModelScope.launch {
      repository.setBlockQuicUdp(blocked)
      reloadIfConnected()
    }
  }

  fun setDnsProvider(provider: DnsProvider) {
    viewModelScope.launch {
      repository.setDnsProvider(provider)
      _diagnosticTargets.value = DiagnosticsRunner.defaultTargets(provider)
      TunnelRuntimeState.log(LogLevel.INFO, "DNS", "Выбран DNS: ${provider.label} (${provider.ip})")
      reloadIfConnected()
    }
  }

  fun toggleExcludedApp(packageName: String) {
    viewModelScope.launch {
      repository.toggleExcludedApp(packageName)
      val settings = repository.getCurrentSettings()
      _launcherApps.value = repository.loadLauncherApps(settings.excludedApps)
      reloadIfConnected()
    }
  }

  fun addFilterRule(category: ListCategory, pattern: String, note: String) {
    viewModelScope.launch {
      repository.addFilterRule(category, pattern, note)
      TunnelRuntimeState.log(LogLevel.INFO, "LISTS", "Добавлено правило в ${category.fileName}: $pattern")
      reloadIfConnected()
    }
  }

  fun toggleFilterRule(id: Long, enabled: Boolean) {
    viewModelScope.launch {
      repository.toggleFilterRule(id, enabled)
      reloadIfConnected()
    }
  }

  fun deleteFilterRule(id: Long) {
    viewModelScope.launch {
      repository.deleteFilterRule(id)
      reloadIfConnected()
    }
  }

  fun resetListsToDefaults() {
    viewModelScope.launch {
      repository.resetListsToDefaults()
      TunnelRuntimeState.log(LogLevel.INFO, "LISTS", "Списки доменов и IPSet сброшены к v2.0.0")
      reloadIfConnected()
    }
  }

  fun runDiagnostics() {
    if (_isRunningDiagnostics.value) return
    viewModelScope.launch {
      _isRunningDiagnostics.value = true
      val base = DiagnosticsRunner.defaultTargets(uiState.value.settings.dnsProvider)
      _diagnosticTargets.value = base.map { it.copy(isRunning = true, statusMessage = "Проверка…") }
      TunnelRuntimeState.log(LogLevel.INFO, "DIAG", "Запуск диагностики доступности сервисов…")

      val updated = base.toMutableList()
      for (i in base.indices) {
        val result = DiagnosticsRunner.checkTarget(base[i])
        updated[i] = result
        _diagnosticTargets.value = updated.toList()
      }
      _isRunningDiagnostics.value = false
    }
  }

  fun runStrategyBenchmark() {
    if (_isBenchmarking.value) return
    viewModelScope.launch {
      _isBenchmarking.value = true
      _benchmarkResults.value = emptyList()
      val list = uiState.value.strategies
      TunnelRuntimeState.log(LogLevel.INFO, "BENCH", "Запуск автоподбора среди ${list.size} стратегий…")
      val results =
        DiagnosticsRunner.benchmarkStrategies(list) { current ->
          _benchmarkingName.value = current.name
        }
      _benchmarkResults.value = results
      _benchmarkingName.value = null
      _isBenchmarking.value = false
      results.firstOrNull()?.let { best ->
        TunnelRuntimeState.log(
          LogLevel.INFO,
          "BENCH",
          "Лидер: ${best.strategyName} (${best.passedTargets}/${best.totalTargets}, ~${best.avgLatencyMs}ms)",
        )
      }
    }
  }

  fun clearLogs() {
    TunnelRuntimeState.clearLogs()
  }

  fun toggleTheme() {
    _isDarkTheme.value = !_isDarkTheme.value
  }
}
