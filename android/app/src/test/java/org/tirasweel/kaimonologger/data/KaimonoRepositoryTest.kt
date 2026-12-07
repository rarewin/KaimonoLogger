package org.tirasweel.kaimonologger.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.tirasweel.kaimonologger.data.model.ClearCheckedResponse
import org.tirasweel.kaimonologger.data.model.HealthResponse
import org.tirasweel.kaimonologger.data.model.ItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ItemStockUpdateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseCreateRequest
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemUpdateRequest
import org.tirasweel.kaimonologger.data.model.StoreDto

private class FakeKaimonoApi : KaimonoApi {
    var shouldFailNetwork = false
    var authFailure = false
    var shopping: List<ShoppingItemDto> = emptyList()
    var stores: List<StoreDto> = listOf(
        StoreDto(id = 1, name = "スーパーA", createdAt = "2026-12-01T00:00:00+09:00"),
    )

    override suspend fun checkHealth(config: ServerConfig): HealthResponse {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        return HealthResponse("ok")
    }

    override suspend fun listStores(config: ServerConfig): List<StoreDto> {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        if (authFailure) throw ApiException(401, "認証エラー (401): APIトークンを確認してください")
        return stores
    }

    override suspend fun listItems(config: ServerConfig, status: String?): List<ItemDto> = emptyList()
    override suspend fun createItem(config: ServerConfig, req: ItemCreateRequest): ItemDto = error("unused")
    override suspend fun updateItemStock(config: ServerConfig, itemId: Int, req: ItemStockUpdateRequest): ItemDto = error("unused")
    override suspend fun deleteItem(config: ServerConfig, itemId: Int) = Unit

    override suspend fun listShopping(config: ServerConfig, includeChecked: Boolean): List<ShoppingItemDto> {
        if (shouldFailNetwork) throw ApiException(null, "サーバに接続できません")
        return shopping
    }

    override suspend fun addShoppingItem(config: ServerConfig, req: ShoppingItemCreateRequest): ShoppingItemDto = error("unused")
    override suspend fun updateShoppingItem(config: ServerConfig, shoppingId: Int, req: ShoppingItemUpdateRequest): ShoppingItemDto = error("unused")
    override suspend fun deleteShoppingItem(config: ServerConfig, shoppingId: Int) = Unit
    override suspend fun checkoutShopping(config: ServerConfig, req: ShoppingCheckoutRequest): List<PurchaseDto> = emptyList()
    override suspend fun clearCheckedShopping(config: ServerConfig): ClearCheckedResponse = ClearCheckedResponse(0)
    override suspend fun listPurchases(config: ServerConfig, limit: Int): List<PurchaseDto> = emptyList()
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
}
