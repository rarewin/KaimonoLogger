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
import org.tirasweel.kaimonologger.data.HttpKaimonoApiClient
import org.tirasweel.kaimonologger.data.KaimonoRepository
import org.tirasweel.kaimonologger.data.LocalCacheStore
import org.tirasweel.kaimonologger.data.ServerConfig
import org.tirasweel.kaimonologger.data.SettingsStore
import org.tirasweel.kaimonologger.data.model.ItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ItemStockUpdateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseCreateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutItemRequest
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemUpdateRequest
import org.tirasweel.kaimonologger.data.model.StoreDto
import java.io.File

data class KaimonoUiState(
    val serverUrl: String = "",
    val apiToken: String = "",
    val isConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val isFromCache: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val connectionTestResult: ConnectionTestResult? = null,
    val isTestingConnection: Boolean = false,
    val shoppingItems: List<ShoppingItemDto> = emptyList(),
    val showCheckedShopping: Boolean = true,
    val items: List<ItemDto> = emptyList(),
    val selectedStatusFilter: String? = null,
    val purchases: List<PurchaseDto> = emptyList(),
    val selectedStoreFilter: String? = null,
    val stores: List<StoreDto> = emptyList(),
)

class KaimonoViewModel(
    private val settingsStore: SettingsStore,
    private val repository: KaimonoRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(KaimonoUiState())
    val uiState: StateFlow<KaimonoUiState> = _uiState.asStateFlow()

    init {
        val config = settingsStore.load()
        _uiState.update {
            it.copy(
                serverUrl = config.baseUrl,
                apiToken = config.apiToken,
                isConfigured = config.isConfigured,
            )
        }
        if (config.isConfigured) {
            refreshAll()
        }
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
            val (shopping, items, purchases, stores) = coroutineScope {
                val s = async { repository.fetchShopping(config) }
                val i = async { repository.fetchItems(config) }
                val p = async { repository.fetchPurchases(config) }
                val st = async { repository.fetchStores(config) }
                Quadruple(s.await(), i.await(), p.await(), st.await())
            }

            val anyCache = shopping.isFromCache || items.isFromCache || purchases.isFromCache || stores.isFromCache
            val firstError = shopping.errorMessage ?: items.errorMessage ?: purchases.errorMessage ?: stores.errorMessage

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isFromCache = anyCache,
                    errorMessage = firstError,
                    shoppingItems = shopping.data,
                    items = items.data,
                    purchases = purchases.data,
                    stores = stores.data,
                )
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

    fun addShoppingItem(
        name: String?,
        itemId: Int?,
        quantity: String,
        targetStoreName: String?,
        priority: Int,
        note: String,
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
        runMutation("消耗品を削除しました") { config ->
            repository.deleteItem(config, itemId)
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

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
