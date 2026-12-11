package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DiagnosticTargetResult
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.ui.ZapretUiState
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
  uiState: ZapretUiState,
  onRunDiagnostics: () -> Unit,
  onRunBenchmark: () -> Unit,
  onApplyStrategy: (String) -> Unit,
  onClearLogs: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.diagnostics_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = stringResource(R.string.diagnostics_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onRunDiagnostics,
          enabled = !uiState.isRunningDiagnostics,
          modifier = Modifier.weight(1f).height(48.dp).testTag("run_diagnostics_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          if (uiState.isRunningDiagnostics) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.run_diagnostics), maxLines = 1)
        }

        OutlinedButton(
          onClick = onRunBenchmark,
          enabled = !uiState.isBenchmarking,
          modifier = Modifier.weight(1f).height(48.dp).testTag("auto_benchmark_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          if (uiState.isBenchmarking) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.auto_benchmark), maxLines = 1)
        }
      }
    }

    if (uiState.isBenchmarking && uiState.benchmarkingStrategyName != null) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
              text = "Тестирование: ${uiState.benchmarkingStrategyName}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }
    }

    if (uiState.benchmarkResults.isNotEmpty()) {
      item {
        val top = uiState.benchmarkResults.first()
        Card(
          modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Результаты подбора стратегий",
              style = MaterialTheme.typography.titleMedium,
            )
            uiState.benchmarkResults.take(4).forEachIndexed { idx, res ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${idx + 1}. ${res.strategyName}",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                )
                Text(
                  text = "${res.passedTargets}/${res.totalTargets} • ${res.avgLatencyMs}ms",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            Button(
              onClick = { onApplyStrategy(top.strategyId) },
              modifier = Modifier.fillMaxWidth().height(44.dp),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Применить лидера: ${top.strategyName}")
            }
          }
        }
      }
    }

    items(uiState.diagnosticTargets, key = { it.id }) { target ->
      DiagnosticTargetCard(target = target, modifier = Modifier.widthIn(max = 640.dp))
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.logs_title),
          style = MaterialTheme.typography.titleMedium,
        )
        Row {
          IconButton(
            onClick = {
              val allText =
                uiState.logs.joinToString("\n") { "[${it.level}] ${it.tag}: ${it.message}" }
              clipboardManager.setText(AnnotatedString(allText))
            },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy))
          }
          IconButton(onClick = onClearLogs, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.DeleteSweep, contentDescription = stringResource(R.string.action_clear))
          }
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (uiState.logs.isEmpty()) {
            Text(
              text = "Журнал событий пуст",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            uiState.logs.take(40).forEach { entry ->
              LogLineRow(entry = entry)
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
private fun DiagnosticTargetCard(target: DiagnosticTargetResult, modifier: Modifier = Modifier) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = target.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Text(
              text = target.category,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = "${target.host}:${target.port} • ${target.statusMessage}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (target.dnsMs != null || target.tcpMs != null || target.tlsMs != null) {
          Text(
            text =
              "DNS ${target.dnsMs ?: "-"}ms  |  TCP ${target.tcpMs ?: "-"}ms  |  TLS ${target.tlsMs ?: "-"}ms" +
                (target.httpStatus?.let { "  |  HTTP $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      if (target.isRunning) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
      } else if (target.reachable) {
        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = "Доступен",
          tint = MaterialTheme.colorScheme.primary,
        )
      } else if (target.dnsMs != null || target.statusMessage != "Ожидает проверки") {
        Icon(
          imageVector = Icons.Default.ErrorOutline,
          contentDescription = "Ошибка",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun LogLineRow(entry: LogEntry) {
  val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
  val color =
    when (entry.level) {
      LogLevel.DESYNC -> MaterialTheme.colorScheme.primary
      LogLevel.INFO -> MaterialTheme.colorScheme.secondary
      LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
      LogLevel.ERROR -> MaterialTheme.colorScheme.error
    }
  Text(
    text = "${fmt.format(Date(entry.timestampMs))} [${entry.tag}] ${entry.message}",
    style = MaterialTheme.typography.labelSmall,
    fontFamily = JetBrainsMonoFamily,
    color = color,
  )
}
