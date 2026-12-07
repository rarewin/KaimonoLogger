package org.tirasweel.kaimonologger.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.ui.components.filterConsumables

class ConsumableFilterTest {
    private val sample = listOf(
        ItemDto(
            id = 1,
            name = "洗濯洗剤アタック",
            category = "洗濯",
            memo = "詰め替え用",
            createdAt = "2026-12-01T00:00:00+09:00",
            updatedAt = "2026-12-01T00:00:00+09:00",
        ),
        ItemDto(
            id = 2,
            name = "トイレットペーパー",
            category = "日用品",
            memo = "ダブル",
            createdAt = "2026-12-01T00:00:00+09:00",
            updatedAt = "2026-12-01T00:00:00+09:00",
        ),
    )

    @Test
    fun filterConsumablesMatchesNameCategoryAndMemo() {
        assertEquals(2, filterConsumables(sample, "").size)
        assertEquals(listOf(1), filterConsumables(sample, "アタック").map { it.id })
        assertEquals(listOf(2), filterConsumables(sample, "日用品").map { it.id })
        assertEquals(listOf(1), filterConsumables(sample, "詰め替え").map { it.id })
        assertEquals(emptyList<Int>(), filterConsumables(sample, "存在しない").map { it.id })
    }
}
