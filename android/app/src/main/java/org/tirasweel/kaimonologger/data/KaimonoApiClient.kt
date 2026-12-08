package org.tirasweel.kaimonologger.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.tirasweel.kaimonologger.data.model.ApiErrorResponse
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
import org.tirasweel.kaimonologger.data.model.KaimonoJson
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
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(
    val statusCode: Int?,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

interface KaimonoApi {
    suspend fun checkHealth(config: ServerConfig): HealthResponse
    suspend fun listStoreTags(config: ServerConfig): List<StoreTagDto>
    suspend fun createStoreTag(config: ServerConfig, req: StoreTagCreateRequest): StoreTagDto
    suspend fun deleteStoreTag(config: ServerConfig, tagId: Int)
    suspend fun listStores(config: ServerConfig): List<StoreDto>
    suspend fun createStore(config: ServerConfig, req: StoreCreateRequest): StoreDto
    suspend fun updateStore(config: ServerConfig, storeId: Int, req: StoreUpdateRequest): StoreDto
    suspend fun deleteStore(config: ServerConfig, storeId: Int)
    suspend fun listItems(config: ServerConfig, status: String? = null): List<ItemDto>
    suspend fun getItemDetail(config: ServerConfig, itemId: Int): ItemDetailDto
    suspend fun createItem(config: ServerConfig, req: ItemCreateRequest): ItemDto
    suspend fun updateItem(config: ServerConfig, itemId: Int, req: ItemUpdateRequest): ItemDto
    suspend fun updateItemStock(config: ServerConfig, itemId: Int, req: ItemStockUpdateRequest): ItemDto
    suspend fun deleteItem(config: ServerConfig, itemId: Int)
    suspend fun startUsingItem(config: ServerConfig, itemId: Int, req: StartUsingRequest): ConsumptionLogDto
    suspend fun finishUsingItem(config: ServerConfig, itemId: Int, req: FinishUsingRequest): ConsumptionLogDto
    suspend fun createConsumptionLog(
        config: ServerConfig,
        itemId: Int,
        req: ConsumptionLogCreateRequest,
    ): ConsumptionLogDto
    suspend fun deleteConsumptionLog(config: ServerConfig, logId: Int)
    suspend fun listShopping(config: ServerConfig, includeChecked: Boolean = true): List<ShoppingItemDto>
    suspend fun addShoppingItem(config: ServerConfig, req: ShoppingItemCreateRequest): ShoppingItemDto
    suspend fun updateShoppingItem(
        config: ServerConfig,
        shoppingId: Int,
        req: ShoppingItemUpdateRequest,
    ): ShoppingItemDto

    suspend fun deleteShoppingItem(config: ServerConfig, shoppingId: Int)
    suspend fun checkoutShopping(
        config: ServerConfig,
        req: ShoppingCheckoutRequest,
    ): List<PurchaseDto>

    suspend fun clearCheckedShopping(config: ServerConfig): ClearCheckedResponse
    suspend fun listPurchases(
        config: ServerConfig,
        limit: Int = 100,
        storeId: Int? = null,
    ): List<PurchaseDto>
    suspend fun createPurchase(config: ServerConfig, req: PurchaseCreateRequest): PurchaseDto
    suspend fun deletePurchase(config: ServerConfig, purchaseId: Int)
}

class HttpKaimonoApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build(),
) : KaimonoApi {

    override suspend fun checkHealth(config: ServerConfig): HealthResponse =
        get(config, "/health", HealthResponse.serializer(), includeAuth = false)

    override suspend fun listStoreTags(config: ServerConfig): List<StoreTagDto> =
        get(config, "/api/stores/tags", ListSerializer(StoreTagDto.serializer()))

    override suspend fun createStoreTag(
        config: ServerConfig,
        req: StoreTagCreateRequest,
    ): StoreTagDto = send(
        config,
        "POST",
        "/api/stores/tags",
        req,
        StoreTagCreateRequest.serializer(),
        StoreTagDto.serializer(),
    )

    override suspend fun deleteStoreTag(config: ServerConfig, tagId: Int) {
        delete(config, "/api/stores/tags/$tagId")
    }

    override suspend fun listStores(config: ServerConfig): List<StoreDto> =
        get(config, "/api/stores", ListSerializer(StoreDto.serializer()))

    override suspend fun createStore(config: ServerConfig, req: StoreCreateRequest): StoreDto =
        send(
            config,
            "POST",
            "/api/stores",
            req,
            StoreCreateRequest.serializer(),
            StoreDto.serializer(),
        )

    override suspend fun updateStore(
        config: ServerConfig,
        storeId: Int,
        req: StoreUpdateRequest,
    ): StoreDto = send(
        config,
        "PATCH",
        "/api/stores/$storeId",
        req,
        StoreUpdateRequest.serializer(),
        StoreDto.serializer(),
    )

    override suspend fun deleteStore(config: ServerConfig, storeId: Int) {
        delete(config, "/api/stores/$storeId")
    }

    override suspend fun listItems(config: ServerConfig, status: String?): List<ItemDto> {
        val query = if (status != null) mapOf("status" to status) else emptyMap()
        return get(config, "/api/items", ListSerializer(ItemDto.serializer()), query = query)
    }

    override suspend fun getItemDetail(config: ServerConfig, itemId: Int): ItemDetailDto =
        get(config, "/api/items/$itemId/detail", ItemDetailDto.serializer())

    override suspend fun createItem(config: ServerConfig, req: ItemCreateRequest): ItemDto =
        send(
            config,
            "POST",
            "/api/items",
            req,
            ItemCreateRequest.serializer(),
            ItemDto.serializer(),
        )

    override suspend fun updateItem(
        config: ServerConfig,
        itemId: Int,
        req: ItemUpdateRequest,
    ): ItemDto = send(
        config,
        "PATCH",
        "/api/items/$itemId",
        req,
        ItemUpdateRequest.serializer(),
        ItemDto.serializer(),
    )

    override suspend fun updateItemStock(
        config: ServerConfig,
        itemId: Int,
        req: ItemStockUpdateRequest,
    ): ItemDto = send(
        config,
        "PATCH",
        "/api/items/$itemId/stock",
        req,
        ItemStockUpdateRequest.serializer(),
        ItemDto.serializer(),
    )

    override suspend fun deleteItem(config: ServerConfig, itemId: Int) {
        delete(config, "/api/items/$itemId")
    }

    override suspend fun startUsingItem(
        config: ServerConfig,
        itemId: Int,
        req: StartUsingRequest,
    ): ConsumptionLogDto = send(
        config,
        "POST",
        "/api/items/$itemId/start-using",
        req,
        StartUsingRequest.serializer(),
        ConsumptionLogDto.serializer(),
    )

    override suspend fun finishUsingItem(
        config: ServerConfig,
        itemId: Int,
        req: FinishUsingRequest,
    ): ConsumptionLogDto = send(
        config,
        "POST",
        "/api/items/$itemId/finish-using",
        req,
        FinishUsingRequest.serializer(),
        ConsumptionLogDto.serializer(),
    )

    override suspend fun createConsumptionLog(
        config: ServerConfig,
        itemId: Int,
        req: ConsumptionLogCreateRequest,
    ): ConsumptionLogDto = send(
        config,
        "POST",
        "/api/items/$itemId/consumption-logs",
        req,
        ConsumptionLogCreateRequest.serializer(),
        ConsumptionLogDto.serializer(),
    )

    override suspend fun deleteConsumptionLog(config: ServerConfig, logId: Int) {
        delete(config, "/api/items/consumption-logs/$logId")
    }

    override suspend fun listShopping(
        config: ServerConfig,
        includeChecked: Boolean,
    ): List<ShoppingItemDto> = get(
        config,
        "/api/shopping",
        ListSerializer(ShoppingItemDto.serializer()),
        query = mapOf("include_checked" to includeChecked.toString()),
    )

    override suspend fun addShoppingItem(
        config: ServerConfig,
        req: ShoppingItemCreateRequest,
    ): ShoppingItemDto = send(
        config,
        "POST",
        "/api/shopping",
        req,
        ShoppingItemCreateRequest.serializer(),
        ShoppingItemDto.serializer(),
    )

    override suspend fun updateShoppingItem(
        config: ServerConfig,
        shoppingId: Int,
        req: ShoppingItemUpdateRequest,
    ): ShoppingItemDto = send(
        config,
        "PATCH",
        "/api/shopping/$shoppingId",
        req,
        ShoppingItemUpdateRequest.serializer(),
        ShoppingItemDto.serializer(),
    )

    override suspend fun deleteShoppingItem(config: ServerConfig, shoppingId: Int) {
        delete(config, "/api/shopping/$shoppingId")
    }

    override suspend fun checkoutShopping(
        config: ServerConfig,
        req: ShoppingCheckoutRequest,
    ): List<PurchaseDto> = send(
        config,
        "POST",
        "/api/shopping/checkout",
        req,
        ShoppingCheckoutRequest.serializer(),
        ListSerializer(PurchaseDto.serializer()),
    )

    override suspend fun clearCheckedShopping(config: ServerConfig): ClearCheckedResponse =
        execute(
            config = config,
            method = "DELETE",
            path = "/api/shopping/checked",
            body = null,
            includeAuth = true,
            responseDeserializer = ClearCheckedResponse.serializer(),
        )

    override suspend fun listPurchases(
        config: ServerConfig,
        limit: Int,
        storeId: Int?,
    ): List<PurchaseDto> {
        val query = buildMap {
            put("limit", limit.toString())
            if (storeId != null) {
                put("store_id", storeId.toString())
            }
        }
        return get(
            config,
            "/api/purchases",
            ListSerializer(PurchaseDto.serializer()),
            query = query,
        )
    }

    override suspend fun createPurchase(
        config: ServerConfig,
        req: PurchaseCreateRequest,
    ): PurchaseDto = send(
        config,
        "POST",
        "/api/purchases",
        req,
        PurchaseCreateRequest.serializer(),
        PurchaseDto.serializer(),
    )

    override suspend fun deletePurchase(config: ServerConfig, purchaseId: Int) {
        delete(config, "/api/purchases/$purchaseId")
    }

    private suspend fun <Resp> get(
        config: ServerConfig,
        path: String,
        deserializer: DeserializationStrategy<Resp>,
        query: Map<String, String> = emptyMap(),
        includeAuth: Boolean = true,
    ): Resp = execute(
        config = config,
        method = "GET",
        path = path,
        query = query,
        body = null,
        includeAuth = includeAuth,
        responseDeserializer = deserializer,
    )

    private suspend fun <Req, Resp> send(
        config: ServerConfig,
        method: String,
        path: String,
        payload: Req,
        serializer: SerializationStrategy<Req>,
        deserializer: DeserializationStrategy<Resp>,
    ): Resp {
        val jsonBody = KaimonoJson.encodeToString(serializer, payload)
        val requestBody = jsonBody.toRequestBody(JSON_MEDIA_TYPE)
        return execute(
            config = config,
            method = method,
            path = path,
            body = requestBody,
            includeAuth = true,
            responseDeserializer = deserializer,
        )
    }

    private suspend fun delete(config: ServerConfig, path: String) {
        execute<Unit>(
            config = config,
            method = "DELETE",
            path = path,
            body = null,
            includeAuth = true,
            responseDeserializer = null,
        )
    }

    private suspend fun <Resp> execute(
        config: ServerConfig,
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        body: RequestBody?,
        includeAuth: Boolean,
        responseDeserializer: DeserializationStrategy<Resp>?,
    ): Resp = withContext(Dispatchers.IO) {
        val normalizedBase = normalizeBaseUrl(config.baseUrl)
        if (normalizedBase.isBlank()) {
            throw ApiException(null, "サーバURLが設定されていません")
        }

        val baseHttpUrl = normalizedBase.toHttpUrlOrNull()
            ?: throw ApiException(null, "サーバURLの形式が正しくありません: $normalizedBase")

        val urlBuilder = baseHttpUrl.newBuilder()
        path.trimStart('/').split('/').filter { it.isNotEmpty() }.forEach { segment ->
            urlBuilder.addPathSegment(segment)
        }
        query.forEach { (key, value) ->
            urlBuilder.addQueryParameter(key, value)
        }

        val requestBuilder = Request.Builder()
            .url(urlBuilder.build())
            .method(method, body)

        if (includeAuth && config.apiToken.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${config.apiToken.trim()}")
        }

        val response = try {
            client.newCall(requestBuilder.build()).execute()
        } catch (e: IOException) {
            throw ApiException(null, "サーバに接続できません (${e.message ?: "ネットワークエラー"})", e)
        }

        response.use { resp ->
            val rawBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val detail = runCatching {
                    KaimonoJson.decodeFromString(ApiErrorResponse.serializer(), rawBody).detail
                }.getOrNull()
                val msg = when (resp.code) {
                    401 -> "認証エラー (401): APIトークンを確認してください"
                    else -> detail?.takeIf { it.isNotBlank() } ?: "HTTPエラー (${resp.code})"
                }
                throw ApiException(resp.code, msg)
            }

            if (responseDeserializer == null) {
                @Suppress("UNCHECKED_CAST")
                return@withContext Unit as Resp
            }

            try {
                KaimonoJson.decodeFromString(responseDeserializer, rawBody)
            } catch (e: Exception) {
                throw ApiException(resp.code, "レスポンスの解析に失敗しました", e)
            }
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
