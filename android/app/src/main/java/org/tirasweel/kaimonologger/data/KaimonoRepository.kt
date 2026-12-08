package org.tirasweel.kaimonologger.data

import org.tirasweel.kaimonologger.data.model.ClearCheckedResponse
import org.tirasweel.kaimonologger.data.model.ConsumptionLogCreateRequest
import org.tirasweel.kaimonologger.data.model.ConsumptionLogDto
import org.tirasweel.kaimonologger.data.model.FinishUsingRequest
import org.tirasweel.kaimonologger.data.model.ItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ItemDetailDto
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ItemStockUpdateRequest
import org.tirasweel.kaimonologger.data.model.ItemUpdateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseCreateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseDto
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

data class CachedResult<T>(
    val data: T,
    val isFromCache: Boolean,
    val errorMessage: String? = null,
)

data class ConnectionTestResult(
    val ok: Boolean,
    val message: String,
)

class KaimonoRepository(
    private val api: KaimonoApi,
    private val cache: LocalCacheStore,
) {
    suspend fun testConnection(config: ServerConfig): ConnectionTestResult {
        val normalized = ServerConfig(
            baseUrl = normalizeBaseUrl(config.baseUrl),
            apiToken = config.apiToken.trim(),
        )
        return try {
            val health = api.checkHealth(normalized)
            val stores = api.listStores(normalized)
            ConnectionTestResult(
                ok = true,
                message = "接続成功 (${health.status}) / 登録店舗: ${stores.size}件",
            )
        } catch (e: ApiException) {
            ConnectionTestResult(
                ok = false,
                message = e.message ?: "接続に失敗しました",
            )
        } catch (e: Exception) {
            ConnectionTestResult(
                ok = false,
                message = e.message ?: "予期しないエラーが発生しました",
            )
        }
    }

    suspend fun fetchShopping(config: ServerConfig): CachedResult<List<ShoppingItemDto>> =
        fetchWithCache(
            remote = { api.listShopping(config, includeChecked = true) },
            saveCache = cache::saveShopping,
            loadCache = cache::loadShopping,
        )

    suspend fun fetchItems(config: ServerConfig): CachedResult<List<ItemDto>> =
        fetchWithCache(
            remote = { api.listItems(config, status = null) },
            saveCache = cache::saveItems,
            loadCache = cache::loadItems,
        )

    suspend fun fetchItemDetail(config: ServerConfig, itemId: Int): CachedResult<ItemDetailDto?> {
        return try {
            val detail = api.getItemDetail(config, itemId)
            cache.saveItemDetail(detail)
            CachedResult(data = detail, isFromCache = false, errorMessage = null)
        } catch (e: Exception) {
            val cached = cache.loadItemDetail(itemId)
            if (cached != null) {
                return CachedResult(
                    data = cached,
                    isFromCache = true,
                    errorMessage = e.message ?: "オフラインのためキャッシュを表示しています",
                )
            }
            val fallbackItem = cache.loadItems()?.find { it.id == itemId }
            if (fallbackItem != null) {
                val fallbackPurchases = cache.loadPurchases().orEmpty().filter { it.itemId == itemId }
                return CachedResult(
                    data = ItemDetailDto(item = fallbackItem, purchases = fallbackPurchases),
                    isFromCache = true,
                    errorMessage = e.message ?: "オフラインのためキャッシュを表示しています",
                )
            }
            CachedResult(
                data = null,
                isFromCache = false,
                errorMessage = e.message ?: "詳細の取得に失敗しました",
            )
        }
    }

    suspend fun fetchPurchases(config: ServerConfig): CachedResult<List<PurchaseDto>> =
        fetchWithCache(
            remote = { api.listPurchases(config, limit = 100) },
            saveCache = cache::savePurchases,
            loadCache = cache::loadPurchases,
        )

    suspend fun fetchPurchasesByStore(config: ServerConfig, storeId: Int): CachedResult<List<PurchaseDto>> =
        fetchWithCache(
            remote = { api.listPurchases(config, limit = 200, storeId = storeId) },
            saveCache = { purchases -> cache.saveStorePurchases(storeId, purchases) },
            loadCache = {
                cache.loadStorePurchases(storeId)
                    ?: cache.loadPurchases()?.filter { it.storeId == storeId }
            },
        )

    suspend fun fetchStores(config: ServerConfig): CachedResult<List<StoreDto>> =
        fetchWithCache(
            remote = { api.listStores(config) },
            saveCache = cache::saveStores,
            loadCache = cache::loadStores,
        )

    suspend fun fetchStoreTags(config: ServerConfig): CachedResult<List<StoreTagDto>> =
        fetchWithCache(
            remote = { api.listStoreTags(config) },
            saveCache = cache::saveStoreTags,
            loadCache = cache::loadStoreTags,
        )

    suspend fun createStoreTag(config: ServerConfig, req: StoreTagCreateRequest): StoreTagDto =
        api.createStoreTag(config, req)

    suspend fun deleteStoreTag(config: ServerConfig, tagId: Int) =
        api.deleteStoreTag(config, tagId)

    suspend fun createStore(config: ServerConfig, req: StoreCreateRequest): StoreDto =
        api.createStore(config, req)

    suspend fun updateStore(config: ServerConfig, storeId: Int, req: StoreUpdateRequest): StoreDto =
        api.updateStore(config, storeId, req)

    suspend fun deleteStore(config: ServerConfig, storeId: Int) =
        api.deleteStore(config, storeId)

    suspend fun addShoppingItem(
        config: ServerConfig,
        req: ShoppingItemCreateRequest,
    ): ShoppingItemDto = api.addShoppingItem(config, req)

    suspend fun updateShoppingItem(
        config: ServerConfig,
        shoppingId: Int,
        req: ShoppingItemUpdateRequest,
    ): ShoppingItemDto = api.updateShoppingItem(config, shoppingId, req)

    suspend fun deleteShoppingItem(config: ServerConfig, shoppingId: Int) =
        api.deleteShoppingItem(config, shoppingId)

    suspend fun checkoutShopping(
        config: ServerConfig,
        req: ShoppingCheckoutRequest,
    ): List<PurchaseDto> = api.checkoutShopping(config, req)

    suspend fun clearCheckedShopping(config: ServerConfig): ClearCheckedResponse =
        api.clearCheckedShopping(config)

    suspend fun createItem(config: ServerConfig, req: ItemCreateRequest): ItemDto =
        api.createItem(config, req)

    suspend fun updateItem(config: ServerConfig, itemId: Int, req: ItemUpdateRequest): ItemDto =
        api.updateItem(config, itemId, req)

    suspend fun updateItemStock(
        config: ServerConfig,
        itemId: Int,
        req: ItemStockUpdateRequest,
    ): ItemDto = api.updateItemStock(config, itemId, req)

    suspend fun deleteItem(config: ServerConfig, itemId: Int) =
        api.deleteItem(config, itemId)

    suspend fun startUsingItem(
        config: ServerConfig,
        itemId: Int,
        req: StartUsingRequest,
    ): ConsumptionLogDto = api.startUsingItem(config, itemId, req)

    suspend fun finishUsingItem(
        config: ServerConfig,
        itemId: Int,
        req: FinishUsingRequest,
    ): ConsumptionLogDto = api.finishUsingItem(config, itemId, req)

    suspend fun createConsumptionLog(
        config: ServerConfig,
        itemId: Int,
        req: ConsumptionLogCreateRequest,
    ): ConsumptionLogDto = api.createConsumptionLog(config, itemId, req)

    suspend fun deleteConsumptionLog(config: ServerConfig, logId: Int) =
        api.deleteConsumptionLog(config, logId)

    suspend fun createPurchase(config: ServerConfig, req: PurchaseCreateRequest): PurchaseDto =
        api.createPurchase(config, req)

    suspend fun deletePurchase(config: ServerConfig, purchaseId: Int) =
        api.deletePurchase(config, purchaseId)

    private suspend fun <T> fetchWithCache(
        remote: suspend () -> List<T>,
        saveCache: (List<T>) -> Unit,
        loadCache: () -> List<T>?,
    ): CachedResult<List<T>> {
        return try {
            val fresh = remote()
            saveCache(fresh)
            CachedResult(data = fresh, isFromCache = false, errorMessage = null)
        } catch (e: Exception) {
            val cached = loadCache()
            if (cached != null) {
                CachedResult(
                    data = cached,
                    isFromCache = true,
                    errorMessage = e.message ?: "オフラインのためキャッシュを表示しています",
                )
            } else {
                CachedResult(
                    data = emptyList(),
                    isFromCache = false,
                    errorMessage = e.message ?: "データの取得に失敗しました",
                )
            }
        }
    }
}
