package org.tirasweel.kaimonologger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import org.tirasweel.kaimonologger.ui.screens.ConsumableDetailScreen
import org.tirasweel.kaimonologger.ui.screens.ConsumablesScreen
import org.tirasweel.kaimonologger.ui.screens.HistoryScreen
import org.tirasweel.kaimonologger.ui.screens.SettingsScreen
import org.tirasweel.kaimonologger.ui.screens.ShoppingScreen
import org.tirasweel.kaimonologger.ui.screens.StoreDetailScreen
import org.tirasweel.kaimonologger.ui.screens.StoreManagementScreen
import org.tirasweel.kaimonologger.ui.theme.KaimonoTheme

private const val MAIN_TABS_ROUTE = "main"
private const val DETAIL_ROUTE = "consumables/{itemId}"
private const val STORE_MANAGEMENT_ROUTE = "settings/stores"
private const val STORE_DETAIL_ROUTE = "stores/{storeId}"

enum class AppDestination(
    val route: String,
    val label: String,
) {
    Shopping("shopping", "買い物"),
    Consumables("consumables", "消耗品"),
    History("history", "履歴"),
    Settings("settings", "設定"),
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
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { AppDestination.entries.size })
    val coroutineScope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isDetailRoute = currentDestination?.route == DETAIL_ROUTE
    val isStoreManageRoute = currentDestination?.route == STORE_MANAGEMENT_ROUTE
    val isStoreDetailRoute = currentDestination?.route == STORE_DETAIL_ROUTE
    val isSubScreen = isDetailRoute || isStoreManageRoute || isStoreDetailRoute
    val activeDetailItemId = if (isDetailRoute) {
        navBackStackEntry?.arguments?.getInt("itemId")
    } else {
        null
    }
    val activeStoreDetailId = if (isStoreDetailRoute) {
        navBackStackEntry?.arguments?.getInt("storeId")
    } else {
        null
    }
    val activeTab = when {
        isDetailRoute -> AppDestination.Consumables
        isStoreManageRoute -> AppDestination.Settings
        isStoreDetailRoute -> AppDestination.Settings
        else -> AppDestination.entries[pagerState.currentPage]
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val navigateToTab: (AppDestination) -> Unit = { destination ->
        if (isSubScreen) {
            navController.popBackStack(MAIN_TABS_ROUTE, inclusive = false)
        }
        coroutineScope.launch {
            pagerState.animateScrollToPage(destination.ordinal)
        }
    }

    BackHandler(enabled = !isSubScreen && pagerState.currentPage != 0) {
        coroutineScope.launch {
            pagerState.animateScrollToPage(0)
        }
    }

    KaimonoTheme(fontSizePreset = uiState.fontSizePreset) {
        Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    val titleText = when {
                        isDetailRoute -> {
                            uiState.selectedItemDetail
                                ?.takeIf { it.item.id == activeDetailItemId }
                                ?.item
                                ?.name ?: "消耗品詳細"
                        }
                        isStoreManageRoute -> "店舗・店の種類を管理"
                        isStoreDetailRoute -> {
                            uiState.stores.find { it.id == activeStoreDetailId }?.name ?: "店舗の購入履歴"
                        }
                        else -> activeTab.label
                    }
                    Text(text = titleText)
                },
                navigationIcon = {
                    if (isSubScreen) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "戻る",
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.isConfigured && (activeTab != AppDestination.Settings || isStoreManageRoute || isStoreDetailRoute)) {
                        val busy = uiState.isLoading || uiState.isLoadingDetail || uiState.isLoadingStorePurchases
                        IconButton(
                            onClick = {
                                viewModel.refreshAll()
                                if (activeDetailItemId != null) {
                                    viewModel.loadItemDetail(activeDetailItemId)
                                }
                                if (activeStoreDetailId != null) {
                                    viewModel.loadStorePurchases(activeStoreDetailId)
                                }
                            },
                            enabled = !busy,
                        ) {
                            if (busy) {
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
            if (!isSubScreen) {
                NavigationBar {
                    AppDestination.entries.forEachIndexed { index, destination ->
                        val selected = pagerState.currentPage == index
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
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MAIN_TABS_ROUTE,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(MAIN_TABS_ROUTE) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (AppDestination.entries[page]) {
                        AppDestination.Shopping -> {
                            ShoppingScreen(
                                isConfigured = uiState.isConfigured,
                                isFromCache = uiState.isFromCache,
                                errorMessage = uiState.errorMessage,
                                shoppingItems = uiState.shoppingItems,
                                showChecked = uiState.showCheckedShopping,
                                consumables = uiState.items,
                                stores = uiState.stores,
                                storeTags = uiState.storeTags,
                                selectedStoreFilter = uiState.shoppingStoreFilter,
                                onOpenSettings = { navigateToTab(AppDestination.Settings) },
                                onRetry = { viewModel.refreshAll() },
                                onToggleShowChecked = { viewModel.toggleShowChecked() },
                                onSelectStoreFilter = viewModel::setShoppingStoreFilter,
                                onOpenStoreDetail = { storeId ->
                                    navController.navigate("stores/$storeId")
                                },
                                onToggleItemChecked = { viewModel.toggleShoppingChecked(it) },
                                onAddItem = viewModel::addShoppingItem,
                                onDeleteItem = viewModel::deleteShoppingItem,
                                onClearChecked = viewModel::clearCheckedShopping,
                                onCheckoutChecked = viewModel::checkoutCheckedItems,
                            )
                        }
                        AppDestination.Consumables -> {
                            ConsumablesScreen(
                                isConfigured = uiState.isConfigured,
                                isFromCache = uiState.isFromCache,
                                errorMessage = uiState.errorMessage,
                                items = uiState.items,
                                selectedStatusFilter = uiState.selectedStatusFilter,
                                selectedStoreFilter = uiState.itemsStoreFilter,
                                stores = uiState.stores,
                                storeTags = uiState.storeTags,
                                onOpenSettings = { navigateToTab(AppDestination.Settings) },
                                onRetry = { viewModel.refreshAll() },
                                onSelectStatusFilter = viewModel::setStatusFilter,
                                onSelectStoreFilter = viewModel::setItemsStoreFilter,
                                onOpenStoreDetail = { storeId ->
                                    navController.navigate("stores/$storeId")
                                },
                                onOpenDetail = { itemId ->
                                    navController.navigate("consumables/$itemId")
                                },
                                onCreateItem = viewModel::createItem,
                                onUpdateStock = viewModel::updateItemStock,
                                onAddToShopping = viewModel::addConsumableToShopping,
                                onRecordPurchase = viewModel::recordPurchase,
                                onDeleteItem = viewModel::deleteItem,
                            )
                        }
                        AppDestination.History -> {
                            HistoryScreen(
                                isConfigured = uiState.isConfigured,
                                isFromCache = uiState.isFromCache,
                                errorMessage = uiState.errorMessage,
                                purchases = uiState.purchases,
                                selectedStoreFilter = uiState.selectedStoreFilter,
                                consumables = uiState.items,
                                stores = uiState.stores,
                                onOpenSettings = { navigateToTab(AppDestination.Settings) },
                                onRetry = { viewModel.refreshAll() },
                                onSelectStoreFilter = viewModel::setStoreFilter,
                                onRecordPurchase = viewModel::recordPurchase,
                                onDeletePurchase = viewModel::deletePurchase,
                            )
                        }
                        AppDestination.Settings -> {
                            SettingsScreen(
                                serverUrl = uiState.serverUrl,
                                apiToken = uiState.apiToken,
                                fontSizePreset = uiState.fontSizePreset,
                                isConfigured = uiState.isConfigured,
                                storeCount = uiState.stores.size,
                                tagCount = uiState.storeTags.size,
                                isTestingConnection = uiState.isTestingConnection,
                                connectionTestResult = uiState.connectionTestResult,
                                onSelectFontSizePreset = viewModel::setFontSizePreset,
                                onTestConnection = viewModel::testConnection,
                                onSave = viewModel::saveSettings,
                                onOpenStoreManagement = {
                                    navController.navigate(STORE_MANAGEMENT_ROUTE)
                                },
                            )
                        }
                    }
                }
            }
            composable(
                route = DETAIL_ROUTE,
                arguments = listOf(navArgument("itemId") { type = NavType.IntType }),
            ) { backStackEntry ->
                val itemId = backStackEntry.arguments?.getInt("itemId") ?: return@composable
                ConsumableDetailScreen(
                    itemId = itemId,
                    detail = uiState.selectedItemDetail?.takeIf { it.item.id == itemId },
                    isLoading = uiState.isLoadingDetail,
                    isFromCache = uiState.detailIsFromCache,
                    errorMessage = uiState.detailErrorMessage,
                    allConsumables = uiState.items,
                    stores = uiState.stores,
                    storeTags = uiState.storeTags,
                    onLoadDetail = viewModel::loadItemDetail,
                    onEditItem = viewModel::updateItem,
                    onStartUsing = viewModel::startUsingItem,
                    onFinishUsing = viewModel::finishUsingItem,
                    onCreateConsumptionLog = viewModel::createConsumptionLog,
                    onDeleteConsumptionLog = viewModel::deleteConsumptionLog,
                    onRecordPurchase = viewModel::recordPurchase,
                    onDeletePurchase = viewModel::deletePurchase,
                    onAddToShopping = viewModel::addConsumableToShopping,
                    onDeleteItem = { deletedId ->
                        viewModel.deleteItem(deletedId)
                        navController.popBackStack()
                    },
                )
            }
            composable(STORE_MANAGEMENT_ROUTE) {
                StoreManagementScreen(
                    stores = uiState.stores,
                    storeTags = uiState.storeTags,
                    onOpenStoreDetail = { storeId ->
                        navController.navigate("stores/$storeId")
                    },
                    onCreateTag = viewModel::createStoreTag,
                    onDeleteTag = viewModel::deleteStoreTag,
                    onCreateStore = viewModel::createStore,
                    onUpdateStore = viewModel::updateStore,
                    onDeleteStore = viewModel::deleteStore,
                )
            }
            composable(
                route = STORE_DETAIL_ROUTE,
                arguments = listOf(navArgument("storeId") { type = NavType.IntType }),
            ) { backStackEntry ->
                val storeId = backStackEntry.arguments?.getInt("storeId") ?: return@composable
                StoreDetailScreen(
                    storeId = storeId,
                    store = uiState.stores.find { it.id == storeId },
                    purchases = if (uiState.selectedStorePurchasesStoreId == storeId) {
                        uiState.selectedStorePurchases
                    } else {
                        emptyList()
                    },
                    isLoading = uiState.isLoadingStorePurchases,
                    isFromCache = uiState.storePurchasesIsFromCache,
                    errorMessage = uiState.storePurchasesErrorMessage,
                    consumables = uiState.items,
                    stores = uiState.stores,
                    onLoadPurchases = viewModel::loadStorePurchases,
                    onOpenItemDetail = { itemId ->
                        navController.navigate("consumables/$itemId")
                    },
                    onRecordPurchase = viewModel::recordPurchase,
                    onDeletePurchase = viewModel::deletePurchase,
                )
            }
        }
    }
    }
}
