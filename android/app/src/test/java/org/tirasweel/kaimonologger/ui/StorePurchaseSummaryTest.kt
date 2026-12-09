package org.tirasweel.kaimonologger.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.tirasweel.kaimonologger.data.StoreSummarySortOrder
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.ui.screens.sortStoreSummaries
import org.tirasweel.kaimonologger.ui.screens.summarizePurchasesByItem

class StorePurchaseSummaryTest {
    private fun purchase(
        id: Int,
        itemId: Int? = null,
        itemName: String,
        purchasedAt: String,
        price: Int? = null,
        note: String = "",
        createdAt: String = "${purchasedAt}T10:00:00+09:00",
    ) = PurchaseDto(
        id = id,
        itemId = itemId,
        itemName = itemName,
        purchasedAt = purchasedAt,
        price = price,
        quantity = "1",
        storeId = 1,
        storeName = "スーパーA",
        note = note,
        createdAt = createdAt,
    )

    @Test
    fun summarizePurchasesByItemGroupsByItemIdAndNameCaseInsensitive() {
        val result = summarizePurchasesByItem(
            listOf(
                purchase(id = 1, itemId = 10, itemName = "台所用洗剤", purchasedAt = "2026-11-01", price = 248),
                purchase(id = 2, itemId = 10, itemName = "台所用洗剤（特大）", purchasedAt = "2026-12-05", price = 398, note = "詰め替え"),
                purchase(id = 3, itemId = null, itemName = "Milk", purchasedAt = "2026-12-01", price = 198),
                purchase(id = 4, itemId = null, itemName = "milk ", purchasedAt = "2026-12-07", price = 218),
                purchase(id = 5, itemId = null, itemName = "食パン", purchasedAt = "2026-12-02", price = null),
            ),
        )

        assertEquals(3, result.size)

        // Sorted by lastPurchasedAt descending: milk (12-07), itemId=10 (12-05), 食パン (12-02)
        val first = result[0]
        assertNull(first.itemId)
        assertEquals(2, first.purchaseCount)
        assertEquals("2026-12-07", first.lastPurchasedAt)
        assertEquals(218, first.lastPrice)
        assertEquals(198, first.minPrice)

        val second = result[1]
        assertEquals(10, second.itemId)
        assertEquals("台所用洗剤（特大）", second.displayName)
        assertEquals(2, second.purchaseCount)
        assertEquals("2026-12-05", second.lastPurchasedAt)
        assertEquals(398, second.lastPrice)
        assertEquals(248, second.minPrice)
        assertEquals("詰め替え", second.latestNote)

        val third = result[2]
        assertEquals("食パン", third.displayName)
        assertEquals(1, third.purchaseCount)
        assertNull(third.lastPrice)
        assertNull(third.minPrice)
    }

    @Test
    fun summarizePurchasesByItemReturnsEmptyForEmptyInput() {
        assertEquals(emptyList<Any>(), summarizePurchasesByItem(emptyList()))
    }

    @Test
    fun sortStoreSummariesAppliesCountPriceNameAndRecentOrders() {
        val summaries = summarizePurchasesByItem(
            listOf(
                purchase(id = 1, itemId = 1, itemName = "Beta", purchasedAt = "2026-12-01", price = 500),
                purchase(id = 2, itemId = 1, itemName = "Beta", purchasedAt = "2026-12-02", price = 400),
                purchase(id = 3, itemId = 1, itemName = "Beta", purchasedAt = "2026-12-03", price = 450),
                purchase(id = 4, itemId = 2, itemName = "Gamma", purchasedAt = "2026-12-07", price = 200),
                purchase(id = 5, itemId = 3, itemName = "Alpha", purchasedAt = "2026-12-05", price = null),
            ),
        )

        assertEquals(
            listOf("Gamma", "Alpha", "Beta"),
            sortStoreSummaries(summaries, StoreSummarySortOrder.LastPurchasedDesc).map { it.displayName },
        )
        assertEquals(
            listOf("Beta", "Gamma", "Alpha"),
            sortStoreSummaries(summaries, StoreSummarySortOrder.PurchaseCountDesc).map { it.displayName },
        )
        assertEquals(
            listOf("Gamma", "Beta", "Alpha"),
            sortStoreSummaries(summaries, StoreSummarySortOrder.MinPriceAsc).map { it.displayName },
        )
        assertEquals(
            listOf("Alpha", "Beta", "Gamma"),
            sortStoreSummaries(summaries, StoreSummarySortOrder.NameAsc).map { it.displayName },
        )
    }

    @Test
    fun sortStoreSummariesBreaksDisplayNameTiesByKeyRegardlessOfInputOrder() {
        val forward = summarizePurchasesByItem(
            listOf(
                purchase(id = 1, itemId = 1, itemName = "洗剤", purchasedAt = "2026-12-05", price = 300),
                purchase(id = 2, itemId = null, itemName = "洗剤", purchasedAt = "2026-12-05", price = 300),
            ),
        )
        val reversed = summarizePurchasesByItem(
            listOf(
                purchase(id = 2, itemId = null, itemName = "洗剤", purchasedAt = "2026-12-05", price = 300),
                purchase(id = 1, itemId = 1, itemName = "洗剤", purchasedAt = "2026-12-05", price = 300),
            ),
        )

        StoreSummarySortOrder.entries.forEach { order ->
            assertEquals(
                listOf("item:1", "name:洗剤"),
                sortStoreSummaries(forward, order).map { it.key },
            )
            assertEquals(
                listOf("item:1", "name:洗剤"),
                sortStoreSummaries(reversed, order).map { it.key },
            )
        }
    }
}
