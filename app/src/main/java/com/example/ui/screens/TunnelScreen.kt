package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.IpsetMode
import com.example.model.SniHit
import com.example.model.TunnelState
import com.example.ui.ZapretUiState
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TunnelScreen(
  uiState: ZapretUiState,
  onToggleVpn: () -> Unit,
  onNavigateToStrategies: () -> Unit,
  onSetIpsetMode: (IpsetMode) -> Unit,
  onToggleGameFilter: (Boolean) -> Unit,
  onToggleYoutubeWs: (Boolean) -> Unit,
  onToggleQuicDesync: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val telemetry = uiState.telemetry
  val isConnected = telemetry.state == TunnelState.CONNECTED
  val isConnecting = telemetry.state == TunnelState.CONNECTING

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // 1. Hero Tunnel Control Card
    item {
      HeroTunnelCard(
        state = telemetry.state,
        uptimeSeconds = telemetry.uptimeSeconds,
        dnsLabel =
          if (uiState.settings.dohEnabled) "${uiState.settings.dnsProvider.ip} DoH"
          else uiState.settings.dnsProvider.ip,
        onToggleVpn = onToggleVpn,
        modifier = Modifier.widthIn(max = 640.dp),
      )
    }

    // 2. Active Strategy Card
    item {
      ActiveStrategyBanner(
        strategyName = uiState.activeStrategy?.name ?: telemetry.activeStrategyName,
        cliFlags = uiState.activeStrategy?.cliFlagsPreview ?: "winws2 --lua-desync=fake,multisplit",
        onClickChange = onNavigateToStrategies,
        modifier = Modifier.widthIn(max = 640.dp),
      )
    }

    // 3. Telemetry Grid
    item {
      TelemetryMetricsGrid(
        bytesRx = telemetry.bytesRx,
        bytesTx = telemetry.bytesTx,
        desyncedPackets = telemetry.desyncedPackets,
        activeFlows = telemetry.activeFlows,
        isConnected = isConnected || isConnecting,
        modifier = Modifier.widthIn(max = 640.dp),
      )
    }

    // 4. Quick Controls (service.bat 2.0 analog)
    item {
      QuickServiceControlsCard(
        ipsetMode = uiState.settings.ipsetMode,
        gameFilterEnabled = uiState.settings.gameFilterEnabled,
        youtubeWsMode = uiState.settings.youtubeWsMode,
        quicDesyncEnabled = uiState.settings.quicDesyncEnabled,
        onSetIpsetMode = onSetIpsetMode,
        onToggleGameFilter = onToggleGameFilter,
        onToggleYoutubeWs = onToggleYoutubeWs,
        onToggleQuicDesync = onToggleQuicDesync,
        modifier = Modifier.widthIn(max = 640.dp),
      )
    }

    // 5. Recent SNI Hits
    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.recent_sni_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Text(
            text = "${telemetry.recentSniHits.size}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
    }

    if (telemetry.recentSniHits.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Hub,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = stringResource(R.string.recent_sni_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(telemetry.recentSniHits.take(10), key = { "${it.host}_${it.timestampMs}" }) { hit ->
        SniHitRow(hit = hit, modifier = Modifier.widthIn(max = 640.dp))
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

@Composable
private fun HeroTunnelCard(
  state: TunnelState,
  uptimeSeconds: Long,
  dnsLabel: String,
  onToggleVpn: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor by
    animateColorAsState(
      targetValue =
        when (state) {
          TunnelState.CONNECTED -> MaterialTheme.colorScheme.primary
          TunnelState.CONNECTING -> MaterialTheme.colorScheme.tertiary
          TunnelState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
        },
      label = "heroAccent",
    )

  val pulse = rememberInfiniteTransition(label = "pulse")
  val pulseScale by
    pulse.animateFloat(
      initialValue = 1f,
      targetValue = if (state == TunnelState.CONNECTED) 1.14f else 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1500, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulseScale",
    )

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Image(
        painter = painterResource(id = R.drawable.img_tunnel_hero),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize().alpha(if (state == TunnelState.CONNECTED) 0.42f else 0.18f),
      )
      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.horizontalGradient(
                colors =
                  listOf(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                  )
              )
            )
      )

      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = accentColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accentColor))
              Text(
                text =
                  when (state) {
                    TunnelState.CONNECTED -> stringResource(R.string.status_connected)
                    TunnelState.CONNECTING -> stringResource(R.string.status_connecting)
                    TunnelState.DISCONNECTED -> stringResource(R.string.status_disconnected)
                  },
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Dns,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = dnsLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Zapret 2 Tunnel",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                if (state == TunnelState.CONNECTED) {
                  "Время работы: ${formatDuration(uptimeSeconds)}"
                } else {
                  "Ядро zapret2 (v2.0.0) для Discord, YouTube и Cloudflare"
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Spacer(modifier = Modifier.width(12.dp))

          Box(contentAlignment = Alignment.Center) {
            if (state == TunnelState.CONNECTED) {
              Box(
                modifier =
                  Modifier.size(72.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
              )
            }
            Box(
              modifier =
                Modifier.size(64.dp)
                  .clip(CircleShape)
                  .background(
                    if (state == TunnelState.CONNECTED) accentColor
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                  )
                  .border(2.dp, accentColor, CircleShape)
                  .clickable(onClick = onToggleVpn)
                  .testTag("vpn_toggle_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Default.PowerSettingsNew,
                contentDescription =
                  if (state == TunnelState.CONNECTED) stringResource(R.string.action_disconnect)
                  else stringResource(R.string.action_connect),
                tint =
                  if (state == TunnelState.CONNECTED) MaterialTheme.colorScheme.onPrimary
                  else accentColor,
                modifier = Modifier.size(30.dp),
              )
            }
          }
        }

        Button(
          onClick = onToggleVpn,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("vpn_primary_button"),
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (state == TunnelState.CONNECTED) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.primary,
              contentColor =
                if (state == TunnelState.CONNECTED) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          AnimatedContent(targetState = state, label = "btnLabel") { current ->
            Text(
              text =
                when (current) {
                  TunnelState.CONNECTED -> stringResource(R.string.action_disconnect)
                  TunnelState.CONNECTING -> stringResource(R.string.status_connecting)
                  TunnelState.DISCONNECTED -> stringResource(R.string.action_connect)
                },
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ActiveStrategyBanner(
  strategyName: String,
  cliFlags: String,
  onClickChange: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth().clickable(onClick = onClickChange).testTag("active_strategy_card"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.active_strategy_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(
          onClick = onClickChange,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Text(stringResource(R.string.change_strategy))
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Text(
        text = strategyName,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = cliFlags,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.secondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(10.dp),
        )
      }
    }
  }
}

@Composable
private fun TelemetryMetricsGrid(
  bytesRx: Long,
  bytesTx: Long,
  desyncedPackets: Long,
  activeFlows: Int,
  isConnected: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      MetricTile(
        title = stringResource(R.string.metric_rx),
        value = formatBytes(bytesRx),
        icon = Icons.Default.Download,
        accent = MaterialTheme.colorScheme.primary,
        modifier = Modifier.weight(1f),
      )
      MetricTile(
        title = stringResource(R.string.metric_tx),
        value = formatBytes(bytesTx),
        icon = Icons.Default.Upload,
        accent = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.weight(1f),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      MetricTile(
        title = stringResource(R.string.metric_desynced),
        value = desyncedPackets.toString(),
        icon = Icons.Default.Bolt,
        accent = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.weight(1f),
      )
      MetricTile(
        title = "Потоки",
        value = if (isConnected) activeFlows.toString() else "0",
        icon = Icons.Default.Shield,
        accent = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun MetricTile(
  title: String,
  value: String,
  icon: ImageVector,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun QuickServiceControlsCard(
  ipsetMode: IpsetMode,
  gameFilterEnabled: Boolean,
  youtubeWsMode: Boolean,
  quicDesyncEnabled: Boolean,
  onSetIpsetMode: (IpsetMode) -> Unit,
  onToggleGameFilter: (Boolean) -> Unit,
  onToggleYoutubeWs: (Boolean) -> Unit,
  onToggleQuicDesync: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Text(
        text = stringResource(R.string.quick_controls_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )

      // IPSet Mode selector
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(R.string.ipset_mode_title),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IpsetMode.entries.forEach { mode ->
            val selected = ipsetMode == mode
            FilterChip(
              selected = selected,
              onClick = { onSetIpsetMode(mode) },
              label = { Text(mode.title) },
              modifier = Modifier.weight(1f).testTag("ipset_chip_${mode.name.lowercase()}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }
        Text(
          text = ipsetMode.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // YouTube WS Mode (new in 2.0.0)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
          )
          Column {
            Text(
              text = stringResource(R.string.youtube_ws_title),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.youtube_ws_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Switch(
          checked = youtubeWsMode,
          onCheckedChange = onToggleYoutubeWs,
          modifier = Modifier.testTag("youtube_ws_switch"),
        )
      }

      // Game Filter Toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.SportsEsports,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
          )
          Column {
            Text(
              text = stringResource(R.string.game_filter_title),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.game_filter_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Switch(
          checked = gameFilterEnabled,
          onCheckedChange = onToggleGameFilter,
          modifier = Modifier.testTag("game_filter_switch"),
        )
      }

      // QUIC Desync Toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Bolt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Column {
            Text(
              text = stringResource(R.string.quic_desync_title),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.quic_desync_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Switch(
          checked = quicDesyncEnabled,
          onCheckedChange = onToggleQuicDesync,
          modifier = Modifier.testTag("quic_desync_switch"),
        )
      }
    }
  }
}

@Composable
private fun SniHitRow(hit: SniHit, modifier: Modifier = Modifier) {
  val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = hit.host,
          style = MaterialTheme.typography.labelLarge,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = hit.technique,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Text(
        text = timeFormat.format(Date(hit.timestampMs)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes < 1024) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
  val gb = mb / 1024.0
  return String.format(Locale.US, "%.2f GB", gb)
}

private fun formatDuration(totalSec: Long): String {
  val h = totalSec / 3600
  val m = (totalSec % 3600) / 60
  val s = totalSec % 60
  return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
  else String.format(Locale.US, "%02d:%02d", m, s)
}
