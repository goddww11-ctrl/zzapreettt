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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DesyncMethod
import com.example.model.StrategyEntity
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@Composable
fun StrategiesScreen(
  strategies: List<StrategyEntity>,
  activeStrategyId: String,
  onSelectStrategy: (String) -> Unit,
  onSaveStrategy: (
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
  ) -> Unit,
  onDeleteCustomStrategy: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingStrategy by remember { mutableStateOf<StrategyEntity?>(null) }
  var showNewDialog by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showNewDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_strategy_fab"),
      ) {
        Icon(imageVector = Icons.Default.Add, contentDescription = stringResource(R.string.add_custom_strategy))
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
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
            text = stringResource(R.string.strategies_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.strategies_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      items(strategies, key = { it.id }) { strategy ->
        val isActive = strategy.id == activeStrategyId
        StrategyCard(
          strategy = strategy,
          isActive = isActive,
          onApply = { onSelectStrategy(strategy.id) },
          onEdit = { editingStrategy = strategy },
          onDelete = { onDeleteCustomStrategy(strategy.id) },
          modifier = Modifier.widthIn(max = 640.dp),
        )
      }

      item { Spacer(modifier = Modifier.height(72.dp)) }
    }
  }

  if (showNewDialog || editingStrategy != null) {
    StrategyEditorDialog(
      initial = editingStrategy,
      onDismiss = {
        showNewDialog = false
        editingStrategy = null
      },
      onSave = { name, subtitle, method, splitPos, tlsRec, tlsChunks, quicRep, fakeTtl, delayMs, oob, hostCase, hostNoSpace ->
        onSaveStrategy(
          editingStrategy?.id,
          name,
          subtitle,
          method,
          splitPos,
          tlsRec,
          tlsChunks,
          quicRep,
          fakeTtl,
          delayMs,
          oob,
          hostCase,
          hostNoSpace,
        )
        showNewDialog = false
        editingStrategy = null
      },
    )
  }
}

@Composable
private fun StrategyCard(
  strategy: StrategyEntity,
  isActive: Boolean,
  onApply: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth().testTag("strategy_card_${strategy.id}"),
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh
          else MaterialTheme.colorScheme.surface
      ),
    border =
      BorderStroke(
        width = if (isActive) 1.5.dp else 1.dp,
        color =
          if (isActive) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
      ),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = strategy.name,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (strategy.isRecommended) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Verified,
                  contentDescription = null,
                  modifier = Modifier.size(14.dp),
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = "2.0.0",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }
          if (strategy.isCustom) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
              Text(
                text = stringResource(R.string.strategy_custom_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }

      Text(
        text = strategy.subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // Parameter pills
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ParamBadge(label = "Метод", value = strategy.desyncMethod.cliName)
        ParamBadge(label = "Split", value = "pos=${strategy.splitPos}")
        ParamBadge(label = "TTL", value = "${strategy.fakeTtl}")
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = strategy.cliFlagsPreview,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.padding(10.dp),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isActive) {
          OutlinedButton(
            onClick = {},
            enabled = false,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.strategy_active_badge))
          }
        } else {
          Button(
            onClick = onApply,
            modifier = Modifier.weight(1f).height(48.dp).testTag("apply_strategy_${strategy.id}"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text(stringResource(R.string.action_apply))
          }
        }

        OutlinedButton(
          onClick = onEdit,
          modifier = Modifier.height(48.dp).testTag("edit_strategy_${strategy.id}"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit), modifier = Modifier.size(18.dp))
        }

        if (strategy.isCustom) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp).testTag("delete_strategy_${strategy.id}"),
          ) {
            Icon(
              imageVector = Icons.Default.Delete,
              contentDescription = stringResource(R.string.action_delete),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ParamBadge(label: String, value: String) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
  ) {
    Text(
      text = "$label: $value",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun StrategyEditorDialog(
  initial: StrategyEntity?,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    subtitle: String,
    method: DesyncMethod,
    splitPos: Int,
    tlsRec: Boolean,
    tlsChunks: Int,
    quicRepeats: Int,
    fakeTtl: Int,
    delayMs: Int,
    useOob: Boolean,
    httpHostCase: Boolean,
    httpHostNoSpace: Boolean,
  ) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "general (Custom)") }
  var subtitle by remember { mutableStateOf(initial?.subtitle ?: "Собственный пресет zapret2") }
  var method by remember { mutableStateOf(initial?.desyncMethod ?: DesyncMethod.FAKE_TLS_SPLIT) }
  var splitPos by remember { mutableFloatStateOf((initial?.splitPos ?: 1).toFloat()) }
  var tlsRec by remember { mutableStateOf(initial?.tlsRecordSplit ?: true) }
  var tlsChunks by remember { mutableFloatStateOf((initial?.tlsRecordSplitChunks ?: 4).toFloat()) }
  var quicRepeats by remember { mutableFloatStateOf((initial?.quicRepeats ?: 6).toFloat()) }
  var fakeTtl by remember { mutableFloatStateOf((initial?.fakeTtl ?: 4).toFloat()) }
  var delayMs by remember { mutableFloatStateOf((initial?.splitDelayMs ?: 3).toFloat()) }
  var useOob by remember { mutableStateOf(initial?.useOob ?: false) }
  var httpHostCase by remember { mutableStateOf(initial?.httpHostCase ?: true) }
  var httpHostNoSpace by remember { mutableStateOf(initial?.httpHostNoSpace ?: false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initial == null) stringResource(R.string.add_custom_strategy) else "Настройка стратегии",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Название") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = subtitle,
          onValueChange = { subtitle = it },
          label = { Text("Описание") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )

        Text("Метод десинхронизации", style = MaterialTheme.typography.labelLarge)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          DesyncMethod.entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              pair.forEach { m ->
                FilterChip(
                  selected = method == m,
                  onClick = { method = m },
                  label = { Text(m.cliName, maxLines = 1) },
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        Column {
          Text("Позиция сплита TCP: ${splitPos.roundToInt()}", style = MaterialTheme.typography.bodyMedium)
          Slider(value = splitPos, onValueChange = { splitPos = it }, valueRange = 1f..8f, steps = 6)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Фрагментация TLS Record (SNI)", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = tlsRec, onCheckedChange = { tlsRec = it })
        }

        if (tlsRec) {
          Column {
            Text("Количество TLS фрагментов: ${tlsChunks.roundToInt()}", style = MaterialTheme.typography.bodyMedium)
            Slider(value = tlsChunks, onValueChange = { tlsChunks = it }, valueRange = 2f..6f, steps = 3)
          }
        }

        Column {
          Text("QUIC фейк-пакеты (repeats): ${quicRepeats.roundToInt()}", style = MaterialTheme.typography.bodyMedium)
          Slider(value = quicRepeats, onValueChange = { quicRepeats = it }, valueRange = 1f..12f, steps = 10)
        }

        Column {
          Text("TTL фейк-пакетов (IP_TTL): ${fakeTtl.roundToInt()}", style = MaterialTheme.typography.bodyMedium)
          Slider(value = fakeTtl, onValueChange = { fakeTtl = it }, valueRange = 2f..10f, steps = 7)
        }

        Column {
          Text("Задержка между сегментами: ${delayMs.roundToInt()} мс", style = MaterialTheme.typography.bodyMedium)
          Slider(value = delayMs, onValueChange = { delayMs = it }, valueRange = 0f..10f, steps = 9)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("TCP Urgent (OOB) байт", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = useOob, onCheckedChange = { useOob = it })
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("HTTP HostCase (hOsT:)", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = httpHostCase, onCheckedChange = { httpHostCase = it })
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("HTTP Host без пробела", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = httpHostNoSpace, onCheckedChange = { httpHostNoSpace = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            name,
            subtitle,
            method,
            splitPos.roundToInt(),
            tlsRec,
            tlsChunks.roundToInt(),
            quicRepeats.roundToInt(),
            fakeTtl.roundToInt(),
            delayMs.roundToInt(),
            useOob,
            httpHostCase,
            httpHostNoSpace,
          )
        }
      ) {
        Text("Сохранить")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Отмена") }
    },
  )
}
