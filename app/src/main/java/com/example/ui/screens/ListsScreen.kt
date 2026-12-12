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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppFilterItem
import com.example.model.FilterRuleEntity
import com.example.model.IpsetMode
import com.example.model.ListCategory
import com.example.ui.ZapretUiState
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ListsScreen(
  uiState: ZapretUiState,
  onAddRule: (ListCategory, String, String) -> Unit,
  onToggleRule: (Long, Boolean) -> Unit,
  onDeleteRule: (Long) -> Unit,
  onResetDefaults: () -> Unit,
  onSetIpsetMode: (IpsetMode) -> Unit,
  onToggleGameFilter: (Boolean) -> Unit,
  onToggleExcludedApp: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var searchQuery by remember { mutableStateOf("") }
  var selectedDomainCat by remember { mutableStateOf(ListCategory.GENERAL) }
  var selectedIpsetCat by remember { mutableStateOf(ListCategory.IPSET_ALL) }
  var newPattern by remember { mutableStateOf("") }

  val tabs =
    listOf(
      stringResource(R.string.tab_domains),
      stringResource(R.string.tab_ipset),
      stringResource(R.string.tab_apps),
    )

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.lists_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (selectedTab != 2) {
          OutlinedButton(
            onClick = onResetDefaults,
            modifier = Modifier.height(40.dp).testTag("reset_lists_button"),
            contentPadding = PaddingValues(horizontal = 12.dp),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.reset_defaults), style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    item {
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
        tabs.forEachIndexed { index, title ->
          SegmentedButton(
            selected = selectedTab == index,
            onClick = { selectedTab = index },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
            modifier = Modifier.testTag("lists_tab_$index"),
          ) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).testTag("lists_search_input"),
      )
    }

    when (selectedTab) {
      0 -> {
        val domainCategories =
          listOf(
            ListCategory.GENERAL,
            ListCategory.GOOGLE,
            ListCategory.GENERAL_USER,
            ListCategory.EXCLUDE,
            ListCategory.EXCLUDE_USER,
          )
        item {
          androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(domainCategories) { cat ->
              FilterChip(
                selected = selectedDomainCat == cat,
                onClick = { selectedDomainCat = cat },
                label = { Text(cat.fileName.removeSuffix(".txt"), maxLines = 1) },
              )
            }
          }
        }

        item {
          AddRuleRow(
            value = newPattern,
            onValueChange = { newPattern = it },
            placeholder = "Например: youtube.com",
            onAdd = {
              if (newPattern.isNotBlank()) {
                onAddRule(selectedDomainCat, newPattern, "Добавлено вручную")
                newPattern = ""
              }
            },
            modifier = Modifier.widthIn(max = 640.dp),
          )
        }

        val filtered =
          uiState.filterRules.filter { rule ->
            rule.category == selectedDomainCat &&
              (searchQuery.isBlank() ||
                rule.pattern.contains(searchQuery, ignoreCase = true) ||
                rule.note.contains(searchQuery, ignoreCase = true))
          }

        items(filtered, key = { it.id }) { rule ->
          RuleItemCard(
            rule = rule,
            onToggle = { enabled -> onToggleRule(rule.id, enabled) },
            onDelete = { onDeleteRule(rule.id) },
            modifier = Modifier.widthIn(max = 640.dp),
          )
        }
      }

      1 -> {
        item {
          Card(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Переключатель IPSet (service.bat)",
                style = MaterialTheme.typography.titleMedium,
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IpsetMode.entries.forEach { mode ->
                  FilterChip(
                    selected = uiState.settings.ipsetMode == mode,
                    onClick = { onSetIpsetMode(mode) },
                    label = { Text(mode.title) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }
              Text(
                text = uiState.settings.ipsetMode.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        val ipCategories = listOf(ListCategory.IPSET_ALL, ListCategory.IPSET_EXCLUDE)
        item {
          Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ipCategories.forEach { cat ->
              FilterChip(
                selected = selectedIpsetCat == cat,
                onClick = { selectedIpsetCat = cat },
                label = { Text(cat.fileName) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        item {
          AddRuleRow(
            value = newPattern,
            onValueChange = { newPattern = it },
            placeholder = "Подсеть CIDR (162.159.0.0/16)",
            onAdd = {
              if (newPattern.isNotBlank()) {
                onAddRule(selectedIpsetCat, newPattern, "CIDR")
                newPattern = ""
              }
            },
            modifier = Modifier.widthIn(max = 640.dp),
          )
        }

        val filtered =
          uiState.filterRules.filter { rule ->
            rule.category == selectedIpsetCat &&
              (searchQuery.isBlank() ||
                rule.pattern.contains(searchQuery, ignoreCase = true) ||
                rule.note.contains(searchQuery, ignoreCase = true))
          }

        items(filtered, key = { it.id }) { rule ->
          RuleItemCard(
            rule = rule,
            onToggle = { enabled -> onToggleRule(rule.id, enabled) },
            onDelete = { onDeleteRule(rule.id) },
            modifier = Modifier.widthIn(max = 640.dp),
          )
        }
      }

      2 -> {
        item {
          Card(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = stringResource(R.string.game_filter_title),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Отмеченные приложения обходят DPI-туннель напрямую для нулевого пинга",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = uiState.settings.gameFilterEnabled,
                onCheckedChange = onToggleGameFilter,
              )
            }
          }
        }

        val apps =
          uiState.launcherApps.filter {
            searchQuery.isBlank() ||
              it.label.contains(searchQuery, ignoreCase = true) ||
              it.packageName.contains(searchQuery, ignoreCase = true)
          }

        items(apps, key = { it.packageName }) { app ->
          AppFilterRow(
            app = app,
            onToggle = { onToggleExcludedApp(app.packageName) },
            modifier = Modifier.widthIn(max = 640.dp),
          )
        }
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
private fun AddRuleRow(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  onAdd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      placeholder = { Text(placeholder) },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f).testTag("add_rule_input"),
    )
    Button(
      onClick = onAdd,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.height(54.dp).testTag("add_rule_button"),
    ) {
      Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add))
    }
  }
}

@Composable
private fun RuleItemCard(
  rule: FilterRuleEntity,
  onToggle: (Boolean) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text(
          text = rule.pattern,
          style = MaterialTheme.typography.labelLarge,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (rule.note.isNotBlank()) {
          Text(
            text = rule.note,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = rule.enabled, onCheckedChange = onToggle)
        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Default.DeleteOutline,
            contentDescription = stringResource(R.string.action_delete),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun AppFilterRow(
  app: AppFilterItem,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = app.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (app.isGameLikely) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.SportsEsports,
                  contentDescription = null,
                  modifier = Modifier.size(12.dp),
                  tint = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                  text = "Game",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
            }
          }
        }
        Text(
          text = app.packageName,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Switch(checked = app.excluded, onCheckedChange = { onToggle() })
    }
  }
}
