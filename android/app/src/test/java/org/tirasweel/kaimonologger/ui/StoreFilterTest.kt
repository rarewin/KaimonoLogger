package org.tirasweel.kaimonologger.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.ui.components.StoreFilter
import org.tirasweel.kaimonologger.ui.components.matchesItemStoreFilter
import org.tirasweel.kaimonologger.ui.components.matchesShoppingStoreFilter

class StoreFilterTest {
    private val matsukiyo = StoreDto(
        id = 1,
        name = "マツキヨ",
        storeTags = listOf("ドラッグストア"),
        createdAt = "2026-12-01T00:00:00+09:00",
    )
    private val cainz = StoreDto(
        id = 2,
        name = "カインズ",
        storeTags = listOf("ホームセンター"),
        createdAt = "2026-12-01T00:00:00+09:00",
    )
    private val storesById = mapOf(matsukiyo.id to matsukiyo, cainz.id to cainz)

    @Test
    fun shoppingFilterMatchesSpecificStoreAndGenericTypeTags() {
        val genericDetergent = ShoppingItemDto(
            id = 1,
            name = "洗濯洗剤",
            targetStoreId = null,
            storeTags = listOf("スーパー", "ドラッグストア", "ホームセンター"),
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val matsukiyoEyedrops = ShoppingItemDto(
            id = 2,
            name = "いつもの目薬",
            targetStoreId = matsukiyo.id,
            targetStoreName = matsukiyo.name,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val cainzSheet = ShoppingItemDto(
            id = 3,
            name = "ペットシート",
            targetStoreId = cainz.id,
            targetStoreName = cainz.name,
            storeTags = listOf("ドラッグストア", "ホームセンター"),
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val genericDiy = ShoppingItemDto(
            id = 4,
            name = "軍手",
            targetStoreId = null,
            storeTags = listOf("ホームセンター"),
            createdAt = "2026-12-01T00:00:00+09:00",
        )

        val atMatsukiyo = StoreFilter.ByStore(matsukiyo.id)
        assertTrue(matchesShoppingStoreFilter(genericDetergent, atMatsukiyo, storesById))
        assertTrue(matchesShoppingStoreFilter(matsukiyoEyedrops, atMatsukiyo, storesById))
        assertFalse(matchesShoppingStoreFilter(cainzSheet, atMatsukiyo, storesById))
        assertFalse(matchesShoppingStoreFilter(genericDiy, atMatsukiyo, storesById))

        val byDrugstore = StoreFilter.ByTag("ドラッグストア")
        assertTrue(matchesShoppingStoreFilter(genericDetergent, byDrugstore, storesById))
        assertTrue(matchesShoppingStoreFilter(matsukiyoEyedrops, byDrugstore, storesById))
        assertTrue(matchesShoppingStoreFilter(cainzSheet, byDrugstore, storesById))
        assertFalse(matchesShoppingStoreFilter(genericDiy, byDrugstore, storesById))
    }

    @Test
    fun itemFilterMatchesSpecificStoreAndGenericTypeTags() {
        val genericTissue = ItemDto(
            id = 10,
            name = "ティッシュ",
            defaultStoreId = null,
            storeTags = listOf("ドラッグストア", "スーパー"),
            createdAt = "2026-12-01T00:00:00+09:00",
            updatedAt = "2026-12-01T00:00:00+09:00",
        )
        val cainzFilter = ItemDto(
            id = 11,
            name = "専用フィルター",
            defaultStoreId = cainz.id,
            defaultStoreName = cainz.name,
            createdAt = "2026-12-01T00:00:00+09:00",
            updatedAt = "2026-12-01T00:00:00+09:00",
        )

        assertTrue(matchesItemStoreFilter(genericTissue, StoreFilter.ByStore(matsukiyo.id), storesById))
        assertFalse(matchesItemStoreFilter(genericTissue, StoreFilter.ByStore(cainz.id), storesById))
        assertTrue(matchesItemStoreFilter(cainzFilter, StoreFilter.ByStore(cainz.id), storesById))
        assertTrue(matchesItemStoreFilter(cainzFilter, StoreFilter.ByTag("ホームセンター"), storesById))
        assertFalse(matchesItemStoreFilter(cainzFilter, StoreFilter.ByTag("ドラッグストア"), storesById))
    }
}
