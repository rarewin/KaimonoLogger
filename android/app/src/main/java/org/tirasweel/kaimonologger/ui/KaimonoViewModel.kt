package org.tirasweel.kaimonologger.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.tirasweel.kaimonologger.data.ConnectionTestResult
import org.tirasweel.kaimonologger.data.ConsumableSortOrder
import org.tirasweel.kaimonologger.data.FontSizePreset
import org.tirasweel.kaimonologger.data.HistorySortOrder
import org.tirasweel.kaimonologger.data.HttpKaimonoApiClient
import org.tirasweel.kaimonologger.data.KaimonoRepository
import org.tirasweel.kaimonologger.data.LocalCacheStore
import org.tirasweel.kaimonologger.data.ServerConfig
import org.tirasweel.kaimonologger.data.SettingsStore
import org.tirasweel.kaimonologger.data.ShoppingSortOrder
import org.tirasweel.kaimonologger.data.StoreSortOrder
import org.tirasweel.kaimonologger.data.StoreSummarySortOrder
import org.tirasweel.kaimonologger.data.model.ConsumptionLogCreateRequest
import org.tirasweel.kaimonologger.data.model.FinishUsingRequest
import org.tirasweel.kaimonologger.data.model.ItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ItemDetailDto
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ItemStockUpdateRequest
import org.tirasweel.kaimonologger.data.model.ItemUpdateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseCreateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutItemRequest
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemUpdateRequest
import org.tirasweel.kaimonologger.data.model.StartUsingRequest
import org.tirasweel.kaimonologger.data.model.StoreCreateRequest
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagCreateRequest
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import org.tirasweel.kaimonologger.data.model.StoreUpdateRequest
import org.tirasweel.kaimonologger.ui.components.StoreFilter
import java.io.File

data class KaimonoUiState(
    val serverUrl: String = "",
    val apiToken: String = "",
    val fontSizePreset: FontSizePreset = FontSizePreset.Compact,
    val isConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val isFromCache: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val connectionTestResult: ConnectionTestResult? = null,
    val isTestingConnection: Boolean = false,
    val shoppingItems: List<ShoppingItemDto> = emptyList(),
    val showCheckedShopping: Boolean = true,
    val shoppingStoreFilter: StoreFilter = StoreFilter.All,
    val shoppingSortOrder: ShoppingSortOrder = ShoppingSortOrder.PriorityDesc,
    val items: List<ItemDto> = emptyList(),
    val selectedStatusFilter: String? = null,
    val itemsStoreFilter: StoreFilter = StoreFilter.All,
    val consumableSortOrder: ConsumableSortOrder = ConsumableSortOrder.StatusPriority,
    val selectedItemDetail: ItemDetailDto? = null,
    val isLoadingDetail: Boolean = false,
    val detailErrorMessage: String? = null,
    val detailIsFromCache: Boolean = false,
    val selectedStorePurchasesStoreId: Int? = null,
    val selectedStorePurchases: List<PurchaseDto> = emptyList(),
    val isLoadingStorePurchases: Boolean = false,
    val storePurchasesIsFromCache: Boolean = false,
    val storePurchasesErrorMessage: String? = null,
    val storeSummarySortOrder: StoreSummarySortOrder = StoreSummarySortOrder.LastPurchasedDesc,
    val purchases: List<PurchaseDto> = emptyList(),
    val selectedStoreFilter: String? = null,
    val historySortOrder: HistorySortOrder = HistorySortOrder.DateDesc,
    val stores: List<StoreDto> = emptyList(),
    val storeSortOrder: StoreSortOrder = StoreSortOrder.NameAsc,
    val storeTags: List<StoreTagDto> = emptyList(),
)

class KaimonoViewModel(
    private val settingsStore: SettingsStore,
    private val repository: KaimonoRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(KaimonoUiState())
    val uiState: StateFlow<KaimonoUiState> = _uiState.asStateFlow()

    init {
        val config = settingsStore.load()
        val fontSizePreset = settingsStore.loadFontSizePreset()
        _uiState.update {
            it.copy(
                serverUrl = config.baseUrl,
                apiToken = config.apiToken,
                fontSizePreset = fontSizePreset,
                shoppingSortOrder = settingsStore.loadShoppingSortOrder(),
                consumableSortOrder = settingsStore.loadConsumableSortOrder(),
                storeSortOrder = settingsStore.loadStoreSortOrder(),
                historySortOrder = settingsStore.loadHistorySortOrder(),
                storeSummarySortOrder = settingsStore.loadStoreSummarySortOrder(),
                isConfigured = config.isConfigured,
            )
        }
        if (config.isConfigured) {
            refreshAll()
        }
    }

    fun setFontSizePreset(preset: FontSizePreset) {
        settingsStore.saveFontSizePreset(preset)
        _uiState.update { it.copy(fontSizePreset = preset) }
    }

    fun setShoppingSortOrder(order: ShoppingSortOrder) {
        settingsStore.saveShoppingSortOrder(order)
        _uiState.update { it.copy(shoppingSortOrder = order) }
    }

    fun setConsumableSortOrder(order: ConsumableSortOrder) {
        settingsStore.saveConsumableSortOrder(order)
        _uiState.update { it.copy(consumableSortOrder = order) }
    }

    fun setStoreSortOrder(order: StoreSortOrder) {
        settingsStore.saveStoreSortOrder(order)
        _uiState.update { it.copy(storeSortOrder = order) }
    }

    fun setHistorySortOrder(order: HistorySortOrder) {
        settingsStore.saveHistorySortOrder(order)
        _uiState.update { it.copy(historySortOrder = order) }
    }

    fun setStoreSummarySortOrder(order: StoreSummarySortOrder) {
        settingsStore.saveStoreSummarySortOrder(order)
        _uiState.update { it.copy(storeSummarySortOrder = order) }
    }

    private fun currentConfig(): ServerConfig =
        ServerConfig(baseUrl = _uiState.value.serverUrl, apiToken = _uiState.value.apiToken)

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun saveSettings(rawUrl: String, rawToken: String) {
        val saved = settingsStore.save(rawUrl, rawToken)
        _uiState.update {
            it.copy(
                serverUrl = saved.baseUrl,
                apiToken = saved.apiToken,
                isConfigured = saved.isConfigured,
                connectionTestResult = null,
                snackbarMessage = if (saved.isConfigured) "設定を保存しました" else "サーバURLをクリアしました",
            )
        }
        if (saved.isConfigured) {
            refreshAll()
        }
    }

    fun testConnection(rawUrl: String, rawToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionTestResult = null) }
            val result = repository.testConnection(ServerConfig(rawUrl, rawToken))
            _uiState.update {
                it.copy(isTestingConnection = false, connectionTestResult = result)
            }
        }
    }

    fun refreshAll() {
        val config = currentConfig()
        if (!config.isConfigured) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            coroutineScope {
                val s = async { repository.fetchShopping(config) }
                val i = async { repository.fetchItems(config) }
                val p = async { repository.fetchPurchases(config) }
                val st = async { repository.fetchStores(config) }
                val tg = async { repository.fetchStoreTags(config) }
                val shopping = s.await()
                val items = i.await()
                val purchases = p.await()
                val stores = st.await()
                val tags = tg.await()

                val anyCache = shopping.isFromCache ||
                    items.isFromCache ||
                    purchases.isFromCache ||
                    stores.isFromCache ||
                    tags.isFromCache
                val firstError = shopping.errorMessage
                    ?: items.errorMessage
                    ?: purchases.errorMessage
                    ?: stores.errorMessage
                    ?: tags.errorMessage

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isFromCache = anyCache,
                        errorMessage = firstError,
                        shoppingItems = shopping.data,
                        items = items.data,
                        purchases = purchases.data,
                        stores = stores.data,
                        storeTags = tags.data,
                    )
                }
            }
        }
    }

    fun toggleShowChecked() {
        _uiState.update { it.copy(showCheckedShopping = !it.showCheckedShopping) }
    }

    fun setStatusFilter(status: String?) {
        _uiState.update { it.copy(selectedStatusFilter = status) }
    }

    fun setStoreFilter(storeName: String?) {
        _uiState.update { it.copy(selectedStoreFilter = storeName) }
    }

    fun setShoppingStoreFilter(filter: StoreFilter) {
        _uiState.update { it.copy(shoppingStoreFilter = filter) }
    }

    fun setItemsStoreFilter(filter: StoreFilter) {
        _uiState.update { it.copy(itemsStoreFilter = filter) }
    }

    fun createStoreTag(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        runMutation("店の種類「$cleaned」を追加しました") { config ->
            repository.createStoreTag(config, StoreTagCreateRequest(name = cleaned))
        }
    }

    fun deleteStoreTag(tagId: Int) {
        runMutation("店の種類を削除しました") { config ->
            repository.deleteStoreTag(config, tagId)
        }
    }

    fun createStore(name: String, storeTags: List<String>, memo: String) {
        runMutation("店舗を登録しました") { config ->
            repository.createStore(
                config,
                StoreCreateRequest(
                    name = name.trim(),
                    memo = memo.trim(),
                    storeTags = storeTags,
                ),
            )
        }
    }

    fun updateStore(storeId: Int, name: String, storeTags: List<String>, memo: String) {
        runMutation("店舗情報を更新しました") { config ->
            repository.updateStore(
                config,
                storeId,
                StoreUpdateRequest(
                    name = name.trim(),
                    memo = memo.trim(),
                    storeTags = storeTags,
                ),
            )
        }
    }

    fun deleteStore(storeId: Int) {
        if (_uiState.value.selectedStorePurchasesStoreId == storeId) {
            _uiState.update {
                it.copy(
                    selectedStorePurchasesStoreId = null,
                    selectedStorePurchases = emptyList(),
                    storePurchasesErrorMessage = null,
                    storePurchasesIsFromCache = false,
                )
            }
        }
        runMutation("店舗を削除しました") { config ->
            repository.deleteStore(config, storeId)
        }
    }

    fun loadStorePurchases(storeId: Int) {
        val config = currentConfig()
        if (!config.isConfigured) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingStorePurchases = true,
                    storePurchasesErrorMessage = null,
                    selectedStorePurchasesStoreId = storeId,
                    selectedStorePurchases = if (it.selectedStorePurchasesStoreId == storeId) {
                        it.selectedStorePurchases
                    } else {
                        emptyList()
                    },
                )
            }
            val result = repository.fetchPurchasesByStore(config, storeId)
            _uiState.update {
                it.copy(
                    isLoadingStorePurchases = false,
                    selectedStorePurchasesStoreId = storeId,
                    selectedStorePurchases = result.data,
                    storePurchasesIsFromCache = result.isFromCache,
                    storePurchasesErrorMessage = result.errorMessage,
                )
            }
        }
    }

    fun addShoppingItem(
        name: String?,
        itemId: Int?,
        quantity: String,
        targetStoreName: String?,
        priority: Int,
        note: String,
        storeTags: List<String>? = null,
    ) {
        val cleanedStore = targetStoreName?.trim()?.takeIf { it.isNotEmpty() }
        val cleanedName = name?.trim()?.takeIf { it.isNotEmpty() }
        runMutation("買い物リストに追加しました") { config ->
            repository.addShoppingItem(
                config,
                ShoppingItemCreateRequest(
                    itemId = itemId,
                    name = cleanedName,
                    quantity = quantity.trim().ifEmpty { "1" },
                    targetStoreName = cleanedStore,
                    storeTags = storeTags,
                    priority = priority,
                    note = note.trim(),
                ),
            )
        }
    }

    fun toggleShoppingChecked(item: ShoppingItemDto) {
        runMutation(null) { config ->
            repository.updateShoppingItem(
                config,
                item.id,
                ShoppingItemUpdateRequest(isChecked = !item.isChecked),
            )
        }
    }

    fun deleteShoppingItem(shoppingId: Int) {
        runMutation("買い物リストから削除しました") { config ->
            repository.deleteShoppingItem(config, shoppingId)
        }
    }

    fun clearCheckedShopping() {
        runMutation("チェック済み項目を削除しました") { config ->
            repository.clearCheckedShopping(config)
        }
    }

    fun checkoutCheckedItems(
        purchasedAt: String,
        defaultStoreName: String?,
        items: List<ShoppingCheckoutItemRequest>,
    ) {
        val cleanedStore = defaultStoreName?.trim()?.takeIf { it.isNotEmpty() }
        runMutation("${items.size}件を購入ログへ記録しました") { config ->
            repository.checkoutShopping(
                config,
                ShoppingCheckoutRequest(
                    purchasedAt = purchasedAt.trim().takeIf { it.isNotEmpty() },
                    defaultStoreName = cleanedStore,
                    items = items,
                ),
            )
        }
    }

    fun createItem(
        name: String,
        category: String,
        status: String,
        remainingNote: String,
        estimatedRunoutDate: String?,
        typicalCycleDays: Int?,
        defaultStoreName: String?,
        memo: String,
        storeTags: List<String> = emptyList(),
    ) {
        runMutation("消耗品を登録しました") { config ->
            repository.createItem(
                config,
                ItemCreateRequest(
                    name = name.trim(),
                    category = category.trim(),
                    isConsumable = true,
                    status = status,
                    remainingNote = remainingNote.trim(),
                    estimatedRunoutDate = estimatedRunoutDate?.trim()?.takeIf { it.isNotEmpty() },
                    typicalCycleDays = typicalCycleDays,
                    defaultStoreName = defaultStoreName?.trim()?.takeIf { it.isNotEmpty() },
                    storeTags = storeTags,
                    memo = memo.trim(),
                ),
            )
        }
    }

    fun updateItemStock(
        itemId: Int,
        status: String,
        remainingNote: String,
        estimatedRunoutDate: String?,
    ) {
        runMutation("残量・状態を更新しました") { config ->
            repository.updateItemStock(
                config,
                itemId,
                ItemStockUpdateRequest(
                    status = status,
                    remainingNote = remainingNote.trim(),
                    estimatedRunoutDate = estimatedRunoutDate?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }
    }

    fun deleteItem(itemId: Int) {
        if (_uiState.value.selectedItemDetail?.item?.id == itemId) {
            _uiState.update { it.copy(selectedItemDetail = null, detailErrorMessage = null) }
        }
        runMutation("消耗品を削除しました", refreshDetail = false) { config ->
            repository.deleteItem(config, itemId)
        }
    }

    fun loadItemDetail(itemId: Int) {
        val config = currentConfig()
        if (!config.isConfigured) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDetail = true,
                    detailErrorMessage = null,
                    selectedItemDetail = if (it.selectedItemDetail?.item?.id == itemId) {
                        it.selectedItemDetail
                    } else {
                        null
                    },
                )
            }
            val result = repository.fetchItemDetail(config, itemId)
            _uiState.update {
                it.copy(
                    isLoadingDetail = false,
                    selectedItemDetail = result.data,
                    detailIsFromCache = result.isFromCache,
                    detailErrorMessage = result.errorMessage,
                )
            }
        }
    }

    fun updateItem(
        itemId: Int,
        name: String,
        category: String,
        status: String,
        remainingNote: String,
        estimatedRunoutDate: String?,
        typicalCycleDays: Int?,
        defaultStoreName: String?,
        memo: String,
        storeTags: List<String>? = null,
    ) {
        runMutation("消耗品情報を更新しました", detailItemId = itemId) { config ->
            repository.updateItem(
                config,
                itemId,
                ItemUpdateRequest(
                    name = name.trim(),
                    category = category.trim(),
                    status = status,
                    remainingNote = remainingNote.trim(),
                    estimatedRunoutDate = estimatedRunoutDate?.trim()?.takeIf { it.isNotEmpty() },
                    typicalCycleDays = typicalCycleDays,
                    defaultStoreName = defaultStoreName?.trim()?.takeIf { it.isNotEmpty() },
                    storeTags = storeTags,
                    memo = memo.trim(),
                ),
            )
        }
    }

    fun startUsingItem(itemId: Int, startedAt: String, note: String) {
        runMutation("使い始めを記録しました", detailItemId = itemId) { config ->
            repository.startUsingItem(
                config,
                itemId,
                StartUsingRequest(
                    startedAt = startedAt.trim().takeIf { it.isNotEmpty() },
                    note = note.trim(),
                    updateItemStatus = true,
                ),
            )
        }
    }

    fun finishUsingItem(
        itemId: Int,
        finishedAt: String,
        note: String,
        statusAfter: String,
    ) {
        runMutation("使い切りを記録しました", detailItemId = itemId) { config ->
            repository.finishUsingItem(
                config,
                itemId,
                FinishUsingRequest(
                    finishedAt = finishedAt.trim().takeIf { it.isNotEmpty() },
                    note = note.trim(),
                    statusAfter = statusAfter,
                ),
            )
        }
    }

    fun createConsumptionLog(
        itemId: Int,
        startedAt: String?,
        finishedAt: String?,
        note: String,
    ) {
        runMutation("使用履歴を追加しました", detailItemId = itemId) { config ->
            repository.createConsumptionLog(
                config,
                itemId,
                ConsumptionLogCreateRequest(
                    startedAt = startedAt?.trim()?.takeIf { it.isNotEmpty() },
                    finishedAt = finishedAt?.trim()?.takeIf { it.isNotEmpty() },
                    note = note.trim(),
                ),
            )
        }
    }

    fun deleteConsumptionLog(itemId: Int, logId: Int) {
        runMutation("使用履歴を削除しました", detailItemId = itemId) { config ->
            repository.deleteConsumptionLog(config, logId)
        }
    }

    fun addConsumableToShopping(item: ItemDto) {
        addShoppingItem(
            name = item.name,
            itemId = item.id,
            quantity = "1",
            targetStoreName = item.defaultStoreName,
            priority = if (item.status == "out_of_stock") 1 else 0,
            note = item.remainingNote,
            storeTags = item.storeTags,
        )
    }

    fun recordPurchase(
        itemId: Int?,
        itemName: String?,
        purchasedAt: String,
        price: Int?,
        quantity: String,
        storeName: String?,
        note: String,
        restockItem: Boolean,
    ) {
        runMutation("購入ログを記録しました") { config ->
            repository.createPurchase(
                config,
                PurchaseCreateRequest(
                    itemId = itemId,
                    itemName = itemName?.trim()?.takeIf { it.isNotEmpty() },
                    purchasedAt = purchasedAt.trim().takeIf { it.isNotEmpty() },
                    price = price,
                    quantity = quantity.trim().ifEmpty { "1" },
                    storeName = storeName?.trim()?.takeIf { it.isNotEmpty() },
                    note = note.trim(),
                    restockItem = restockItem,
                ),
            )
        }
    }

    fun deletePurchase(purchaseId: Int) {
        runMutation("購入ログを削除しました") { config ->
            repository.deletePurchase(config, purchaseId)
        }
    }

    private fun runMutation(
        successMessage: String?,
        detailItemId: Int? = null,
        refreshDetail: Boolean = true,
        action: suspend (ServerConfig) -> Unit,
    ) {
        val config = currentConfig()
        if (!config.isConfigured) {
            _uiState.update { it.copy(snackbarMessage = "先に設定画面でサーバURLを設定してください") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                action(config)
                if (successMessage != null) {
                    _uiState.update { it.copy(snackbarMessage = successMessage) }
                }
                refreshAll()
                val targetDetailId = detailItemId ?: _uiState.value.selectedItemDetail?.item?.id
                if (refreshDetail && targetDetailId != null) {
                    loadItemDetail(targetDetailId)
                }
                val targetStoreId = _uiState.value.selectedStorePurchasesStoreId
                if (targetStoreId != null) {
                    loadStorePurchases(targetStoreId)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        snackbarMessage = e.message ?: "操作に失敗しました",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val settingsStore = SettingsStore(appContext)
                    val cacheStore = LocalCacheStore(File(appContext.filesDir, "api_cache"))
                    val repository = KaimonoRepository(HttpKaimonoApiClient(), cacheStore)
                    return KaimonoViewModel(settingsStore, repository) as T
                }
            }
    }
}
