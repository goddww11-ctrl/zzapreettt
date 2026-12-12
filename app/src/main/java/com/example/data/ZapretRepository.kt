package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.model.AppFilterItem
import com.example.model.DnsProvider
import com.example.model.FilterRuleEntity
import com.example.model.IpsetMode
import com.example.model.ListCategory
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.model.SniHit
import com.example.model.StrategyEntity
import com.example.model.TunnelState
import com.example.model.TunnelTelemetry
import com.example.model.ZapretSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Process-wide live state shared between ZapretVpnService and UI/ViewModel.
 */
object TunnelRuntimeState {
  private val _telemetry = MutableStateFlow(TunnelTelemetry())
  val telemetry: StateFlow<TunnelTelemetry> = _telemetry.asStateFlow()

  private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
  val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

  private var nextLogId = 1L

  fun updateState(state: TunnelState, strategyName: String? = null) {
    _telemetry.update { current ->
      val startedAt =
        when (state) {
          TunnelState.CONNECTED -> if (current.startedAtMs == 0L) System.currentTimeMillis() else current.startedAtMs
          TunnelState.DISCONNECTED -> 0L
          TunnelState.CONNECTING -> 0L
        }
      current.copy(
        state = state,
        activeStrategyName = strategyName ?: current.activeStrategyName,
        startedAtMs = startedAt,
        uptimeSeconds = if (state == TunnelState.DISCONNECTED) 0L else current.uptimeSeconds,
        activeFlows = if (state == TunnelState.DISCONNECTED) 0 else current.activeFlows,
      )
    }
  }

  fun tickUptime() {
    _telemetry.update { current ->
      if (current.state == TunnelState.CONNECTED && current.startedAtMs > 0L) {
        current.copy(uptimeSeconds = (System.currentTimeMillis() - current.startedAtMs) / 1000L)
      } else {
        current
      }
    }
  }

  fun addTraffic(rxBytes: Long = 0L, txBytes: Long = 0L) {
    _telemetry.update {
      it.copy(bytesRx = it.bytesRx + rxBytes, bytesTx = it.bytesTx + txBytes)
    }
  }

  fun setActiveFlows(count: Int) {
    _telemetry.update { it.copy(activeFlows = count) }
  }

  fun recordDohQuery() {
    _telemetry.update { it.copy(dohQueries = it.dohQueries + 1) }
  }

  fun recordDesync(host: String, technique: String, isQuic: Boolean = false) {
    _telemetry.update { current ->
      val hit = SniHit(host = host, technique = technique, timestampMs = System.currentTimeMillis(), desyncApplied = true)
      val updatedHits = (listOf(hit) + current.recentSniHits.filterNot { it.host == host && it.technique == technique }).take(25)
      current.copy(
        desyncedPackets = current.desyncedPackets + 1,
        quicFakePackets = if (isQuic) current.quicFakePackets + 1 else current.quicFakePackets,
        recentSniHits = updatedHits,
      )
    }
  }

  fun resetCounters() {
    _telemetry.update {
      TunnelTelemetry(activeStrategyName = it.activeStrategyName)
    }
  }

  @Synchronized
  fun log(level: LogLevel, tag: String, message: String) {
    val entry =
      LogEntry(
        id = nextLogId++,
        timestampMs = System.currentTimeMillis(),
        level = level,
        tag = tag,
        message = message,
      )
    _logs.update { current -> (listOf(entry) + current).take(250) }
  }

  fun clearLogs() {
    _logs.value = emptyList()
  }
}

class ZapretRepository(private val context: Context) {
  private val db = ZapretDatabase.getInstance(context)
  private val strategyDao = db.strategyDao()
  private val filterRuleDao = db.filterRuleDao()
  private val prefs = ZapretPreferences(context)
  private val seedMutex = Mutex()

  val strategiesFlow: Flow<List<StrategyEntity>> = strategyDao.observeAll()
  val filterRulesFlow: Flow<List<FilterRuleEntity>> = filterRuleDao.observeAll()
  val settingsFlow: Flow<ZapretSettings> = prefs.settingsFlow
  val telemetryFlow: StateFlow<TunnelTelemetry> = TunnelRuntimeState.telemetry
  val logsFlow: StateFlow<List<LogEntry>> = TunnelRuntimeState.logs

  suspend fun ensureSeeded() =
    seedMutex.withLock {
      if (strategyDao.count() == 0) {
        strategyDao.upsertAll(ZapretDefaults.defaultStrategies())
      }
      if (filterRuleDao.count() == 0) {
        filterRuleDao.insertAll(ZapretDefaults.defaultFilterRules())
      }
    }

  suspend fun getCurrentSettings(): ZapretSettings = prefs.getCurrentSettings()

  suspend fun getStrategyById(id: String): StrategyEntity? {
    ensureSeeded()
    return strategyDao.getById(id) ?: strategyDao.getAll().firstOrNull()
  }

  suspend fun getAllStrategies(): List<StrategyEntity> {
    ensureSeeded()
    return strategyDao.getAll()
  }

  suspend fun getEnabledFilterRules(): List<FilterRuleEntity> {
    ensureSeeded()
    return filterRuleDao.getAllEnabled()
  }

  suspend fun selectStrategy(strategyId: String) = prefs.setSelectedStrategy(strategyId)

  suspend fun saveStrategy(strategy: StrategyEntity) = strategyDao.upsert(strategy)

  suspend fun deleteCustomStrategy(id: String) {
    strategyDao.deleteCustom(id)
    val current = prefs.getCurrentSettings()
    if (current.selectedStrategyId == id) {
      prefs.setSelectedStrategy("alt11")
    }
  }

  suspend fun setIpsetMode(mode: IpsetMode) = prefs.setIpsetMode(mode)

  suspend fun setGameFilterEnabled(enabled: Boolean) = prefs.setGameFilterEnabled(enabled)

  suspend fun setYoutubeWsMode(enabled: Boolean) = prefs.setYoutubeWsMode(enabled)

  suspend fun setQuicDesyncEnabled(enabled: Boolean) = prefs.setQuicDesyncEnabled(enabled)

  suspend fun setDohEnabled(enabled: Boolean) = prefs.setDohEnabled(enabled)

  suspend fun setBlockQuicUdp(blocked: Boolean) = prefs.setBlockQuicUdp(blocked)

  suspend fun setDnsProvider(provider: DnsProvider) = prefs.setDnsProvider(provider)

  suspend fun toggleExcludedApp(packageName: String) = prefs.toggleExcludedApp(packageName)

  suspend fun addFilterRule(category: ListCategory, pattern: String, note: String) {
    val clean = pattern.trim().lowercase().removePrefix("^")
    if (clean.isNotEmpty()) {
      filterRuleDao.insert(FilterRuleEntity(category = category, pattern = clean, note = note.trim(), enabled = true))
    }
  }

  suspend fun toggleFilterRule(id: Long, enabled: Boolean) = filterRuleDao.setEnabled(id, enabled)

  suspend fun deleteFilterRule(id: Long) = filterRuleDao.deleteById(id)

  suspend fun resetListsToDefaults() {
    filterRuleDao.clearAll()
    filterRuleDao.insertAll(ZapretDefaults.defaultFilterRules())
  }

  suspend fun loadLauncherApps(excludedSet: Set<String>): List<AppFilterItem> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
      val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
      val seen = HashSet<String>()
      val list = ArrayList<AppFilterItem>()
      for (info in resolved) {
        val pkg = info.activityInfo?.packageName ?: continue
        if (pkg == context.packageName || !seen.add(pkg)) continue
        val appInfo = info.activityInfo.applicationInfo
        val label = info.loadLabel(pm).toString()
        val isGame =
          (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
            (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
              appInfo.category == ApplicationInfo.CATEGORY_GAME)
        list.add(
          AppFilterItem(
            packageName = pkg,
            label = label,
            isGameLikely = isGame,
            excluded = pkg in excludedSet,
          )
        )
      }
      list.sortedWith(compareByDescending<AppFilterItem> { it.excluded }.thenByDescending { it.isGameLikely }.thenBy { it.label.lowercase() })
    }
}
