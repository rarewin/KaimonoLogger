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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.ShoppingSortOrder
import org.tirasweel.kaimonologger.data.model.ConsumableStatus
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingCheckoutItemRequest
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import org.tirasweel.kaimonologger.data.sortShoppingItems
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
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
        get() = name.isNotBlank() || selectedItem != null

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
        return copy(
            mode = ShoppingAddMode.FreeInput,
            selectedItem = item,
            name = item.name,
            storeName = if (storeName.isBlank() && !item.defaultStoreName.isNullOrBlank()) {
                item.defaultStoreName
            } else {
                storeName
            },
            selectedTags = if (selectedTags.isEmpty() && item.storeTags.isNotEmpty()) {
                item.storeTags.toSet()
            } else {
                selectedTags
            },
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

/** Builds batch checkout items, setting restockItem only for entries linked to a consumable master item. */
fun buildCheckoutItemRequests(
    checkedItems: List<ShoppingItemDto>,
    priceInputs: Map<Int, String>,
): List<ShoppingCheckoutItemRequest> = checkedItems.map { item ->
    ShoppingCheckoutItemRequest(
        shoppingId = item.id,
        price = priceInputs[item.id]?.trim()?.toIntOrNull(),
        restockItem = item.itemId != null,
    )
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
        CheckoutDialog(
            checkedItems = checkedItems,
            stores = stores,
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
                                    val statusLabel = ConsumableStatus.fromApi(item.status).label
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                form = form.withSelectedConsumable(item)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            val sub = buildList {
                                                if (item.category.isNotBlank()) add(item.category)
                                                add(statusLabel)
                                                if (!item.defaultStoreName.isNullOrBlank()) {
                                                    add(item.defaultStoreName)
                                                }
                                            }.joinToString(" / ")
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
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
    onConfirm: (purchasedAt: String, defaultStoreName: String?, items: List<ShoppingCheckoutItemRequest>) -> Unit,
    onDismiss: () -> Unit,
) {
    var purchasedAt by remember { mutableStateOf(LocalDate.now().toString()) }
    var defaultStoreName by remember { mutableStateOf("") }
    val priceInputs = remember { mutableStateMapOf<Int, String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("購入ログへ記録 (${checkedItems.size}件)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = purchasedAt,
                    onValueChange = { purchasedAt = it },
                    label = { Text("購入日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                StoreSelectorField(
                    value = defaultStoreName,
                    onValueChange = { defaultStoreName = it },
                    label = "購入店（未設定項目の共通店舗）",
                    stores = stores,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("各品目の価格（円・任意）", style = MaterialTheme.typography.labelMedium)
                checkedItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium)
                            val subInfo = buildList {
                                if (!item.targetStoreName.isNullOrBlank()) add(item.targetStoreName)
                                add(if (item.itemId != null) "消耗品・在庫補充" else "スポット・履歴のみ")
                            }.joinToString(" ・ ")
                            Text(
                                text = subInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(
                            value = priceInputs[item.id] ?: "",
                            onValueChange = { priceInputs[item.id] = it },
                            label = { Text("円") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(110.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val checkoutItems = buildCheckoutItemRequests(checkedItems, priceInputs)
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
