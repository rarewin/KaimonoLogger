package org.tirasweel.kaimonologger.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto

class SortOrdersTest {
    private fun shoppingItem(
        id: Int,
        name: String,
        priority: Int = 0,
        targetStoreName: String? = null,
        isChecked: Boolean = false,
        createdAt: String = "2026-12-01T10:00:00+09:00",
    ) = ShoppingItemDto(
        id = id,
        name = name,
        priority = priority,
        targetStoreName = targetStoreName,
        isChecked = isChecked,
        createdAt = createdAt,
    )

    private fun consumable(
        id: Int,
        name: String,
        category: String = "",
        status: String = "in_stock",
        estimatedRunoutDate: String? = null,
        lastPurchasedAt: String? = null,
        lastPrice: Int? = null,
    ) = ItemDto(
        id = id,
        name = name,
        category = category,
        status = status,
        estimatedRunoutDate = estimatedRunoutDate,
        lastPurchasedAt = lastPurchasedAt,
        lastPrice = lastPrice,
        createdAt = "2026-12-01T10:00:00+09:00",
        updatedAt = "2026-12-01T10:00:00+09:00",
    )

    private fun store(
        id: Int,
        name: String,
        storeTags: List<String> = emptyList(),
        createdAt: String = "2026-12-01T10:00:00+09:00",
    ) = StoreDto(
        id = id,
        name = name,
        storeTags = storeTags,
        createdAt = createdAt,
    )

    private fun purchase(
        id: Int,
        itemName: String,
        purchasedAt: String,
        price: Int? = null,
        createdAt: String = "${purchasedAt}T10:00:00+09:00",
    ) = PurchaseDto(
        id = id,
        itemName = itemName,
        purchasedAt = purchasedAt,
        price = price,
        createdAt = createdAt,
    )

    @Test
    fun sortShoppingItemsKeepsCheckedAtBottomAndAppliesOrder() {
        val items = listOf(
            shoppingItem(id = 1, name = "Milk", priority = 0, targetStoreName = "Bマート", isChecked = false, createdAt = "2026-12-01T10:00:00+09:00"),
            shoppingItem(id = 2, name = "Bread", priority = 2, targetStoreName = null, isChecked = false, createdAt = "2026-12-02T10:00:00+09:00"),
            shoppingItem(id = 3, name = "Apple", priority = 1, targetStoreName = "Aストア", isChecked = true, createdAt = "2026-12-03T10:00:00+09:00"),
        )

        assertEquals(
            listOf(2, 1, 3),
            sortShoppingItems(items, ShoppingSortOrder.PriorityDesc).map { it.id },
        )
        assertEquals(
            listOf(2, 1, 3),
            sortShoppingItems(items, ShoppingSortOrder.NameAsc).map { it.id },
        )
        assertEquals(
            listOf(1, 2, 3),
            sortShoppingItems(items, ShoppingSortOrder.StoreAsc).map { it.id },
        )
        assertEquals(
            listOf(2, 1, 3),
            sortShoppingItems(items, ShoppingSortOrder.CreatedDesc).map { it.id },
        )
        assertEquals(
            listOf(1, 2, 3),
            sortShoppingItems(items, ShoppingSortOrder.CreatedAsc).map { it.id },
        )
    }

    @Test
    fun sortConsumablesHandlesAllSortOrdersAndNullsLast() {
        val items = listOf(
            consumable(id = 1, name = "Soap", category = "Bath", status = "in_stock", estimatedRunoutDate = "2026-12-10", lastPurchasedAt = "2026-11-20", lastPrice = 300),
            consumable(id = 2, name = "Tissue", category = "", status = "out_of_stock", estimatedRunoutDate = null, lastPurchasedAt = "2026-12-05", lastPrice = null),
            consumable(id = 3, name = "Detergent", category = "Laundry", status = "low", estimatedRunoutDate = "2026-12-08", lastPurchasedAt = null, lastPrice = 198),
        )

        assertEquals(
            listOf(2, 3, 1),
            sortConsumables(items, ConsumableSortOrder.StatusPriority).map { it.id },
        )
        assertEquals(
            listOf(3, 1, 2),
            sortConsumables(items, ConsumableSortOrder.RunoutAsc).map { it.id },
        )
        assertEquals(
            listOf(2, 1, 3),
            sortConsumables(items, ConsumableSortOrder.LastPurchasedDesc).map { it.id },
        )
        assertEquals(
            listOf(3, 1, 2),
            sortConsumables(items, ConsumableSortOrder.NameAsc).map { it.id },
        )
        assertEquals(
            listOf(1, 3, 2),
            sortConsumables(items, ConsumableSortOrder.CategoryAsc).map { it.id },
        )
        assertEquals(
            listOf(3, 1, 2),
            sortConsumables(items, ConsumableSortOrder.PriceAsc).map { it.id },
        )
    }

    @Test
    fun sortStoresAppliesAllSortOrders() {
        val stores = listOf(
            store(id = 1, name = "Alpha", storeTags = listOf("スーパー"), createdAt = "2026-12-01T10:00:00+09:00"),
            store(id = 2, name = "Gamma", storeTags = listOf("ドラッグストア", "日用品"), createdAt = "2026-12-03T10:00:00+09:00"),
            store(id = 3, name = "Beta", storeTags = emptyList(), createdAt = "2026-12-02T10:00:00+09:00"),
        )

        assertEquals(listOf(1, 3, 2), sortStores(stores, StoreSortOrder.NameAsc).map { it.id })
        assertEquals(listOf(2, 3, 1), sortStores(stores, StoreSortOrder.NameDesc).map { it.id })
        assertEquals(listOf(2, 3, 1), sortStores(stores, StoreSortOrder.CreatedDesc).map { it.id })
        assertEquals(listOf(2, 1, 3), sortStores(stores, StoreSortOrder.TagCountDesc).map { it.id })
    }

    @Test
    fun sortPurchasesAppliesDatePriceAndNameOrdersWithNullPricesLast() {
        val purchases = listOf(
            purchase(id = 1, itemName = "Milk", purchasedAt = "2026-12-01", price = 200),
            purchase(id = 2, itemName = "Bread", purchasedAt = "2026-12-05", price = null),
            purchase(id = 3, itemName = "Eggs", purchasedAt = "2026-12-03", price = 350),
        )

        assertEquals(listOf(2, 3, 1), sortPurchases(purchases, HistorySortOrder.DateDesc).map { it.id })
        assertEquals(listOf(1, 3, 2), sortPurchases(purchases, HistorySortOrder.DateAsc).map { it.id })
        assertEquals(listOf(3, 1, 2), sortPurchases(purchases, HistorySortOrder.PriceDesc).map { it.id })
        assertEquals(listOf(1, 3, 2), sortPurchases(purchases, HistorySortOrder.PriceAsc).map { it.id })
        assertEquals(listOf(2, 3, 1), sortPurchases(purchases, HistorySortOrder.NameAsc).map { it.id })
    }

    @Test
    fun fromKeyReturnsDefaultForUnknownOrNullKeys() {
        assertEquals(ShoppingSortOrder.PriorityDesc, ShoppingSortOrder.fromKey(null))
        assertEquals(ShoppingSortOrder.PriorityDesc, ShoppingSortOrder.fromKey("unknown"))
        assertEquals(ConsumableSortOrder.StatusPriority, ConsumableSortOrder.fromKey("unknown"))
        assertEquals(StoreSortOrder.NameAsc, StoreSortOrder.fromKey("unknown"))
        assertEquals(HistorySortOrder.DateDesc, HistorySortOrder.fromKey("unknown"))
        assertEquals(StoreSummarySortOrder.LastPurchasedDesc, StoreSummarySortOrder.fromKey("unknown"))
        assertEquals(HistorySortOrder.PriceAsc, HistorySortOrder.fromKey(HistorySortOrder.PriceAsc.key))
    }
}
