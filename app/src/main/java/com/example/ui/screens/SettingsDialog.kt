package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DnsProvider
import com.example.ui.ZapretUiState

@Composable
fun SettingsDialog(
  uiState: ZapretUiState,
  onSelectDns: (DnsProvider) -> Unit,
  onToggleDoh: (Boolean) -> Unit,
  onToggleBlockQuic: (Boolean) -> Unit,
  onToggleTheme: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = stringResource(R.string.dns_server_label),
          style = MaterialTheme.typography.labelLarge,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          DnsProvider.entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              pair.forEach { dns ->
                FilterChip(
                  selected = uiState.settings.dnsProvider == dns,
                  onClick = { onSelectDns(dns) },
                  label = { Text("${dns.label} (${dns.ip})", maxLines = 1) },
                  modifier = Modifier.weight(1f).testTag("dns_chip_${dns.name.lowercase()}"),
                )
              }
            }
          }
        }

        HorizontalDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
              text = stringResource(R.string.doh_label),
              style = MaterialTheme.typography.labelLarge,
            )
            Text(
              text = stringResource(R.string.doh_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = uiState.settings.dohEnabled,
            onCheckedChange = onToggleDoh,
            modifier = Modifier.testTag("doh_switch"),
          )
        }

        HorizontalDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
              text = stringResource(R.string.block_quic_label),
              style = MaterialTheme.typography.labelLarge,
            )
            Text(
              text = stringResource(R.string.block_quic_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = uiState.settings.blockQuicUdp,
            onCheckedChange = onToggleBlockQuic,
            modifier = Modifier.testTag("block_quic_switch"),
          )
        }

        HorizontalDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Тёмная тема терминала", style = MaterialTheme.typography.labelLarge)
            Text(
              text = "Переключить светлую / тёмную палитру",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = uiState.isDarkTheme, onCheckedChange = { onToggleTheme() })
        }

        HorizontalDivider()

        Text(
          text = "Ядро: Flowseal/zapret-discord-youtube v2.0.0 (zapret2 / winws2 Android port)",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Готово") }
    },
  )
}
