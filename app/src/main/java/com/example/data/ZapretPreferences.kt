package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.DnsProvider
import com.example.model.IpsetMode
import com.example.model.ZapretSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zapretDataStore: DataStore<Preferences> by preferencesDataStore(name = "zapret_prefs")

class ZapretPreferences(private val context: Context) {

  private object Keys {
    val SELECTED_STRATEGY_ID = stringPreferencesKey("selected_strategy_id")
    val IPSET_MODE = stringPreferencesKey("ipset_mode")
    val GAME_FILTER_ENABLED = booleanPreferencesKey("game_filter_enabled")
    val YOUTUBE_WS_MODE = booleanPreferencesKey("youtube_ws_mode")
    val QUIC_DESYNC_ENABLED = booleanPreferencesKey("quic_desync_enabled")
    val DOH_ENABLED = booleanPreferencesKey("doh_enabled")
    val BLOCK_QUIC_UDP = booleanPreferencesKey("block_quic_udp")
    val DNS_PROVIDER = stringPreferencesKey("dns_provider")
    val EXCLUDED_APPS = stringSetPreferencesKey("excluded_apps")
  }

  val settingsFlow: Flow<ZapretSettings> =
    context.zapretDataStore.data.map { prefs ->
      ZapretSettings(
        selectedStrategyId = prefs[Keys.SELECTED_STRATEGY_ID] ?: "alt11",
        ipsetMode =
          prefs[Keys.IPSET_MODE]?.let { name -> IpsetMode.entries.firstOrNull { it.name == name } }
            ?: IpsetMode.LOADED,
        gameFilterEnabled = prefs[Keys.GAME_FILTER_ENABLED] ?: true,
        youtubeWsMode = prefs[Keys.YOUTUBE_WS_MODE] ?: true,
        quicDesyncEnabled = prefs[Keys.QUIC_DESYNC_ENABLED] ?: true,
        dohEnabled = prefs[Keys.DOH_ENABLED] ?: true,
        blockQuicUdp = prefs[Keys.BLOCK_QUIC_UDP] ?: false,
        dnsProvider =
          prefs[Keys.DNS_PROVIDER]?.let { name -> DnsProvider.entries.firstOrNull { it.name == name } }
            ?: DnsProvider.CLOUDFLARE,
        excludedApps = prefs[Keys.EXCLUDED_APPS] ?: emptySet(),
      )
    }

  suspend fun getCurrentSettings(): ZapretSettings = settingsFlow.first()

  suspend fun setSelectedStrategy(strategyId: String) {
    context.zapretDataStore.edit { it[Keys.SELECTED_STRATEGY_ID] = strategyId }
  }

  suspend fun setIpsetMode(mode: IpsetMode) {
    context.zapretDataStore.edit { it[Keys.IPSET_MODE] = mode.name }
  }

  suspend fun setGameFilterEnabled(enabled: Boolean) {
    context.zapretDataStore.edit { it[Keys.GAME_FILTER_ENABLED] = enabled }
  }

  suspend fun setYoutubeWsMode(enabled: Boolean) {
    context.zapretDataStore.edit { it[Keys.YOUTUBE_WS_MODE] = enabled }
  }

  suspend fun setQuicDesyncEnabled(enabled: Boolean) {
    context.zapretDataStore.edit { it[Keys.QUIC_DESYNC_ENABLED] = enabled }
  }

  suspend fun setDohEnabled(enabled: Boolean) {
    context.zapretDataStore.edit { it[Keys.DOH_ENABLED] = enabled }
  }

  suspend fun setBlockQuicUdp(blocked: Boolean) {
    context.zapretDataStore.edit { it[Keys.BLOCK_QUIC_UDP] = blocked }
  }

  suspend fun setDnsProvider(provider: DnsProvider) {
    context.zapretDataStore.edit { it[Keys.DNS_PROVIDER] = provider.name }
  }

  suspend fun toggleExcludedApp(packageName: String) {
    context.zapretDataStore.edit { prefs ->
      val current = prefs[Keys.EXCLUDED_APPS]?.toMutableSet() ?: mutableSetOf()
      if (!current.add(packageName)) {
        current.remove(packageName)
      }
      prefs[Keys.EXCLUDED_APPS] = current
    }
  }
}
