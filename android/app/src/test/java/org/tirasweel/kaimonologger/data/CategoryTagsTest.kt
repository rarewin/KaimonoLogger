package org.tirasweel.kaimonologger.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.tirasweel.kaimonologger.data.model.ItemDto

class CategoryTagsTest {
    private fun item(id: Int, category: String) = ItemDto(
        id = id,
        name = "Item$id",
        category = category,
        createdAt = "2026-12-01T10:00:00+09:00",
        updatedAt = "2026-12-01T10:00:00+09:00",
    )

    @Test
    fun parseCategoriesSplitsMixedDelimitersAndDeduplicatesCaseInsensitively() {
        val raw = " 日用品, 洗濯、掃除，Food  food　キッチン, , "
        assertEquals(
            listOf("日用品", "洗濯", "掃除", "Food", "キッチン"),
            parseCategories(raw),
        )
        assertEquals(emptyList<String>(), parseCategories("   , 、 　 "))
    }

    @Test
    fun formatCategoriesNormalizesAndJoinsWithCommaSpace() {
        assertEquals(
            "日用品, 洗濯, キッチン",
            formatCategories(listOf(" 日用品 ", "洗濯、キッチン", "日用品")),
        )
        assertEquals("", formatCategories(emptyList()))
    }

    @Test
    fun commitPendingCategoryInputCommitsBeforeLastSeparatorAndKeepsTrailingToken() {
        assertEquals(
            listOf("日用品") to "洗",
            commitPendingCategoryInput(emptyList(), "日用品 洗"),
        )
        assertEquals(
            listOf("日用品", "洗濯") to "",
            commitPendingCategoryInput(listOf("日用品"), "洗濯,"),
        )
        assertEquals(
            listOf("日用品", "洗濯") to "",
            commitPendingCategoryInput(listOf("日用品"), "洗濯、"),
        )
        assertEquals(
            listOf("日用品") to "洗濯",
            commitPendingCategoryInput(listOf("日用品"), "洗濯"),
        )
        assertEquals(
            listOf("日用品", "掃除", "台所") to "キ",
            commitPendingCategoryInput(listOf("日用品"), "掃除　台所 キ"),
        )
    }

    @Test
    fun finalizeCategoriesIncludesPendingInput() {
        assertEquals(
            "日用品, 洗濯, 柔軟剤",
            finalizeCategories(listOf("日用品", "洗濯"), " 柔軟剤 "),
        )
        assertEquals(
            "日用品, 洗濯",
            finalizeCategories(listOf("日用品"), "洗濯, 日用品"),
        )
    }

    @Test
    fun extractAllCategoriesOrdersByFrequencyThenJapaneseName() {
        val items = listOf(
            item(1, "日用品, 洗濯"),
            item(2, "日用品、そうじ"),
            item(3, "たべもの　日用品"),
            item(4, "洗濯"),
            item(5, "キッチン"),
        )

        // 頻度: 日用品(3), 洗濯(2), キッチン(1), そうじ(1), たべもの(1)
        assertEquals(
            listOf("日用品", "洗濯", "キッチン", "そうじ", "たべもの"),
            extractAllCategories(items),
        )
    }

    @Test
    fun suggestCategoriesPrioritizesPrefixMatchesExcludesSelectedAndRespectsLimit() {
        val all = listOf("日用品", "洗濯", "洗剤", "食洗機", "食品", "浴室")
        val selected = listOf("洗濯")

        assertEquals(
            listOf("日用品", "洗剤", "食洗機"),
            suggestCategories(all, selected, input = "", limit = 3),
        )
        // "洗" -> 前方一致の「洗剤」が部分一致の「食洗機」より先に来る（「洗濯」は選択済みで除外）
        assertEquals(
            listOf("洗剤", "食洗機"),
            suggestCategories(all, selected, input = "洗"),
        )
        assertEquals(
            emptyList<String>(),
            suggestCategories(all, selected, input = "存在しない"),
        )
    }

    @Test
    fun extractAllCategoriesAggregatesFrequencyAcrossCaseDifferences() {
        val items = listOf(
            item(1, "Food"),
            item(2, "food"),
            item(3, "日用品"),
        )

        // Food と food が1件に合算されて計2回となり、1回の日用品より先に来る
        assertEquals(listOf("Food", "日用品"), extractAllCategories(items))
    }

    @Test
    fun suggestCategoriesExcludesSelectedAndMatchesCaseInsensitively() {
        val all = listOf("Food", "FastFood", "Drink")
        val selected = listOf("food")

        assertEquals(
            listOf("FastFood"),
            suggestCategories(all, selected, input = "fast"),
        )
        assertEquals(
            listOf("FastFood", "Drink"),
            suggestCategories(all, selected, input = ""),
        )
    }

    @Test
    fun addCategoryTagHandlesDuplicatesSeparatorsAndBlankInput() {
        assertEquals(
            listOf("日用品", "洗濯", "キッチン"),
            addCategoryTag(listOf("日用品", "洗濯"), " 洗濯, キッチン　日用品 "),
        )
        assertEquals(
            listOf("日用品"),
            addCategoryTag(listOf("日用品"), "  , 、 "),
        )
    }

    @Test
    fun isCategoryLengthValidEnforcesMaxLength() {
        val exact100 = "a".repeat(MAX_CATEGORY_LENGTH)
        val over101 = "a".repeat(MAX_CATEGORY_LENGTH + 1)

        assertEquals(true, isCategoryLengthValid(emptyList(), exact100))
        assertEquals(false, isCategoryLengthValid(emptyList(), over101))
        assertEquals(false, isCategoryLengthValid(listOf("a".repeat(98)), "bb"))
    }
}
