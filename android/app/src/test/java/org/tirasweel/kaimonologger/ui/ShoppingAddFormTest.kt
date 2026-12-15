package org.tirasweel.kaimonologger.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.ui.components.StoreFilter
import org.tirasweel.kaimonologger.ui.screens.AddShoppingItemFormState
import org.tirasweel.kaimonologger.ui.screens.CheckoutBatchStoreTarget
import org.tirasweel.kaimonologger.ui.screens.ShoppingAddMode
import org.tirasweel.kaimonologger.ui.screens.applyBatchStoreAssignment
import org.tirasweel.kaimonologger.ui.screens.buildCheckoutItemRequests
import org.tirasweel.kaimonologger.ui.screens.initialBatchStoreTarget
import org.tirasweel.kaimonologger.ui.screens.initialCheckoutDefaultStoreName
import org.tirasweel.kaimonologger.ui.screens.initialCheckoutNoteInputs
import org.tirasweel.kaimonologger.ui.screens.initialCheckoutStoreInputs
import org.tirasweel.kaimonologger.ui.screens.resolveBatchStoreTargetOnCustomToggle
import org.tirasweel.kaimonologger.ui.screens.sanitizePriceInput
import org.tirasweel.kaimonologger.ui.screens.suggestConsumablesForInput

class ShoppingAddFormTest {
    private fun consumable(
        id: Int,
        name: String,
        category: String = "",
        memo: String = "",
        defaultStoreName: String? = null,
        storeTags: List<String> = emptyList(),
    ) = ItemDto(
        id = id,
        name = name,
        category = category,
        memo = memo,
        defaultStoreName = defaultStoreName,
        storeTags = storeTags,
        createdAt = "2026-12-01T00:00:00+09:00",
        updatedAt = "2026-12-01T00:00:00+09:00",
    )

    @Test
    fun initialStateIsFreeInputAndNotSubmittable() {
        val state = AddShoppingItemFormState()
        assertEquals(ShoppingAddMode.FreeInput, state.mode)
        assertFalse(state.canSubmit)
        assertTrue(state.isSpotItem)
        assertNull(state.selectedItem)
    }

    @Test
    fun freeTextInputEnablesSpotSubmissionUnlessBlank() {
        val blank = AddShoppingItemFormState().withName("   ")
        assertFalse(blank.canSubmit)
        assertTrue(blank.isSpotItem)

        val valid = blank.withName("りんご")
        assertTrue(valid.canSubmit)
        assertTrue(valid.isSpotItem)
        assertEquals("りんご", valid.name)
    }

    @Test
    fun selectingConsumableFillsDefaultsAndReturnsToFreeInput() {
        val detergent = consumable(
            id = 10,
            name = "洗濯洗剤",
            defaultStoreName = "ドラッグストアA",
            storeTags = listOf("ドラッグストア", "スーパー"),
        )
        val state = AddShoppingItemFormState()
            .withMode(ShoppingAddMode.FromConsumable)
            .withSelectedConsumable(detergent)

        assertEquals(ShoppingAddMode.FreeInput, state.mode)
        assertEquals(detergent, state.selectedItem)
        assertEquals("洗濯洗剤", state.name)
        assertEquals("ドラッグストアA", state.storeName)
        assertEquals(setOf("ドラッグストア", "スーパー"), state.selectedTags)
        assertTrue(state.canSubmit)
        assertFalse(state.isSpotItem)
    }

    @Test
    fun selectingConsumableDoesNotOverwriteExistingStoreOrTags() {
        val detergent = consumable(
            id = 10,
            name = "洗濯洗剤",
            defaultStoreName = "ドラッグストアA",
            storeTags = listOf("ドラッグストア"),
        )
        val initial = AddShoppingItemFormState(
            storeName = "近所のスーパー",
            selectedTags = setOf("スーパー"),
        )
        val updated = initial.withSelectedConsumable(detergent)

        assertEquals("近所のスーパー", updated.storeName)
        assertEquals(setOf("スーパー"), updated.selectedTags)
    }

    @Test
    fun editingNameAfterSelectingConsumableUnlinksIntoSpotItem() {
        val detergent = consumable(id = 10, name = "洗濯洗剤")
        val selected = AddShoppingItemFormState().withSelectedConsumable(detergent)
        assertFalse(selected.isSpotItem)

        // Keeping exact name preserves link
        val unchanged = selected.withName("洗濯洗剤")
        assertEquals(detergent, unchanged.selectedItem)

        // Editing name clears selectedItem so it becomes a spot item
        val edited = selected.withName("洗濯洗剤（特大）")
        assertNull(edited.selectedItem)
        assertTrue(edited.isSpotItem)
        assertTrue(edited.canSubmit)
        assertEquals("洗濯洗剤（特大）", edited.name)
    }

    @Test
    fun clearingSelectedConsumableKeepsNameAsSpotItem() {
        val detergent = consumable(id = 10, name = "洗濯洗剤")
        val selected = AddShoppingItemFormState().withSelectedConsumable(detergent)
        val cleared = selected.withSelectedConsumable(null)

        assertNull(cleared.selectedItem)
        assertEquals("洗濯洗剤", cleared.name)
        assertTrue(cleared.isSpotItem)
        assertTrue(cleared.canSubmit)
    }

    @Test
    fun withSpotQueryTrimsQueryAndSwitchesToFreeInput() {
        val detergent = consumable(id = 10, name = "洗濯洗剤")
        val state = AddShoppingItemFormState()
            .withMode(ShoppingAddMode.FromConsumable)
            .withSelectedConsumable(detergent)
            .withMode(ShoppingAddMode.FromConsumable)
            .withSpotQuery("  単3電池  ")

        assertEquals(ShoppingAddMode.FreeInput, state.mode)
        assertNull(state.selectedItem)
        assertEquals("単3電池", state.name)
        assertTrue(state.isSpotItem)
        assertTrue(state.canSubmit)
    }

    @Test
    fun suggestConsumablesRespectsBlankSelectedAndLimit() {
        val items = listOf(
            consumable(id = 1, name = "洗濯洗剤A", category = "洗濯"),
            consumable(id = 2, name = "洗濯洗剤B", category = "洗濯"),
            consumable(id = 3, name = "洗濯ネット", category = "洗濯"),
            consumable(id = 4, name = "食洗機洗剤", memo = "詰め替え"),
            consumable(id = 5, name = "トイレ洗剤", category = "掃除"),
            consumable(id = 6, name = "風呂洗剤", category = "掃除"),
            consumable(id = 7, name = "ティッシュ", category = "日用品"),
        )

        assertTrue(suggestConsumablesForInput(items, "", null).isEmpty())
        assertTrue(suggestConsumablesForInput(items, "   ", null).isEmpty())
        assertTrue(suggestConsumablesForInput(items, "洗剤", items.first()).isEmpty())

        val limited = suggestConsumablesForInput(items, "洗剤", null, maxCount = 3)
        assertEquals(listOf(1, 2, 4), limited.map { it.id })

        val byCategory = suggestConsumablesForInput(items, "洗濯", null)
        assertEquals(listOf(1, 2, 3), byCategory.map { it.id })

        val byMemo = suggestConsumablesForInput(items, "詰め替え", null)
        assertEquals(listOf(4), byMemo.map { it.id })

        assertTrue(suggestConsumablesForInput(items, "りんご", null).isEmpty())
    }

    @Test
    fun canSubmitIsFalseWhileInFromConsumableMode() {
        val state = AddShoppingItemFormState()
            .withName("りんご")
            .withMode(ShoppingAddMode.FromConsumable)

        assertFalse(state.canSubmit)
        assertTrue(state.withMode(ShoppingAddMode.FreeInput).canSubmit)
    }

    @Test
    fun reselectingConsumableUpdatesUnmodifiedDefaultsAndClearsWhenAbsent() {
        val itemA = consumable(
            id = 1,
            name = "洗濯洗剤",
            defaultStoreName = "ドラッグストアA",
            storeTags = listOf("ドラッグストア"),
        )
        val itemB = consumable(
            id = 2,
            name = "食パン",
            defaultStoreName = "スーパーB",
            storeTags = listOf("スーパー"),
        )
        val itemC = consumable(
            id = 3,
            name = "輪ゴム",
            defaultStoreName = null,
            storeTags = emptyList(),
        )

        val selectedA = AddShoppingItemFormState().withSelectedConsumable(itemA)
        assertEquals("ドラッグストアA", selectedA.storeName)
        assertEquals(setOf("ドラッグストア"), selectedA.selectedTags)

        val selectedB = selectedA.withSelectedConsumable(itemB)
        assertEquals("スーパーB", selectedB.storeName)
        assertEquals(setOf("スーパー"), selectedB.selectedTags)

        val selectedC = selectedB.withSelectedConsumable(itemC)
        assertEquals("", selectedC.storeName)
        assertTrue(selectedC.selectedTags.isEmpty())
    }

    @Test
    fun reselectingConsumablePreservesManuallyEditedStoreOrTags() {
        val itemA = consumable(
            id = 1,
            name = "洗濯洗剤",
            defaultStoreName = "ドラッグストアA",
            storeTags = listOf("ドラッグストア"),
        )
        val itemB = consumable(
            id = 2,
            name = "食パン",
            defaultStoreName = "スーパーB",
            storeTags = listOf("スーパー"),
        )

        val editedStore = AddShoppingItemFormState()
            .withSelectedConsumable(itemA)
            .copy(storeName = "お気に入りの店")
        val reselected = editedStore.withSelectedConsumable(itemB)

        assertEquals("お気に入りの店", reselected.storeName)
        assertEquals(setOf("スーパー"), reselected.selectedTags)
    }

    @Test
    fun buildCheckoutItemRequestsSetsRestockOnlyForConsumables() {
        val linked = ShoppingItemDto(
            id = 1,
            itemId = 42,
            itemName = "牛乳",
            name = "牛乳",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val spot = ShoppingItemDto(
            id = 2,
            itemId = null,
            itemName = null,
            name = "りんご",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val freeSpot = ShoppingItemDto(
            id = 3,
            itemId = null,
            itemName = null,
            name = "レジ袋",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val negativeSpot = ShoppingItemDto(
            id = 4,
            itemId = null,
            itemName = null,
            name = "電池",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )

        val requests = buildCheckoutItemRequests(
            checkedItems = listOf(linked, spot, freeSpot, negativeSpot),
            priceInputs = mapOf(1 to " 218 ", 2 to "abc", 3 to "0", 4 to "-100"),
        )

        assertEquals(4, requests.size)
        assertEquals(1, requests[0].shoppingId)
        assertEquals(218, requests[0].price)
        assertTrue(requests[0].restockItem)

        assertEquals(2, requests[1].shoppingId)
        assertNull(requests[1].price)
        assertFalse(requests[1].restockItem)

        assertEquals(3, requests[2].shoppingId)
        assertEquals(0, requests[2].price)
        assertFalse(requests[2].restockItem)

        assertEquals(4, requests[3].shoppingId)
        assertNull(requests[3].price)
        assertFalse(requests[3].restockItem)
    }

    @Test
    fun initialCheckoutInputsInheritTargetStoreAndNote() {
        val items = listOf(
            ShoppingItemDto(
                id = 1,
                name = "牛乳",
                targetStoreName = "  スーパーA  ",
                note = "  特売品  ",
                isChecked = true,
                createdAt = "2026-12-01T00:00:00+09:00",
            ),
            ShoppingItemDto(
                id = 2,
                name = "りんご",
                targetStoreName = null,
                note = "",
                isChecked = true,
                createdAt = "2026-12-01T00:00:00+09:00",
            ),
        )

        val stores = initialCheckoutStoreInputs(items)
        val notes = initialCheckoutNoteInputs(items)

        assertEquals(mapOf(1 to "スーパーA", 2 to ""), stores)
        assertEquals(mapOf(1 to "特売品", 2 to ""), notes)
    }

    @Test
    fun initialCheckoutDefaultStoreNameResolvesOnlySpecificStoreFilter() {
        val storesById = mapOf(
            10 to StoreDto(
                id = 10,
                name = "  マツキヨ  ",
                createdAt = "2026-12-01T00:00:00+09:00",
            ),
        )

        assertEquals("", initialCheckoutDefaultStoreName(StoreFilter.All, storesById))
        assertEquals("", initialCheckoutDefaultStoreName(StoreFilter.ByTag("ドラッグストア"), storesById))
        assertEquals("マツキヨ", initialCheckoutDefaultStoreName(StoreFilter.ByStore(10), storesById))
        assertEquals("", initialCheckoutDefaultStoreName(StoreFilter.ByStore(999), storesById))
    }

    @Test
    fun buildCheckoutItemRequestsHandlesPerItemStoresAndCommonFallback() {
        val noTargetA = ShoppingItemDto(
            id = 1,
            name = "りんご",
            targetStoreName = null,
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val noTargetB = ShoppingItemDto(
            id = 2,
            name = "洗剤",
            targetStoreName = null,
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val withTargetUnchanged = ShoppingItemDto(
            id = 3,
            name = "牛乳",
            targetStoreName = "スーパーA",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val withTargetOverridden = ShoppingItemDto(
            id = 4,
            name = "電池",
            targetStoreName = "スーパーA",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val withTargetCleared = ShoppingItemDto(
            id = 5,
            name = "ティッシュ",
            targetStoreName = "スーパーA",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )

        val requestsWithCommon = buildCheckoutItemRequests(
            checkedItems = listOf(
                noTargetA,
                noTargetB,
                withTargetUnchanged,
                withTargetOverridden,
                withTargetCleared,
            ),
            priceInputs = emptyMap(),
            storeInputs = mapOf(
                1 to "",
                2 to "  ドラッグストアB  ",
                3 to "スーパーA",
                4 to "ドンキ",
                5 to "   ",
            ),
            defaultStoreName = " イオン ",
        )

        assertNull(requestsWithCommon[0].storeName)
        assertEquals("ドラッグストアB", requestsWithCommon[1].storeName)
        assertEquals("スーパーA", requestsWithCommon[2].storeName)
        assertEquals("ドンキ", requestsWithCommon[3].storeName)
        assertEquals("イオン", requestsWithCommon[4].storeName)

        val clearedWithoutCommon = buildCheckoutItemRequests(
            checkedItems = listOf(withTargetCleared),
            priceInputs = emptyMap(),
            storeInputs = mapOf(5 to ""),
            defaultStoreName = "",
        )
        assertEquals("", clearedWithoutCommon[0].storeName)
    }

    @Test
    fun buildCheckoutItemRequestsHandlesPerItemNotesAndExplicitClear() {
        val noNoteUnchanged = ShoppingItemDto(
            id = 1,
            name = "りんご",
            note = "",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val noNoteEntered = ShoppingItemDto(
            id = 2,
            name = "牛乳",
            note = "",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val withNoteEdited = ShoppingItemDto(
            id = 3,
            name = "洗剤",
            note = "特売なら買う",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )
        val withNoteCleared = ShoppingItemDto(
            id = 4,
            name = "電池",
            note = "特売なら買う",
            isChecked = true,
            createdAt = "2026-12-01T00:00:00+09:00",
        )

        val requests = buildCheckoutItemRequests(
            checkedItems = listOf(noNoteUnchanged, noNoteEntered, withNoteEdited, withNoteCleared),
            priceInputs = emptyMap(),
            noteInputs = mapOf(
                1 to "",
                2 to "  森永おいしい牛乳  ",
                3 to "明治おいしい牛乳",
                4 to "   ",
            ),
        )

        assertNull(requests[0].note)
        assertEquals("森永おいしい牛乳", requests[1].note)
        assertEquals("明治おいしい牛乳", requests[2].note)
        assertEquals("", requests[3].note)
    }

    @Test
    fun initialBatchStoreTargetPrefersDifferentStoreFromCommon() {
        val aeon = StoreDto(id = 1, name = "イオン", createdAt = "2026-12-01T00:00:00+09:00")
        val matsukiyo = StoreDto(id = 2, name = "マツキヨ", createdAt = "2026-12-01T00:00:00+09:00")

        assertEquals(
            CheckoutBatchStoreTarget.Store("マツキヨ"),
            initialBatchStoreTarget(listOf(aeon, matsukiyo), "イオン"),
        )
        assertEquals(
            CheckoutBatchStoreTarget.Store("イオン"),
            initialBatchStoreTarget(listOf(aeon, matsukiyo), ""),
        )
        assertEquals(
            CheckoutBatchStoreTarget.Store("イオン"),
            initialBatchStoreTarget(listOf(aeon), "イオン"),
        )
        assertNull(initialBatchStoreTarget(emptyList(), ""))
    }

    @Test
    fun applyBatchStoreAssignmentSetsTogglesAndClears() {
        val initial = mapOf(1 to "", 2 to "イオン", 3 to "マツキヨ")

        val assigned = applyBatchStoreAssignment(
            initial,
            itemId = 1,
            target = CheckoutBatchStoreTarget.Store("マツキヨ"),
        )
        assertEquals("マツキヨ", assigned[1])

        val overwritten = applyBatchStoreAssignment(
            assigned,
            itemId = 2,
            target = CheckoutBatchStoreTarget.Store("マツキヨ"),
        )
        assertEquals("マツキヨ", overwritten[2])

        val toggledOff = applyBatchStoreAssignment(
            overwritten,
            itemId = 3,
            target = CheckoutBatchStoreTarget.Store("マツキヨ"),
        )
        assertEquals("", toggledOff[3])

        val clearedToCommon = applyBatchStoreAssignment(
            overwritten,
            itemId = 2,
            target = CheckoutBatchStoreTarget.ClearToCommon,
        )
        assertEquals("", clearedToCommon[2])

        val clearedByBlankStore = applyBatchStoreAssignment(
            overwritten,
            itemId = 2,
            target = CheckoutBatchStoreTarget.Store("   "),
        )
        assertEquals("", clearedByBlankStore[2])
    }

    @Test
    fun resolveBatchStoreTargetOnCustomToggleAppliesExistingInputWhenReenabled() {
        val existing = CheckoutBatchStoreTarget.Store("イオン")

        assertEquals(
            CheckoutBatchStoreTarget.Store("カインズ"),
            resolveBatchStoreTargetOnCustomToggle(
                currentTarget = existing,
                nextShowCustomStore = true,
                customStoreInput = "  カインズ  ",
            ),
        )
        assertEquals(
            existing,
            resolveBatchStoreTargetOnCustomToggle(
                currentTarget = existing,
                nextShowCustomStore = true,
                customStoreInput = "   ",
            ),
        )
        assertEquals(
            existing,
            resolveBatchStoreTargetOnCustomToggle(
                currentTarget = existing,
                nextShowCustomStore = false,
                customStoreInput = "カインズ",
            ),
        )
    }

    @Test
    fun sanitizePriceInputKeepsOnlyDigits() {
        assertEquals("1280", sanitizePriceInput("¥1,280円"))
        assertEquals("298", sanitizePriceInput(" 298 "))
        assertEquals("100", sanitizePriceInput("-100"))
        assertEquals("", sanitizePriceInput("abc"))
        assertEquals("", sanitizePriceInput(""))
    }
}
