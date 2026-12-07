package org.tirasweel.kaimonologger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.tirasweel.kaimonologger.ui.screens.SettingsScreen
import org.tirasweel.kaimonologger.ui.screens.ShoppingScreen

enum class AppDestination(
    val route: String,
    val label: String,
    val description: String,
) {
    Shopping("shopping", "買い物", "買い物リスト"),
    Consumables("consumables", "消耗品", "消耗品・残量管理（準備中）"),
    History("history", "履歴", "購入履歴（準備中）"),
    Settings("settings", "設定", "サーバ接続設定"),
}

private fun AppDestination.icon(): ImageVector = when (this) {
    AppDestination.Shopping -> Icons.Default.ShoppingCart
    AppDestination.Consumables -> Icons.Default.Inventory2
    AppDestination.History -> Icons.Default.History
    AppDestination.Settings -> Icons.Default.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KaimonoApp() {
    val context = LocalContext.current
    val viewModel: KaimonoViewModel = viewModel(factory = KaimonoViewModel.factory(context))
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val activeTab = AppDestination.entries.find { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    } ?: AppDestination.Shopping

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val navigateToTab: (AppDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = activeTab.label) },
                actions = {
                    if (uiState.isConfigured && activeTab != AppDestination.Settings) {
                        IconButton(
                            onClick = { viewModel.refreshAll() },
                            enabled = !uiState.isLoading,
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "再読み込み")
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                AppDestination.entries.forEach { destination ->
                    val selected = currentDestination?.hierarchy?.any {
                        it.route == destination.route
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToTab(destination) },
                        icon = {
                            Icon(
                                imageVector = destination.icon(),
                                contentDescription = destination.label,
                            )
                        },
                        label = { Text(text = destination.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Shopping.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(AppDestination.Shopping.route) {
                ShoppingScreen(
                    isConfigured = uiState.isConfigured,
                    isFromCache = uiState.isFromCache,
                    errorMessage = uiState.errorMessage,
                    shoppingItems = uiState.shoppingItems,
                    showChecked = uiState.showCheckedShopping,
                    consumables = uiState.items,
                    stores = uiState.stores,
                    onOpenSettings = { navigateToTab(AppDestination.Settings) },
                    onRetry = { viewModel.refreshAll() },
                    onToggleShowChecked = { viewModel.toggleShowChecked() },
                    onToggleItemChecked = { viewModel.toggleShoppingChecked(it) },
                    onAddItem = viewModel::addShoppingItem,
                    onDeleteItem = viewModel::deleteShoppingItem,
                    onClearChecked = viewModel::clearCheckedShopping,
                    onCheckoutChecked = viewModel::checkoutCheckedItems,
                )
            }
            composable(AppDestination.Consumables.route) {
                PlaceholderScreen(destination = AppDestination.Consumables)
            }
            composable(AppDestination.History.route) {
                PlaceholderScreen(destination = AppDestination.History)
            }
            composable(AppDestination.Settings.route) {
                SettingsScreen(
                    serverUrl = uiState.serverUrl,
                    apiToken = uiState.apiToken,
                    isTestingConnection = uiState.isTestingConnection,
                    connectionTestResult = uiState.connectionTestResult,
                    onTestConnection = viewModel::testConnection,
                    onSave = viewModel::saveSettings,
                )
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(destination: AppDestination) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = destination.label,
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = destination.description,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
