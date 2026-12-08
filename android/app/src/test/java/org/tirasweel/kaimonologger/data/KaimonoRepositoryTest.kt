package org.tirasweel.kaimonologger.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.tirasweel.kaimonologger.data.model.ClearCheckedResponse
import org.tirasweel.kaimonologger.data.model.ConsumptionLogCreateRequest
import org.tirasweel.kaimonologger.data.model.ConsumptionLogDto
import org.tirasweel.kaimonologger.data.model.FinishUsingRequest
import org.tirasweel.kaimonologger.data.model.HealthResponse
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

private class FakeKaimonoApi : KaimonoApi {
    var shouldFailNetwork = false
    var authFailure = false
    var shopping: List<ShoppingItemDto> = emptyList()
    var itemDetail: ItemDetailDto? = null
    var purchases: List<PurchaseDto> = emptyList()
    var purchasesByStore: Map<Int, List<PurchaseDto>> = emptyMap()
    var lastPurchasesStoreId: Int? = null
    var lastPurchasesLimit: Int? = null
    var stores: List<StoreDto> = listOf(
        StoreDto(id = 1, name = "スーパーA", createdAt = "2026-12-01T00:00:00+09:00"),
    )

    override suspend fun checkHealth(config: ServerConfig): HealthResponse {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        return HealthResponse("ok")
    }

    override suspend fun listStoreTags(config: ServerConfig): List<StoreTagDto> = emptyList()
    override suspend fun createStoreTag(config: ServerConfig, req: StoreTagCreateRequest): StoreTagDto = error("unused")
    override suspend fun deleteStoreTag(config: ServerConfig, tagId: Int) = Unit

    override suspend fun listStores(config: ServerConfig): List<StoreDto> {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        if (authFailure) throw ApiException(401, "認証エラー (401): APIトークンを確認してください")
        return stores
    }

    override suspend fun createStore(config: ServerConfig, req: StoreCreateRequest): StoreDto = error("unused")
    override suspend fun updateStore(config: ServerConfig, storeId: Int, req: StoreUpdateRequest): StoreDto = error("unused")
    override suspend fun deleteStore(config: ServerConfig, storeId: Int) = Unit

    override suspend fun listItems(config: ServerConfig, status: String?): List<ItemDto> = emptyList()
    override suspend fun getItemDetail(config: ServerConfig, itemId: Int): ItemDetailDto {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        return itemDetail ?: error("unused")
    }

    override suspend fun createItem(config: ServerConfig, req: ItemCreateRequest): ItemDto = error("unused")
    override suspend fun updateItem(config: ServerConfig, itemId: Int, req: ItemUpdateRequest): ItemDto = error("unused")
    override suspend fun updateItemStock(config: ServerConfig, itemId: Int, req: ItemStockUpdateRequest): ItemDto = error("unused")
    override suspend fun deleteItem(config: ServerConfig, itemId: Int) = Unit
    override suspend fun startUsingItem(config: ServerConfig, itemId: Int, req: StartUsingRequest): ConsumptionLogDto = error("unused")
    override suspend fun finishUsingItem(config: ServerConfig, itemId: Int, req: FinishUsingRequest): ConsumptionLogDto = error("unused")
    override suspend fun createConsumptionLog(config: ServerConfig, itemId: Int, req: ConsumptionLogCreateRequest): ConsumptionLogDto = error("unused")
    override suspend fun deleteConsumptionLog(config: ServerConfig, logId: Int) = Unit

    override suspend fun listShopping(config: ServerConfig, includeChecked: Boolean): List<ShoppingItemDto> {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        return shopping
    }

    override suspend fun addShoppingItem(config: ServerConfig, req: ShoppingItemCreateRequest): ShoppingItemDto = error("unused")
    override suspend fun updateShoppingItem(config: ServerConfig, shoppingId: Int, req: ShoppingItemUpdateRequest): ShoppingItemDto = error("unused")
    override suspend fun deleteShoppingItem(config: ServerConfig, shoppingId: Int) = Unit
    override suspend fun checkoutShopping(config: ServerConfig, req: ShoppingCheckoutRequest): List<PurchaseDto> = emptyList()
    override suspend fun clearCheckedShopping(config: ServerConfig): ClearCheckedResponse = ClearCheckedResponse(0)
    override suspend fun listPurchases(
        config: ServerConfig,
        limit: Int,
        storeId: Int?,
    ): List<PurchaseDto> {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        lastPurchasesLimit = limit
        lastPurchasesStoreId = storeId
        return if (storeId != null) {
            purchasesByStore[storeId].orEmpty()
        } else {
            purchases
        }
    }
    override suspend fun createPurchase(config: ServerConfig, req: PurchaseCreateRequest): PurchaseDto = error("unused")
    override suspend fun deletePurchase(config: ServerConfig, purchaseId: Int) = Unit
}

class KaimonoRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val config = ServerConfig(baseUrl = "http://100.64.0.10:8000", apiToken = "token")

    @Test
    fun normalizeBaseUrlHandlesSchemeAndTrailingSlashes() {
        assertEquals("", normalizeBaseUrl("   "))
        assertEquals("http://100.64.0.10:8000", normalizeBaseUrl("100.64.0.10:8000/"))
        assertEquals("https://example.com", normalizeBaseUrl(" https://example.com/// "))
    }

    @Test
    fun fetchShoppingCachesOnlineResultAndFallsBackWhenOffline() = runTest {
        val api = FakeKaimonoApi().apply {
            shopping = listOf(
                ShoppingItemDto(
                    id = 10,
                    name = "牛乳",
                    quantity = "2本",
                    createdAt = "2026-12-07T09:00:00+09:00",
                ),
            )
        }
        val repo = KaimonoRepository(api, LocalCacheStore(tempFolder.newFolder("cache")))

        val online = repo.fetchShopping(config)
        assertFalse(online.isFromCache)
        assertEquals(1, online.data.size)
        assertEquals("牛乳", online.data.first().name)

        api.shouldFailNetwork = true
        val offline = repo.fetchShopping(config)
        assertTrue(offline.isFromCache)
        assertEquals(1, offline.data.size)
        assertEquals("牛乳", offline.data.first().name)
        assertTrue(offline.errorMessage?.contains("接続できません") == true)
    }

    @Test
    fun testConnectionReportsSuccessAuthFailureAndNetworkFailure() = runTest {
        val api = FakeKaimonoApi()
        val repo = KaimonoRepository(api, LocalCacheStore(tempFolder.newFolder("cache2")))

        val ok = repo.testConnection(config)
        assertTrue(ok.ok)
        assertTrue(ok.message.contains("1件"))

        api.authFailure = true
        val authErr = repo.testConnection(config)
        assertFalse(authErr.ok)
        assertTrue(authErr.message.contains("401"))

        api.authFailure = false
        api.shouldFailNetwork = true
        val netErr = repo.testConnection(config)
        assertFalse(netErr.ok)
        assertTrue(netErr.message.contains("接続できません"))
    }

    @Test
    fun fetchItemDetailCachesResultAndFallsBackOffline() = runTest {
        val sampleDetail = ItemDetailDto(
            item = ItemDto(
                id = 7,
                name = "歯磨き粉",
                createdAt = "2026-12-01T00:00:00+09:00",
                updatedAt = "2026-12-01T00:00:00+09:00",
            ),
        )
        val api = FakeKaimonoApi().apply { itemDetail = sampleDetail }
        val repo = KaimonoRepository(api, LocalCacheStore(tempFolder.newFolder("cache3")))

        val online = repo.fetchItemDetail(config, 7)
        assertFalse(online.isFromCache)
        assertEquals("歯磨き粉", online.data?.item?.name)

        api.shouldFailNetwork = true
        val offline = repo.fetchItemDetail(config, 7)
        assertTrue(offline.isFromCache)
        assertEquals("歯磨き粉", offline.data?.item?.name)
    }

    @Test
    fun fetchPurchasesByStoreUsesStoreFilterCachesAndFallsBackOffline() = runTest {
        val storePurchase = PurchaseDto(
            id = 101,
            itemId = 5,
            itemName = "台所用洗剤",
            purchasedAt = "2026-12-08",
            price = 298,
            quantity = "1",
            storeId = 1,
            storeName = "スーパーA",
            createdAt = "2026-12-08T10:00:00+09:00",
        )
        val api = FakeKaimonoApi().apply {
            purchasesByStore = mapOf(1 to listOf(storePurchase))
        }
        val repo = KaimonoRepository(api, LocalCacheStore(tempFolder.newFolder("cache4")))

        val online = repo.fetchPurchasesByStore(config, 1)
        assertFalse(online.isFromCache)
        assertEquals(1, api.lastPurchasesStoreId)
        assertEquals(200, api.lastPurchasesLimit)
        assertEquals(listOf(storePurchase), online.data)

        api.shouldFailNetwork = true
        val offline = repo.fetchPurchasesByStore(config, 1)
        assertTrue(offline.isFromCache)
        assertEquals(listOf(storePurchase), offline.data)
    }
}
