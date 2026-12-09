package org.tirasweel.kaimonologger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Store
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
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
private const val STORE_DETAIL_ROUTE = "stores/{storeId}"
private const val SETTINGS_ROUTE = "settings"

enum class AppDestination(
    val route: String,
    val label: String,
) {
    Shopping("shopping", "買い物"),
    Consumables("consumables", "消耗品"),
    Stores("stores", "店舗"),
    History("history", "履歴"),
}

private fun AppDestination.icon(): ImageVector = when (this) {
    AppDestination.Shopping -> Icons.Default.ShoppingCart
    AppDestination.Consumables -> Icons.Default.Inventory2
    AppDestination.Stores -> Icons.Default.Store
    AppDestination.History -> Icons.Default.History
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
    val isStoreDetailRoute = currentDestination?.route == STORE_DETAIL_ROUTE
    val isSettingsRoute = currentDestination?.route == SETTINGS_ROUTE
    val isSubScreen = isDetailRoute || isStoreDetailRoute || isSettingsRoute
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
    val activeDetail = uiState.selectedItemDetail?.takeIf { it.item.id == activeDetailItemId }
    var showDetailEditDialog by remember(activeDetailItemId) { mutableStateOf(false) }
    var showDetailDeleteConfirm by remember(activeDetailItemId) { mutableStateOf(false) }
    val activeTab = when {
        isDetailRoute -> AppDestination.Consumables
        isStoreDetailRoute -> AppDestination.Stores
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

    val openSettings: () -> Unit = {
        navController.navigate(SETTINGS_ROUTE) {
            launchSingleTop = true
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
                        isDetailRoute -> activeDetail?.item?.name ?: "消耗品詳細"
                        isStoreDetailRoute -> {
                            uiState.stores.find { it.id == activeStoreDetailId }?.name ?: "店舗の購入履歴"
                        }
                        isSettingsRoute -> "設定"
                        else -> activeTab.label
                    }
                    Text(
                        text = titleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                    if (isDetailRoute && activeDetail != null) {
                        IconButton(onClick = { showDetailEditDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "消耗品を編集",
                            )
                        }
                        IconButton(onClick = { showDetailDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "消耗品を削除",
                            )
                        }
                    }
                    if (uiState.isConfigured && !isSettingsRoute) {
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
                    if (!isSubScreen) {
                        IconButton(onClick = openSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "設定",
                            )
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
                                sortOrder = uiState.shoppingSortOrder,
                                onOpenSettings = openSettings,
                                onRetry = { viewModel.refreshAll() },
                                onToggleShowChecked = { viewModel.toggleShowChecked() },
                                onSelectStoreFilter = viewModel::setShoppingStoreFilter,
                                onSelectSortOrder = viewModel::setShoppingSortOrder,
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
                                sortOrder = uiState.consumableSortOrder,
                                stores = uiState.stores,
                                storeTags = uiState.storeTags,
                                onOpenSettings = openSettings,
                                onRetry = { viewModel.refreshAll() },
                                onSelectStatusFilter = viewModel::setStatusFilter,
                                onSelectStoreFilter = viewModel::setItemsStoreFilter,
                                onSelectSortOrder = viewModel::setConsumableSortOrder,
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
                        AppDestination.Stores -> {
                            StoreManagementScreen(
                                isConfigured = uiState.isConfigured,
                                isFromCache = uiState.isFromCache,
                                errorMessage = uiState.errorMessage,
                                stores = uiState.stores,
                                storeTags = uiState.storeTags,
                                sortOrder = uiState.storeSortOrder,
                                onOpenSettings = openSettings,
                                onRetry = { viewModel.refreshAll() },
                                onOpenStoreDetail = { storeId ->
                                    navController.navigate("stores/$storeId")
                                },
                                onSelectSortOrder = viewModel::setStoreSortOrder,
                                onCreateTag = viewModel::createStoreTag,
                                onDeleteTag = viewModel::deleteStoreTag,
                                onCreateStore = viewModel::createStore,
                                onUpdateStore = viewModel::updateStore,
                                onDeleteStore = viewModel::deleteStore,
                            )
                        }
                        AppDestination.History -> {
                            HistoryScreen(
                                isConfigured = uiState.isConfigured,
                                isFromCache = uiState.isFromCache,
                                errorMessage = uiState.errorMessage,
                                purchases = uiState.purchases,
                                selectedStoreFilter = uiState.selectedStoreFilter,
                                sortOrder = uiState.historySortOrder,
                                consumables = uiState.items,
                                stores = uiState.stores,
                                onOpenSettings = openSettings,
                                onRetry = { viewModel.refreshAll() },
                                onSelectStoreFilter = viewModel::setStoreFilter,
                                onSelectSortOrder = viewModel::setHistorySortOrder,
                                onRecordPurchase = viewModel::recordPurchase,
                                onDeletePurchase = viewModel::deletePurchase,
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
                    showEditDialog = showDetailEditDialog,
                    onDismissEditDialog = { showDetailEditDialog = false },
                    showDeleteConfirm = showDetailDeleteConfirm,
                    onDismissDeleteConfirm = { showDetailDeleteConfirm = false },
                )
            }
            composable(SETTINGS_ROUTE) {
                SettingsScreen(
                    serverUrl = uiState.serverUrl,
                    apiToken = uiState.apiToken,
                    fontSizePreset = uiState.fontSizePreset,
                    isTestingConnection = uiState.isTestingConnection,
                    connectionTestResult = uiState.connectionTestResult,
                    onSelectFontSizePreset = viewModel::setFontSizePreset,
                    onTestConnection = viewModel::testConnection,
                    onSave = viewModel::saveSettings,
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
                    historySortOrder = uiState.historySortOrder,
                    summarySortOrder = uiState.storeSummarySortOrder,
                    onSelectHistorySortOrder = viewModel::setHistorySortOrder,
                    onSelectSummarySortOrder = viewModel::setStoreSummarySortOrder,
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
