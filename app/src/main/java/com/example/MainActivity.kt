package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.TunnelState
import com.example.ui.ZapretViewModel
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.ListsScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.StrategiesScreen
import com.example.ui.screens.TunnelScreen
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ZapretTheme

object ZapretRoutes {
  const val TUNNEL = "tunnel"
  const val STRATEGIES = "strategies"
  const val LISTS = "lists"
  const val DIAGNOSTICS = "diagnostics"
}

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: ZapretViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      ZapretTheme(darkTheme = uiState.isDarkTheme) {
        ZapretAppShell(viewModel = viewModel)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZapretAppShell(viewModel: ZapretViewModel) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  var showSettings by remember { mutableStateOf(false) }

  val vpnConsentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        viewModel.startTunnel()
      }
    }

  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      val prepareIntent = VpnService.prepare(context)
      if (prepareIntent != null) {
        vpnConsentLauncher.launch(prepareIntent)
      } else {
        viewModel.startTunnel()
      }
    }

  val onToggleVpn: () -> Unit = {
    if (uiState.telemetry.state == TunnelState.CONNECTED || uiState.telemetry.state == TunnelState.CONNECTING) {
      viewModel.stopTunnel()
    } else {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
      ) {
        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      } else {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
          vpnConsentLauncher.launch(prepareIntent)
        } else {
          viewModel.startTunnel()
        }
      }
    }
  }

  val tabs =
    listOf(
      NavTab(ZapretRoutes.TUNNEL, R.string.nav_tunnel, Icons.Filled.Shield, Icons.Outlined.Shield),
      NavTab(ZapretRoutes.STRATEGIES, R.string.nav_strategies, Icons.Filled.Build, Icons.Outlined.Build),
      NavTab(
        ZapretRoutes.LISTS,
        R.string.nav_lists,
        Icons.AutoMirrored.Filled.ListAlt,
        Icons.AutoMirrored.Outlined.ListAlt,
      ),
      NavTab(
        ZapretRoutes.DIAGNOSTICS,
        R.string.nav_diagnostics,
        Icons.Filled.NetworkCheck,
        Icons.Outlined.NetworkCheck,
      ),
    )

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination

  val navigateToTab: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      topBar = {
        CenterAlignedTopAppBar(
          title = {
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
              )
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = "2.0.0",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          },
          actions = {
            IconButton(
              onClick = { showSettings = true },
              modifier = Modifier.size(48.dp).testTag("settings_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.settings_title),
              )
            }
          },
          colors =
            TopAppBarDefaults.centerAlignedTopAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            tabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                modifier = Modifier.testTag("nav_tab_${tab.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            tabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag("nav_rail_${tab.route}"),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = ZapretRoutes.TUNNEL,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
          composable(ZapretRoutes.TUNNEL) {
            TunnelScreen(
              uiState = uiState,
              onToggleVpn = onToggleVpn,
              onNavigateToStrategies = { navigateToTab(ZapretRoutes.STRATEGIES) },
              onSetIpsetMode = viewModel::setIpsetMode,
              onToggleGameFilter = viewModel::setGameFilterEnabled,
              onToggleYoutubeWs = viewModel::setYoutubeWsMode,
              onToggleQuicDesync = viewModel::setQuicDesyncEnabled,
            )
          }
          composable(ZapretRoutes.STRATEGIES) {
            StrategiesScreen(
              strategies = uiState.strategies,
              activeStrategyId = uiState.settings.selectedStrategyId,
              onSelectStrategy = viewModel::selectStrategy,
              onSaveStrategy = viewModel::saveStrategy,
              onDeleteCustomStrategy = viewModel::deleteCustomStrategy,
            )
          }
          composable(ZapretRoutes.LISTS) {
            ListsScreen(
              uiState = uiState,
              onAddRule = viewModel::addFilterRule,
              onToggleRule = viewModel::toggleFilterRule,
              onDeleteRule = viewModel::deleteFilterRule,
              onResetDefaults = viewModel::resetListsToDefaults,
              onSetIpsetMode = viewModel::setIpsetMode,
              onToggleGameFilter = viewModel::setGameFilterEnabled,
              onToggleExcludedApp = viewModel::toggleExcludedApp,
            )
          }
          composable(ZapretRoutes.DIAGNOSTICS) {
            DiagnosticsScreen(
              uiState = uiState,
              onRunDiagnostics = viewModel::runDiagnostics,
              onRunBenchmark = viewModel::runStrategyBenchmark,
              onApplyStrategy = { stratId ->
                viewModel.selectStrategy(stratId)
                navigateToTab(ZapretRoutes.TUNNEL)
              },
              onClearLogs = viewModel::clearLogs,
            )
          }
        }
      }
    }
  }

  if (showSettings) {
    SettingsDialog(
      uiState = uiState,
      onSelectDns = viewModel::setDnsProvider,
      onToggleDoh = viewModel::setDohEnabled,
      onToggleBlockQuic = viewModel::setBlockQuicUdp,
      onToggleTheme = viewModel::toggleTheme,
      onDismiss = { showSettings = false },
    )
  }
}
