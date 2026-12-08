package org.tirasweel.kaimonologger.data.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@OptIn(ExperimentalSerializationApi::class)
val KaimonoJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

enum class ConsumableStatus(val apiValue: String, val label: String) {
    OutOfStock("out_of_stock", "切れ"),
    Low("low", "残少"),
    InStock("in_stock", "在庫あり"),
    Archived("archived", "アーカイブ"),
    ;

    companion object {
        fun fromApi(value: String): ConsumableStatus =
            entries.find { it.apiValue == value } ?: InStock

        val activeOptions: List<ConsumableStatus> = listOf(OutOfStock, Low, InStock)
    }
}

@Serializable
data class HealthResponse(
    val status: String,
)

@Serializable
data class StoreTagDto(
    val id: Int,
    val name: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class StoreTagCreateRequest(
    val name: String,
)

@Serializable
data class StoreCreateRequest(
    val name: String,
    val memo: String = "",
    @SerialName("store_tags") val storeTags: List<String> = emptyList(),
)

@Serializable
data class StoreUpdateRequest(
    val name: String? = null,
    val memo: String? = null,
    @SerialName("store_tags") val storeTags: List<String>? = null,
)

@Serializable
data class StoreDto(
    val id: Int,
    val name: String,
    val memo: String = "",
    @SerialName("store_tags") val storeTags: List<String> = emptyList(),
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class ItemDto(
    val id: Int,
    val name: String,
    val category: String = "",
    @SerialName("is_consumable") val isConsumable: Boolean = true,
    val status: String = "in_stock",
    @SerialName("remaining_note") val remainingNote: String = "",
    @SerialName("estimated_runout_date") val estimatedRunoutDate: String? = null,
    @SerialName("typical_cycle_days") val typicalCycleDays: Int? = null,
    @SerialName("default_store_id") val defaultStoreId: Int? = null,
    @SerialName("default_store_name") val defaultStoreName: String? = null,
    @SerialName("store_tags") val storeTags: List<String> = emptyList(),
    val memo: String = "",
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("last_purchased_at") val lastPurchasedAt: String? = null,
    @SerialName("last_price") val lastPrice: Int? = null,
    @SerialName("last_store_name") val lastStoreName: String? = null,
    @SerialName("current_started_at") val currentStartedAt: String? = null,
    @SerialName("last_finished_at") val lastFinishedAt: String? = null,
    @SerialName("average_cycle_days") val averageCycleDays: Int? = null,
)

@Serializable
data class ItemCreateRequest(
    val name: String,
    val category: String = "",
    @SerialName("is_consumable") val isConsumable: Boolean = true,
    val status: String = "in_stock",
    @SerialName("remaining_note") val remainingNote: String = "",
    @SerialName("estimated_runout_date") val estimatedRunoutDate: String? = null,
    @SerialName("typical_cycle_days") val typicalCycleDays: Int? = null,
    @SerialName("default_store_name") val defaultStoreName: String? = null,
    @SerialName("store_tags") val storeTags: List<String> = emptyList(),
    val memo: String = "",
)

@Serializable
data class ItemUpdateRequest(
    val name: String? = null,
    val category: String? = null,
    val status: String? = null,
    @SerialName("remaining_note") val remainingNote: String? = null,
    @SerialName("estimated_runout_date") val estimatedRunoutDate: String? = null,
    @SerialName("typical_cycle_days") val typicalCycleDays: Int? = null,
    @SerialName("default_store_name") val defaultStoreName: String? = null,
    @SerialName("store_tags") val storeTags: List<String>? = null,
    val memo: String? = null,
)

@Serializable
data class ItemStockUpdateRequest(
    val status: String? = null,
    @SerialName("remaining_note") val remainingNote: String? = null,
    @SerialName("estimated_runout_date") val estimatedRunoutDate: String? = null,
)

@Serializable
data class ShoppingItemDto(
    val id: Int,
    @SerialName("item_id") val itemId: Int? = null,
    @SerialName("item_name") val itemName: String? = null,
    val name: String,
    val quantity: String = "1",
    @SerialName("target_store_id") val targetStoreId: Int? = null,
    @SerialName("target_store_name") val targetStoreName: String? = null,
    @SerialName("store_tags") val storeTags: List<String> = emptyList(),
    val priority: Int = 0,
    val note: String = "",
    @SerialName("is_checked") val isChecked: Boolean = false,
    @SerialName("created_at") val createdAt: String,
    @SerialName("checked_at") val checkedAt: String? = null,
)

@Serializable
data class ShoppingItemCreateRequest(
    @SerialName("item_id") val itemId: Int? = null,
    val name: String? = null,
    val quantity: String = "1",
    @SerialName("target_store_name") val targetStoreName: String? = null,
    @SerialName("store_tags") val storeTags: List<String>? = null,
    val priority: Int = 0,
    val note: String = "",
)

@Serializable
data class ShoppingItemUpdateRequest(
    val name: String? = null,
    val quantity: String? = null,
    @SerialName("target_store_name") val targetStoreName: String? = null,
    @SerialName("store_tags") val storeTags: List<String>? = null,
    val priority: Int? = null,
    val note: String? = null,
    @SerialName("is_checked") val isChecked: Boolean? = null,
)

@Serializable
data class ShoppingCheckoutItemRequest(
    @SerialName("shopping_id") val shoppingId: Int,
    val price: Int? = null,
    val quantity: String? = null,
    @SerialName("store_name") val storeName: String? = null,
    val note: String? = null,
    @SerialName("restock_item") val restockItem: Boolean = true,
)

@Serializable
data class ShoppingCheckoutRequest(
    @SerialName("purchased_at") val purchasedAt: String? = null,
    @SerialName("default_store_name") val defaultStoreName: String? = null,
    val items: List<ShoppingCheckoutItemRequest>,
)

@Serializable
data class ClearCheckedResponse(
    @SerialName("deleted_count") val deletedCount: Int,
)

@Serializable
data class PurchaseDto(
    val id: Int,
    @SerialName("item_id") val itemId: Int? = null,
    @SerialName("item_name") val itemName: String,
    @SerialName("purchased_at") val purchasedAt: String,
    val price: Int? = null,
    val quantity: String = "1",
    @SerialName("store_id") val storeId: Int? = null,
    @SerialName("store_name") val storeName: String? = null,
    val note: String = "",
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class PurchaseCreateRequest(
    @SerialName("item_id") val itemId: Int? = null,
    @SerialName("item_name") val itemName: String? = null,
    @SerialName("purchased_at") val purchasedAt: String? = null,
    val price: Int? = null,
    val quantity: String = "1",
    @SerialName("store_name") val storeName: String? = null,
    val note: String = "",
    @SerialName("restock_item") val restockItem: Boolean = true,
)

@Serializable
data class ConsumptionLogDto(
    val id: Int,
    @SerialName("item_id") val itemId: Int,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("finished_at") val finishedAt: String? = null,
    @SerialName("duration_days") val durationDays: Int? = null,
    val note: String = "",
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class ConsumptionLogCreateRequest(
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("finished_at") val finishedAt: String? = null,
    val note: String = "",
)

@Serializable
data class StartUsingRequest(
    @SerialName("started_at") val startedAt: String? = null,
    val note: String = "",
    @SerialName("update_item_status") val updateItemStatus: Boolean = true,
)

@Serializable
data class FinishUsingRequest(
    @SerialName("finished_at") val finishedAt: String? = null,
    val note: String = "",
    @SerialName("status_after") val statusAfter: String? = "out_of_stock",
)

@Serializable
data class ItemDetailDto(
    val item: ItemDto,
    val purchases: List<PurchaseDto> = emptyList(),
    @SerialName("consumption_logs") val consumptionLogs: List<ConsumptionLogDto> = emptyList(),
)

@Serializable
data class ApiErrorResponse(
    val detail: String? = null,
)
