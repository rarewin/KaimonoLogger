package org.tirasweel.kaimonologger.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import org.tirasweel.kaimonologger.ui.components.matchesShoppingStoreFilter
import java.time.LocalDate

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
    var selectedItem by remember { mutableStateOf<ItemDto?>(null) }
    var name by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var storeName by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var urgent by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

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
                ConsumableSearchPicker(
                    consumables = consumables,
                    selectedItem = selectedItem,
                    onSelect = { item ->
                        selectedItem = item
                        if (item != null) {
                            name = item.name
                            if (storeName.isBlank() && !item.defaultStoreName.isNullOrBlank()) {
                                storeName = item.defaultStoreName
                            }
                            if (selectedTags.isEmpty() && item.storeTags.isNotEmpty()) {
                                selectedTags = item.storeTags.toSet()
                            }
                        }
                    },
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (selectedItem != null && it != selectedItem?.name) {
                            selectedItem = null
                        }
                    },
                    label = { Text("品目名 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("数量") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                StoreSelectorField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = "特定の購入予定店（任意）",
                    stores = stores,
                )
                StoreTagsSelector(
                    availableTags = availableTags,
                    selectedTags = selectedTags,
                    onToggleTag = { tag ->
                        selectedTags = if (tag in selectedTags) {
                            selectedTags - tag
                        } else {
                            selectedTags + tag
                        }
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("急ぎで買う", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = urgent, onCheckedChange = { urgent = it })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("メモ（任意）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() || selectedItem != null,
                onClick = {
                    onConfirm(
                        name.ifBlank { null },
                        selectedItem?.id,
                        quantity,
                        storeName.ifBlank { null },
                        if (urgent) 1 else 0,
                        note,
                        selectedTags.toList(),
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
                            if (!item.targetStoreName.isNullOrBlank()) {
                                Text(
                                    text = item.targetStoreName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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
                    val checkoutItems = checkedItems.map { item ->
                        ShoppingCheckoutItemRequest(
                            shoppingId = item.id,
                            price = priceInputs[item.id]?.trim()?.toIntOrNull(),
                            restockItem = true,
                        )
                    }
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
