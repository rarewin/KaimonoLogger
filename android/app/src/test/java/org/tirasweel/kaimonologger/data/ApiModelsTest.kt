package org.tirasweel.kaimonologger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tirasweel.kaimonologger.data.model.ItemDetailDto
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.KaimonoJson
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutItemRequest
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemCreateRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemUpdateRequest

class ApiModelsTest {
    @Test
    fun deserializeItemDtoFromServerJson() {
        val raw = """
            {
              "id": 1,
              "name": "洗濯洗剤",
              "category": "日用品",
              "is_consumable": true,
              "status": "low",
              "remaining_note": "あと1週間",
              "estimated_runout_date": "2026-12-14",
              "typical_cycle_days": 45,
              "default_store_id": 2,
              "default_store_name": "ドラッグストア",
              "memo": "",
              "created_at": "2026-12-01T10:00:00+09:00",
              "updated_at": "2026-12-07T10:00:00+09:00",
              "last_purchased_at": "2026-11-01",
              "last_price": 398,
              "last_store_name": "ドラッグストア",
              "unexpected_future_field": "ignored"
            }
        """.trimIndent()

        val dto = KaimonoJson.decodeFromString(ItemDto.serializer(), raw)
        assertEquals(1, dto.id)
        assertEquals("洗濯洗剤", dto.name)
        assertEquals("low", dto.status)
        assertEquals("2026-12-14", dto.estimatedRunoutDate)
        assertEquals(398, dto.lastPrice)
        assertEquals("ドラッグストア", dto.lastStoreName)
    }

    @Test
    fun serializePatchOmitsNullFields() {
        val req = ShoppingItemUpdateRequest(isChecked = true)
        val encoded = KaimonoJson.encodeToString(ShoppingItemUpdateRequest.serializer(), req)
        assertTrue(encoded.contains("\"is_checked\":true"))
        assertFalse(encoded.contains("\"name\""))
        assertFalse(encoded.contains("\"quantity\""))
        assertNull(req.name)
    }

    @Test
    fun deserializeItemDetailWithConsumptionLogs() {
        val raw = """
            {
              "item": {
                "id": 5,
                "name": "シャンプー",
                "category": "バス用品",
                "is_consumable": true,
                "status": "in_stock",
                "remaining_note": "",
                "memo": "",
                "created_at": "2026-12-01T10:00:00+09:00",
                "updated_at": "2026-12-07T10:00:00+09:00",
                "current_started_at": "2026-12-05",
                "last_finished_at": "2026-12-04",
                "average_cycle_days": 28
              },
              "purchases": [],
              "consumption_logs": [
                {
                  "id": 11,
                  "item_id": 5,
                  "started_at": "2026-11-06",
                  "finished_at": "2026-12-04",
                  "duration_days": 28,
                  "note": "使い切り",
                  "created_at": "2026-11-06T09:00:00+09:00",
                  "updated_at": "2026-12-04T20:00:00+09:00"
                }
              ]
            }
        """.trimIndent()

        val detail = KaimonoJson.decodeFromString(ItemDetailDto.serializer(), raw)
        assertEquals("2026-12-05", detail.item.currentStartedAt)
        assertEquals("2026-12-04", detail.item.lastFinishedAt)
        assertEquals(28, detail.item.averageCycleDays)
        assertEquals(1, detail.consumptionLogs.size)
        assertEquals(28, detail.consumptionLogs.first().durationDays)
    }

    @Test
    fun deserializeStoreWithStoreTags() {
        val raw = """
            {
              "id": 3,
              "name": "イオン",
              "memo": "食品と日用品",
              "store_tags": ["スーパー", "ドラッグストア"],
              "created_at": "2026-12-08T10:00:00+09:00"
            }
        """.trimIndent()
        val store = KaimonoJson.decodeFromString(
            org.tirasweel.kaimonologger.data.model.StoreDto.serializer(),
            raw,
        )
        assertEquals("イオン", store.name)
        assertEquals(listOf("スーパー", "ドラッグストア"), store.storeTags)
    }

    @Test
    fun serializeSpotShoppingCreateRequestOmitsNullItemId() {
        val req = ShoppingItemCreateRequest(
            itemId = null,
            name = "りんご",
            storeTags = listOf("スーパー"),
        )
        val encoded = KaimonoJson.encodeToString(ShoppingItemCreateRequest.serializer(), req)
        assertFalse(encoded.contains("\"item_id\""))
        assertTrue(encoded.contains("\"name\":\"りんご\""))
        assertTrue(encoded.contains("\"store_tags\":[\"スーパー\"]"))
    }

    @Test
    fun deserializeSpotShoppingItemDtoWithNullItemId() {
        val raw = """
            {
              "id": 9,
              "item_id": null,
              "item_name": null,
              "name": "りんご",
              "quantity": "3個",
              "target_store_id": null,
              "target_store_name": null,
              "store_tags": ["スーパー"],
              "priority": 0,
              "note": "紅玉",
              "is_checked": false,
              "created_at": "2026-12-13T10:00:00+09:00",
              "checked_at": null
            }
        """.trimIndent()
        val dto = KaimonoJson.decodeFromString(ShoppingItemDto.serializer(), raw)
        assertEquals(9, dto.id)
        assertNull(dto.itemId)
        assertNull(dto.itemName)
        assertEquals("りんご", dto.name)
        assertEquals("3個", dto.quantity)
        assertEquals(listOf("スーパー"), dto.storeTags)
    }

    @Test
    fun serializeCheckoutRequestIncludesExplicitEmptyStringsAndOmitsNulls() {
        val req = ShoppingCheckoutRequest(
            purchasedAt = "2026-12-15",
            defaultStoreName = null,
            items = listOf(
                ShoppingCheckoutItemRequest(
                    shoppingId = 1,
                    storeName = "",
                    note = "",
                    restockItem = true,
                ),
                ShoppingCheckoutItemRequest(
                    shoppingId = 2,
                    storeName = null,
                    note = null,
                    restockItem = false,
                ),
            ),
        )

        val encoded = KaimonoJson.encodeToString(ShoppingCheckoutRequest.serializer(), req)
        assertTrue(encoded.contains("\"shopping_id\":1,\"store_name\":\"\",\"note\":\"\",\"restock_item\":true"))
        assertTrue(encoded.contains("\"shopping_id\":2,\"restock_item\":false"))
    }
}
