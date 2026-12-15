package org.tirasweel.kaimonologger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.ShoppingSortOrder
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutItemRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import org.tirasweel.kaimonologger.data.sortShoppingItems
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
import org.tirasweel.kaimonologger.ui.components.ConsumablePickerRow
import org.tirasweel.kaimonologger.ui.components.ConsumableSearchPicker
import org.tirasweel.kaimonologger.ui.components.SortDropdownChip
import org.tirasweel.kaimonologger.ui.components.StatusNoticeBanner
import org.tirasweel.kaimonologger.ui.components.StatusPill
import org.tirasweel.kaimonologger.ui.components.StoreFilter
import org.tirasweel.kaimonologger.ui.components.StoreFilterBar
import org.tirasweel.kaimonologger.ui.components.StoreSelectorField
import org.tirasweel.kaimonologger.ui.components.StoreTagsSelector
import org.tirasweel.kaimonologger.ui.components.UnconfiguredBanner
import org.tirasweel.kaimonologger.ui.components.filterConsumables
import org.tirasweel.kaimonologger.ui.components.matchesShoppingStoreFilter
import java.time.LocalDate

enum class ShoppingAddMode(val label: String) {
    FreeInput("自由入力"),
    FromConsumable("消耗品から選ぶ"),
}

/** State holder for the shopping list item creation dialog. */
data class AddShoppingItemFormState(
    val mode: ShoppingAddMode = ShoppingAddMode.FreeInput,
    val selectedItem: ItemDto? = null,
    val name: String = "",
    val quantity: String = "1",
    val storeName: String = "",
    val selectedTags: Set<String> = emptySet(),
    val urgent: Boolean = false,
    val note: String = "",
) {
    val canSubmit: Boolean
        get() = mode == ShoppingAddMode.FreeInput && (name.isNotBlank() || selectedItem != null)

    val isSpotItem: Boolean
        get() = selectedItem == null

    fun withName(newName: String): AddShoppingItemFormState {
        val nextSelected = if (selectedItem != null && newName != selectedItem.name) {
            null
        } else {
            selectedItem
        }
        return copy(name = newName, selectedItem = nextSelected)
    }

    fun withSelectedConsumable(item: ItemDto?): AddShoppingItemFormState {
        if (item == null) {
            return copy(selectedItem = null)
        }
        val prevDefaultStore = selectedItem?.defaultStoreName.orEmpty()
        val prevDefaultTags = selectedItem?.storeTags?.toSet().orEmpty()
        val nextStoreName = if (storeName.isBlank() || (selectedItem != null && storeName == prevDefaultStore)) {
            item.defaultStoreName.orEmpty()
        } else {
            storeName
        }
        val nextTags = if (selectedTags.isEmpty() || (selectedItem != null && selectedTags == prevDefaultTags)) {
            item.storeTags.toSet()
        } else {
            selectedTags
        }
        return copy(
            mode = ShoppingAddMode.FreeInput,
            selectedItem = item,
            name = item.name,
            storeName = nextStoreName,
            selectedTags = nextTags,
        )
    }

    fun withSpotQuery(query: String): AddShoppingItemFormState =
        copy(
            mode = ShoppingAddMode.FreeInput,
            selectedItem = null,
            name = query.trim(),
        )

    fun withMode(newMode: ShoppingAddMode): AddShoppingItemFormState =
        copy(mode = newMode)

    fun withToggledTag(tag: String): AddShoppingItemFormState =
        copy(
            selectedTags = if (tag in selectedTags) {
                selectedTags - tag
            } else {
                selectedTags + tag
            },
        )
}

/** Suggests matching registered consumables while typing a free-text shopping item name. */
fun suggestConsumablesForInput(
    consumables: List<ItemDto>,
    nameInput: String,
    selectedItem: ItemDto?,
    maxCount: Int = 5,
): List<ItemDto> {
    if (selectedItem != null || nameInput.trim().isEmpty()) return emptyList()
    return filterConsumables(consumables, nameInput).take(maxCount)
}

/** Builds initial per-item store inputs from shopping list items' targetStoreName. */
fun initialCheckoutStoreInputs(checkedItems: List<ShoppingItemDto>): Map<Int, String> =
    checkedItems.associate { it.id to it.targetStoreName.orEmpty().trim() }

/** Builds initial per-item note inputs from shopping list items' note. */
fun initialCheckoutNoteInputs(checkedItems: List<ShoppingItemDto>): Map<Int, String> =
    checkedItems.associate { it.id to it.note.trim() }

/** Resolves the initial common store name from the active store filter when filtered to a specific store. */
fun initialCheckoutDefaultStoreName(
    selectedStoreFilter: StoreFilter,
    storesById: Map<Int, StoreDto>,
): String = when (selectedStoreFilter) {
    is StoreFilter.ByStore -> storesById[selectedStoreFilter.storeId]?.name.orEmpty().trim()
    StoreFilter.All, is StoreFilter.ByTag -> ""
}

sealed interface CheckoutBatchStoreTarget {
    /** Clears per-item store so the item falls back to the common store (or unset). */
    data object ClearToCommon : CheckoutBatchStoreTarget

    /** Assigns a specific store name to tapped items. */
    data class Store(val name: String) : CheckoutBatchStoreTarget
}

/** Picks an initial batch-assign store target, preferring a store different from the common store. */
fun initialBatchStoreTarget(
    stores: List<StoreDto>,
    defaultStoreName: String,
): CheckoutBatchStoreTarget? {
    val trimmedDefault = defaultStoreName.trim()
    val preferred = stores.firstOrNull { it.name != trimmedDefault } ?: stores.firstOrNull()
    return preferred?.let { CheckoutBatchStoreTarget.Store(it.name) }
}

/**
 * Applies a batch store assignment to a single item in [currentStoreInputs].
 * Tapping an item that already has [target] toggles it back to empty (common store).
 */
fun applyBatchStoreAssignment(
    currentStoreInputs: Map<Int, String>,
    itemId: Int,
    target: CheckoutBatchStoreTarget,
): Map<Int, String> {
    val current = currentStoreInputs[itemId].orEmpty().trim()
    val next = when (target) {
        CheckoutBatchStoreTarget.ClearToCommon -> ""
        is CheckoutBatchStoreTarget.Store -> {
            val targetName = target.name.trim()
            if (targetName.isEmpty() || current == targetName) "" else targetName
        }
    }
    return currentStoreInputs + (itemId to next)
}

/** Resolves the batch store target when toggling the custom store input field. */
fun resolveBatchStoreTargetOnCustomToggle(
    currentTarget: CheckoutBatchStoreTarget?,
    nextShowCustomStore: Boolean,
    customStoreInput: String,
): CheckoutBatchStoreTarget? =
    if (nextShowCustomStore && customStoreInput.isNotBlank()) {
        CheckoutBatchStoreTarget.Store(customStoreInput.trim())
    } else {
        currentTarget
    }

/** Keeps only ASCII digits for compact numeric price input. */
fun sanitizePriceInput(raw: String): String = raw.filter { it in '0'..'9' }

/**
 * Builds batch checkout items, setting restockItem only for entries linked to a consumable master item.
 *
 * Per-item store/note inputs override shopping list defaults; explicitly clearing an inherited
 * targetStoreName or note emits the common store name or an empty string so the server does not
 * silently re-apply the shopping list value.
 */
fun buildCheckoutItemRequests(
    checkedItems: List<ShoppingItemDto>,
    priceInputs: Map<Int, String>,
    noteInputs: Map<Int, String> = emptyMap(),
    storeInputs: Map<Int, String> = emptyMap(),
    defaultStoreName: String = "",
): List<ShoppingCheckoutItemRequest> {
    val cleanedDefaultStore = defaultStoreName.trim().takeIf { it.isNotEmpty() }
    return checkedItems.map { item ->
        val resolvedStoreName = if (item.id in storeInputs) {
            val trimmedStore = storeInputs.getValue(item.id).trim()
            when {
                trimmedStore.isNotEmpty() -> trimmedStore
                !item.targetStoreName.isNullOrBlank() -> cleanedDefaultStore ?: ""
                else -> null
            }
        } else {
            null
        }
        val resolvedNote = if (item.id in noteInputs) {
            val trimmedNote = noteInputs.getValue(item.id).trim()
            when {
                trimmedNote.isNotEmpty() -> trimmedNote
                item.note.isNotBlank() -> ""
                else -> null
            }
        } else {
            null
        }
        ShoppingCheckoutItemRequest(
            shoppingId = item.id,
            price = priceInputs[item.id]?.trim()?.toIntOrNull()?.takeIf { it >= 0 },
            storeName = resolvedStoreName,
            note = resolvedNote,
            restockItem = item.itemId != null,
        )
    }
}

@Composable
fun ShoppingScreen(
    isConfigured: Boolean,
    isFromCache: Boolean,
    errorMessage: String?,
    shoppingItems: List<ShoppingItemDto>,
    showChecked: Boolean,
    consumables: List<ItemDto>,
    stores: List<StoreDto>,
    storeTags: List<StoreTagDto>,
    selectedStoreFilter: StoreFilter,
    sortOrder: ShoppingSortOrder,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onToggleShowChecked: () -> Unit,
    onSelectStoreFilter: (StoreFilter) -> Unit,
    onSelectSortOrder: (ShoppingSortOrder) -> Unit,
    onOpenStoreDetail: (Int) -> Unit,
    onToggleItemChecked: (ShoppingItemDto) -> Unit,
    onAddItem: (
        name: String?,
        itemId: Int?,
        quantity: String,
        storeName: String?,
        priority: Int,
        note: String,
        storeTags: List<String>?,
    ) -> Unit,
    onDeleteItem: (Int) -> Unit,
    onClearChecked: () -> Unit,
    onCheckoutChecked: (purchasedAt: String, defaultStoreName: String?, items: List<ShoppingCheckoutItemRequest>) -> Unit,
) {
    if (!isConfigured) {
        UnconfiguredBanner(onOpenSettings = onOpenSettings)
        return
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ShoppingItemDto?>(null) }

    val storesById = remember(stores) { stores.associateBy { it.id } }
    val storeFilteredItems = remember(shoppingItems, selectedStoreFilter, storesById) {
        shoppingItems.filter { matchesShoppingStoreFilter(it, selectedStoreFilter, storesById) }
    }
    val checkedItems = remember(storeFilteredItems) { storeFilteredItems.filter { it.isChecked } }
    val visibleItems = remember(storeFilteredItems, showChecked, sortOrder) {
        val checkedFiltered = if (showChecked) {
            storeFilteredItems
        } else {
            storeFilteredItems.filter { !it.isChecked }
        }
        sortShoppingItems(checkedFiltered, sortOrder)
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "買い物リストに追加")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            StatusNoticeBanner(
                isFromCache = isFromCache,
                errorMessage = errorMessage,
                onRetry = onRetry,
            )

            StoreFilterBar(
                stores = stores,
                storeTags = storeTags,
                selectedFilter = selectedStoreFilter,
                onSelectFilter = onSelectStoreFilter,
                onOpenStoreDetail = onOpenStoreDetail,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SortDropdownChip(
                    selected = sortOrder,
                    options = ShoppingSortOrder.entries,
                    onSelect = onSelectSortOrder,
                )
                FilterChip(
                    selected = showChecked,
                    onClick = onToggleShowChecked,
                    label = { Text("チェック済み (${checkedItems.size})") },
                )
                if (checkedItems.isNotEmpty()) {
                    Button(
                        onClick = { showCheckoutDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text("購入記録して整理")
                    }
                    OutlinedButton(
                        onClick = onClearChecked,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("チェック削除")
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "買い物リストは空です",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 2.dp,
                        bottom = 84.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(visibleItems, key = { it.id }) { item ->
                        ShoppingItemCard(
                            item = item,
                            onToggleChecked = { onToggleItemChecked(item) },
                            onRequestDelete = { deleteTarget = item },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddShoppingItemDialog(
            consumables = consumables,
            stores = stores,
            availableTags = storeTags.map { it.name },
            onConfirm = { name, itemId, qty, store, priority, note, tags ->
                onAddItem(name, itemId, qty, store, priority, note, tags)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    if (showCheckoutDialog && checkedItems.isNotEmpty()) {
        val initialCheckoutStore = remember(selectedStoreFilter, storesById) {
            initialCheckoutDefaultStoreName(selectedStoreFilter, storesById)
        }
        CheckoutDialog(
            checkedItems = checkedItems,
            stores = stores,
            initialDefaultStoreName = initialCheckoutStore,
            onConfirm = { date, storeName, items ->
                onCheckoutChecked(date, storeName, items)
                showCheckoutDialog = false
            },
            onDismiss = { showCheckoutDialog = false },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "項目の削除",
            message = "「${target.name}」を買い物リストから削除しますか？",
            onConfirm = {
                onDeleteItem(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingItemDto,
    onToggleChecked: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        tonalElevation = if (item.isChecked) 0.dp else 1.dp,
        color = if (item.isChecked) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = { onToggleChecked() },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                        color = if (item.isChecked) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.itemId == null) {
                        StatusPill(
                            label = "スポット",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    if (item.quantity.isNotBlank() && item.quantity != "1") {
                        StatusPill(
                            label = item.quantity,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.priority > 0) {
                        StatusPill(
                            label = "急ぎ",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                val subParts = buildList {
                    if (!item.targetStoreName.isNullOrBlank()) add(item.targetStoreName)
                    if (item.storeTags.isNotEmpty()) add(item.storeTags.joinToString("/"))
                    if (item.note.isNotBlank()) add(item.note)
                }
                if (subParts.isNotEmpty()) {
                    Text(
                        text = subParts.joinToString(" ・ "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "削除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AddShoppingItemDialog(
    consumables: List<ItemDto>,
    stores: List<StoreDto>,
    availableTags: List<String>,
    onConfirm: (
        name: String?,
        itemId: Int?,
        quantity: String,
        storeName: String?,
        priority: Int,
        note: String,
        storeTags: List<String>?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var form by remember { mutableStateOf(AddShoppingItemFormState()) }
    val suggestions = remember(consumables, form.name, form.selectedItem) {
        suggestConsumablesForInput(consumables, form.name, form.selectedItem)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("買い物リストに追加") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (consumables.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = form.mode == ShoppingAddMode.FreeInput,
                            onClick = { form = form.withMode(ShoppingAddMode.FreeInput) },
                            label = { Text(ShoppingAddMode.FreeInput.label) },
                        )
                        FilterChip(
                            selected = form.mode == ShoppingAddMode.FromConsumable,
                            onClick = { form = form.withMode(ShoppingAddMode.FromConsumable) },
                            label = { Text("${ShoppingAddMode.FromConsumable.label} (${consumables.size})") },
                        )
                    }
                }

                if (form.mode == ShoppingAddMode.FromConsumable && consumables.isNotEmpty()) {
                    ConsumableSearchPicker(
                        consumables = consumables,
                        selectedItem = form.selectedItem,
                        onSelect = { item -> form = form.withSelectedConsumable(item) },
                        initialQuery = if (form.selectedItem == null) form.name else "",
                        onUseQueryAsFreeText = { query -> form = form.withSpotQuery(query) },
                    )
                } else {
                    OutlinedTextField(
                        value = form.name,
                        onValueChange = { form = form.withName(it) },
                        label = { Text("品目名 *") },
                        placeholder = { Text("例: りんご、単3電池") },
                        supportingText = {
                            Text(
                                when {
                                    form.selectedItem != null -> "消耗品マスタと紐づけ済み"
                                    form.name.isNotBlank() -> "スポット品目として追加します"
                                    else -> "消耗品に未登録の品目もそのまま追加できます"
                                },
                            )
                        },
                        trailingIcon = {
                            if (form.name.isNotEmpty()) {
                                IconButton(onClick = { form = form.withName("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "品目名をクリア")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val selected = form.selectedItem
                    if (selected != null) {
                        FilterChip(
                            selected = true,
                            onClick = { form = form.withSelectedConsumable(null) },
                            label = { Text("消耗品: ${selected.name} (タップで解除)") },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "選択解除",
                                )
                            },
                        )
                    } else if (suggestions.isNotEmpty()) {
                        Text(
                            text = "登録済み消耗品と紐づける（任意）",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 120.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                suggestions.forEachIndexed { index, item ->
                                    ConsumablePickerRow(
                                        item = item,
                                        isSelected = false,
                                        onClick = { form = form.withSelectedConsumable(item) },
                                    )
                                    if (index < suggestions.lastIndex) {
                                        HorizontalDivider()
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = form.quantity,
                        onValueChange = { form = form.copy(quantity = it) },
                        label = { Text("数量") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StoreSelectorField(
                        value = form.storeName,
                        onValueChange = { form = form.copy(storeName = it) },
                        label = "特定の購入予定店（任意）",
                        stores = stores,
                    )
                    StoreTagsSelector(
                        availableTags = availableTags,
                        selectedTags = form.selectedTags,
                        onToggleTag = { tag -> form = form.withToggledTag(tag) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("急ぎで買う", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = form.urgent,
                            onCheckedChange = { form = form.copy(urgent = it) },
                        )
                    }
                    OutlinedTextField(
                        value = form.note,
                        onValueChange = { form = form.copy(note = it) },
                        label = { Text("メモ（任意）") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = form.canSubmit,
                onClick = {
                    onConfirm(
                        form.name.ifBlank { null },
                        form.selectedItem?.id,
                        form.quantity,
                        form.storeName.ifBlank { null },
                        if (form.urgent) 1 else 0,
                        form.note,
                        form.selectedTags.toList(),
                    )
                },
            ) {
                Text("追加")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}

@Composable
private fun CheckoutDialog(
    checkedItems: List<ShoppingItemDto>,
    stores: List<StoreDto>,
    initialDefaultStoreName: String,
    onConfirm: (purchasedAt: String, defaultStoreName: String?, items: List<ShoppingCheckoutItemRequest>) -> Unit,
    onDismiss: () -> Unit,
) {
    var purchasedAt by remember { mutableStateOf(LocalDate.now().toString()) }
    var showDateEditor by remember { mutableStateOf(false) }
    var defaultStoreName by remember { mutableStateOf(initialDefaultStoreName) }
    var showCustomDefaultStore by remember {
        mutableStateOf(
            stores.isEmpty() ||
                (initialDefaultStoreName.isNotBlank() && stores.none { it.name == initialDefaultStoreName }),
        )
    }
    val priceInputs = remember { mutableStateMapOf<Int, String>() }
    val noteInputs = remember {
        mutableStateMapOf<Int, String>().apply {
            putAll(initialCheckoutNoteInputs(checkedItems))
        }
    }
    val storeInputs = remember {
        mutableStateMapOf<Int, String>().apply {
            putAll(initialCheckoutStoreInputs(checkedItems))
        }
    }
    var expandedMemoItemId by remember { mutableStateOf<Int?>(null) }
    var customStoreItemId by remember { mutableStateOf<Int?>(null) }
    var batchAssignEnabled by remember { mutableStateOf(false) }
    var batchTarget by remember { mutableStateOf<CheckoutBatchStoreTarget?>(null) }
    var showCustomBatchStore by remember { mutableStateOf(false) }
    var customBatchStoreInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("購入ログへ記録 (${checkedItems.size}件)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDateEditor = !showDateEditor }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "購入日: ${purchasedAt.ifBlank { "未設定" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (showDateEditor) "閉じる" else "変更",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (showDateEditor) {
                    OutlinedTextField(
                        value = purchasedAt,
                        onValueChange = { purchasedAt = it },
                        label = { Text("購入日 (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "共通の購入店（未設定項目の補完）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (stores.isNotEmpty()) {
                        Text(
                            text = if (showCustomDefaultStore) "閉じる" else "手入力",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { showCustomDefaultStore = !showCustomDefaultStore }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
                if (stores.isNotEmpty()) {
                    val trimmedDefault = defaultStoreName.trim()
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        stores.forEach { store ->
                            val selected = trimmedDefault == store.name
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    defaultStoreName = if (selected) "" else store.name
                                    if (!selected) {
                                        showCustomDefaultStore = false
                                    }
                                },
                                label = { Text(store.name) },
                            )
                        }
                        if (trimmedDefault.isNotEmpty() && stores.none { it.name == trimmedDefault }) {
                            FilterChip(
                                selected = true,
                                onClick = { defaultStoreName = "" },
                                label = { Text(trimmedDefault) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "共通店舗をクリア",
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }
                if (showCustomDefaultStore || stores.isEmpty()) {
                    OutlinedTextField(
                        value = defaultStoreName,
                        onValueChange = { defaultStoreName = it },
                        label = { Text("共通店舗名") },
                        singleLine = true,
                        trailingIcon = {
                            if (defaultStoreName.isNotEmpty()) {
                                IconButton(onClick = { defaultStoreName = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "共通店舗をクリア")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "品目 (${checkedItems.size}件)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    if (checkedItems.size >= 2) {
                        FilterChip(
                            selected = batchAssignEnabled,
                            onClick = {
                                val nextEnabled = !batchAssignEnabled
                                batchAssignEnabled = nextEnabled
                                if (nextEnabled) {
                                    expandedMemoItemId = null
                                    customStoreItemId = null
                                    if (batchTarget == null) {
                                        batchTarget = initialBatchStoreTarget(stores, defaultStoreName)
                                    }
                                    if (stores.isEmpty()) {
                                        showCustomBatchStore = true
                                    }
                                } else {
                                    showCustomBatchStore = false
                                }
                            },
                            label = { Text("まとめて店舗割当") },
                        )
                    }
                }

                if (batchAssignEnabled) {
                    CheckoutBatchStoreBar(
                        stores = stores,
                        batchTarget = batchTarget,
                        showCustomStore = showCustomBatchStore,
                        customStoreInput = customBatchStoreInput,
                        onSelectTarget = { target ->
                            batchTarget = target
                            showCustomBatchStore = false
                        },
                        onToggleCustomStore = {
                            val nextShow = !showCustomBatchStore
                            showCustomBatchStore = nextShow
                            batchTarget = resolveBatchStoreTargetOnCustomToggle(
                                currentTarget = batchTarget,
                                nextShowCustomStore = nextShow,
                                customStoreInput = customBatchStoreInput,
                            )
                        },
                        onCustomStoreInputChange = { input ->
                            customBatchStoreInput = input
                            batchTarget = input.trim().takeIf { it.isNotEmpty() }?.let {
                                CheckoutBatchStoreTarget.Store(it)
                            }
                        },
                    )
                }

                checkedItems.forEach { item ->
                    val currentStoreInput = storeInputs[item.id].orEmpty()
                    val activeBatchTarget = if (batchAssignEnabled) batchTarget else null
                    val isBatchHighlighted = activeBatchTarget is CheckoutBatchStoreTarget.Store &&
                        currentStoreInput.trim() == activeBatchTarget.name
                    CheckoutItemCard(
                        item = item,
                        priceInput = priceInputs[item.id].orEmpty(),
                        onPriceChange = { priceInputs[item.id] = it },
                        storeInput = currentStoreInput,
                        onStoreChange = { storeInputs[item.id] = it },
                        noteInput = noteInputs[item.id].orEmpty(),
                        onNoteChange = { noteInputs[item.id] = it },
                        defaultStoreName = defaultStoreName,
                        stores = stores,
                        isMemoExpanded = expandedMemoItemId == item.id,
                        onToggleMemoExpanded = {
                            expandedMemoItemId = if (expandedMemoItemId == item.id) null else item.id
                        },
                        isCustomStoreExpanded = customStoreItemId == item.id,
                        onOpenCustomStore = { customStoreItemId = item.id },
                        onCloseCustomStore = {
                            if (customStoreItemId == item.id) {
                                customStoreItemId = null
                            }
                        },
                        batchAssignMode = batchAssignEnabled,
                        isBatchHighlighted = isBatchHighlighted,
                        onBatchTap = activeBatchTarget?.let { target ->
                            {
                                val updated = applyBatchStoreAssignment(storeInputs, item.id, target)
                                storeInputs[item.id] = updated[item.id].orEmpty()
                            }
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val checkoutItems = buildCheckoutItemRequests(
                        checkedItems = checkedItems,
                        priceInputs = priceInputs,
                        noteInputs = noteInputs,
                        storeInputs = storeInputs,
                        defaultStoreName = defaultStoreName,
                    )
                    onConfirm(purchasedAt, defaultStoreName.ifBlank { null }, checkoutItems)
                },
            ) {
                Text("記録してリストから整理")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}

@Composable
private fun CheckoutBatchStoreBar(
    stores: List<StoreDto>,
    batchTarget: CheckoutBatchStoreTarget?,
    showCustomStore: Boolean,
    customStoreInput: String,
    onSelectTarget: (CheckoutBatchStoreTarget) -> Unit,
    onToggleCustomStore: () -> Unit,
    onCustomStoreInputChange: (String) -> Unit,
) {
    val instructionText = when (batchTarget) {
        CheckoutBatchStoreTarget.ClearToCommon -> "下の品目をタップして共通店舗へ戻します"
        is CheckoutBatchStoreTarget.Store -> "「${batchTarget.name}」を割当中 — 下の品目をタップ（再タップで解除）"
        null -> "割当先の店舗を選んでから下の品目をタップ"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = instructionText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = batchTarget == CheckoutBatchStoreTarget.ClearToCommon,
                    onClick = { onSelectTarget(CheckoutBatchStoreTarget.ClearToCommon) },
                    label = { Text("共通に戻す") },
                )
                stores.forEach { store ->
                    val selected = (batchTarget as? CheckoutBatchStoreTarget.Store)?.name == store.name
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTarget(CheckoutBatchStoreTarget.Store(store.name)) },
                        label = { Text(store.name) },
                    )
                }
                FilterChip(
                    selected = showCustomStore,
                    onClick = onToggleCustomStore,
                    label = { Text("+ 新規") },
                )
            }
            if (showCustomStore) {
                OutlinedTextField(
                    value = customStoreInput,
                    onValueChange = onCustomStoreInputChange,
                    label = { Text("割当てる店舗名") },
                    singleLine = true,
                    trailingIcon = {
                        if (customStoreInput.isNotEmpty()) {
                            IconButton(onClick = { onCustomStoreInputChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "割当店舗をクリア")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CompactPriceField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "¥",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "金額",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = { onValueChange(sanitizePriceInput(it)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CheckoutItemCard(
    item: ShoppingItemDto,
    priceInput: String,
    onPriceChange: (String) -> Unit,
    storeInput: String,
    onStoreChange: (String) -> Unit,
    noteInput: String,
    onNoteChange: (String) -> Unit,
    defaultStoreName: String,
    stores: List<StoreDto>,
    isMemoExpanded: Boolean,
    onToggleMemoExpanded: () -> Unit,
    isCustomStoreExpanded: Boolean,
    onOpenCustomStore: () -> Unit,
    onCloseCustomStore: () -> Unit,
    batchAssignMode: Boolean,
    isBatchHighlighted: Boolean,
    onBatchTap: (() -> Unit)?,
) {
    val trimmedItemStore = storeInput.trim()
    val trimmedDefaultStore = defaultStoreName.trim()
    val trimmedNote = noteInput.trim()
    val hasExplicitStore = trimmedItemStore.isNotEmpty()
    val hasMemo = trimmedNote.isNotEmpty()
    var storeMenuExpanded by remember { mutableStateOf(false) }

    val storePillLabel = when {
        hasExplicitStore -> trimmedItemStore
        trimmedDefaultStore.isNotEmpty() -> "$trimmedDefaultStore (共通)"
        else -> "店舗未設定"
    }

    val cardModifier = if (onBatchTap != null) {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onBatchTap)
    } else {
        Modifier.fillMaxWidth()
    }

    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(8.dp),
        color = if (isBatchHighlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            if (isBatchHighlighted) 1.dp else 0.5.dp,
            if (isBatchHighlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.quantity.isNotBlank() && item.quantity != "1") {
                        Text(
                            text = "×${item.quantity}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.itemId == null) {
                        Text(
                            text = "スポット",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                CompactPriceField(
                    value = priceInput,
                    onValueChange = onPriceChange,
                    modifier = Modifier.width(88.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (hasExplicitStore) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            0.5.dp,
                            if (hasExplicitStore) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .widthIn(max = 148.dp)
                            .clickable {
                                if (batchAssignMode) {
                                    onBatchTap?.invoke()
                                } else {
                                    storeMenuExpanded = true
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Store,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = if (hasExplicitStore) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = storePillLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (hasExplicitStore) FontWeight.Medium else FontWeight.Normal,
                                color = if (hasExplicitStore) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (!batchAssignMode) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "購入店を変更",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = storeMenuExpanded,
                        onDismissRequest = { storeMenuExpanded = false },
                    ) {
                        if (hasExplicitStore) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (trimmedDefaultStore.isNotEmpty()) {
                                            "共通店舗を使う ($trimmedDefaultStore)"
                                        } else {
                                            "店舗を未設定にする"
                                        },
                                    )
                                },
                                onClick = {
                                    onStoreChange("")
                                    onCloseCustomStore()
                                    storeMenuExpanded = false
                                },
                            )
                        }
                        stores.forEach { store ->
                            DropdownMenuItem(
                                text = { Text(store.name) },
                                trailingIcon = if (trimmedItemStore == store.name) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "選択中",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    onStoreChange(store.name)
                                    onCloseCustomStore()
                                    storeMenuExpanded = false
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("別の店舗名を入力...") },
                            onClick = {
                                storeMenuExpanded = false
                                onOpenCustomStore()
                            },
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (hasMemo || isMemoExpanded) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onToggleMemoExpanded),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (hasMemo || isMemoExpanded) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (hasMemo) trimmedNote else "メモ",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasMemo) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (isCustomStoreExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = storeInput,
                        onValueChange = onStoreChange,
                        label = { Text("この品目の購入店") },
                        placeholder = {
                            Text(
                                if (trimmedDefaultStore.isNotEmpty()) {
                                    "空欄で共通店舗（$trimmedDefaultStore）"
                                } else {
                                    "店舗名を入力"
                                },
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onCloseCustomStore() }),
                        trailingIcon = {
                            if (storeInput.isNotEmpty()) {
                                IconButton(onClick = { onStoreChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "購入店をクリア")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onCloseCustomStore,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text("完了")
                    }
                }
            }

            if (isMemoExpanded) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = onNoteChange,
                    label = { Text("メモ（実製品名など）") },
                    placeholder = { Text("例: 明治おいしい牛乳") },
                    maxLines = 2,
                    trailingIcon = {
                        if (noteInput.isNotEmpty()) {
                            IconButton(onClick = { onNoteChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "メモをクリア")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
