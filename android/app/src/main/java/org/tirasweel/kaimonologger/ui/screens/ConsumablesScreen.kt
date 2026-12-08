package org.tirasweel.kaimonologger.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.model.ConsumableStatus
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
import org.tirasweel.kaimonologger.ui.components.RecordPurchaseDialog
import org.tirasweel.kaimonologger.ui.components.StatusNoticeBanner
import org.tirasweel.kaimonologger.ui.components.StoreFilter
import org.tirasweel.kaimonologger.ui.components.StoreFilterBar
import org.tirasweel.kaimonologger.ui.components.StoreSelectorField
import org.tirasweel.kaimonologger.ui.components.StoreTagsSelector
import org.tirasweel.kaimonologger.ui.components.UnconfiguredBanner
import org.tirasweel.kaimonologger.ui.components.filterConsumables
import org.tirasweel.kaimonologger.ui.components.matchesItemStoreFilter

@Composable
fun ConsumablesScreen(
    isConfigured: Boolean,
    isFromCache: Boolean,
    errorMessage: String?,
    items: List<ItemDto>,
    selectedStatusFilter: String?,
    selectedStoreFilter: StoreFilter,
    stores: List<StoreDto>,
    storeTags: List<StoreTagDto>,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onSelectStatusFilter: (String?) -> Unit,
    onSelectStoreFilter: (StoreFilter) -> Unit,
    onOpenDetail: (Int) -> Unit,
    onCreateItem: (
        name: String,
        category: String,
        status: String,
        remainingNote: String,
        estimatedRunoutDate: String?,
        typicalCycleDays: Int?,
        defaultStoreName: String?,
        memo: String,
        storeTags: List<String>,
    ) -> Unit,
    onUpdateStock: (itemId: Int, status: String, remainingNote: String, estimatedRunoutDate: String?) -> Unit,
    onAddToShopping: (ItemDto) -> Unit,
    onRecordPurchase: (
        itemId: Int?,
        itemName: String?,
        purchasedAt: String,
        price: Int?,
        quantity: String,
        storeName: String?,
        note: String,
        restockItem: Boolean,
    ) -> Unit,
    onDeleteItem: (Int) -> Unit,
) {
    if (!isConfigured) {
        UnconfiguredBanner(onOpenSettings = onOpenSettings)
        return
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var stockEditTarget by remember { mutableStateOf<ItemDto?>(null) }
    var purchaseTarget by remember { mutableStateOf<ItemDto?>(null) }
    var deleteTarget by remember { mutableStateOf<ItemDto?>(null) }

    val storesById = remember(stores) { stores.associateBy { it.id } }
    val filteredItems = remember(items, selectedStatusFilter, selectedStoreFilter, storesById, searchQuery) {
        val statusFiltered = if (selectedStatusFilter == null) {
            items.filter { it.status != ConsumableStatus.Archived.apiValue }
        } else {
            items.filter { it.status == selectedStatusFilter }
        }
        val storeFiltered = statusFiltered.filter {
            matchesItemStoreFilter(it, selectedStoreFilter, storesById)
        }
        filterConsumables(storeFiltered, searchQuery)
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "消耗品を登録")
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
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("消耗品を検索（名前・カテゴリ・メモ）") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "検索クリア")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedStatusFilter == null,
                    onClick = { onSelectStatusFilter(null) },
                    label = { Text("すべて") },
                )
                ConsumableStatus.activeOptions.forEach { st ->
                    FilterChip(
                        selected = selectedStatusFilter == st.apiValue,
                        onClick = { onSelectStatusFilter(st.apiValue) },
                        label = { Text(st.label) },
                    )
                }
            }

            if (filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "該当する消耗品がありません",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 88.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        ConsumableCard(
                            item = item,
                            onOpenDetail = { onOpenDetail(item.id) },
                            onAddToShopping = { onAddToShopping(item) },
                            onEditStock = { stockEditTarget = item },
                            onRecordPurchase = { purchaseTarget = item },
                            onDelete = { deleteTarget = item },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateConsumableDialog(
            stores = stores,
            availableTags = storeTags.map { it.name },
            onConfirm = { name, cat, st, note, runout, cycle, store, memo, tags ->
                onCreateItem(name, cat, st, note, runout, cycle, store, memo, tags)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    stockEditTarget?.let { target ->
        UpdateStockDialog(
            item = target,
            onConfirm = { status, note, runout ->
                onUpdateStock(target.id, status, note, runout)
                stockEditTarget = null
            },
            onDismiss = { stockEditTarget = null },
        )
    }

    purchaseTarget?.let { target ->
        RecordPurchaseDialog(
            initialItem = target,
            consumables = items,
            stores = stores,
            onConfirm = { itemId, itemName, date, price, qty, store, note, restock ->
                onRecordPurchase(itemId, itemName, date, price, qty, store, note, restock)
                purchaseTarget = null
            },
            onDismiss = { purchaseTarget = null },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "消耗品の削除",
            message = "「${target.name}」を削除しますか？（購入履歴は残ります）",
            onConfirm = {
                onDeleteItem(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun ConsumableCard(
    item: ItemDto,
    onOpenDetail: () -> Unit,
    onAddToShopping: () -> Unit,
    onEditStock: () -> Unit,
    onRecordPurchase: () -> Unit,
    onDelete: () -> Unit,
) {
    val status = ConsumableStatus.fromApi(item.status)
    val badgeBg = when (status) {
        ConsumableStatus.OutOfStock -> MaterialTheme.colorScheme.errorContainer
        ConsumableStatus.Low -> MaterialTheme.colorScheme.tertiaryContainer
        ConsumableStatus.InStock -> MaterialTheme.colorScheme.primaryContainer
        ConsumableStatus.Archived -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when (status) {
        ConsumableStatus.OutOfStock -> MaterialTheme.colorScheme.onErrorContainer
        ConsumableStatus.Low -> MaterialTheme.colorScheme.onTertiaryContainer
        ConsumableStatus.InStock -> MaterialTheme.colorScheme.onPrimaryContainer
        ConsumableStatus.Archived -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        onClick = onOpenDetail,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (item.category.isNotBlank()) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Badge(containerColor = badgeBg, contentColor = badgeFg) {
                    Text(status.label)
                }
            }

            if (item.remainingNote.isNotBlank()) {
                Text(
                    text = "残量メモ: ${item.remainingNote}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            val scheduleParts = buildList {
                if (!item.currentStartedAt.isNullOrBlank()) {
                    add("使用中: ${item.currentStartedAt}〜")
                }
                if (!item.estimatedRunoutDate.isNullOrBlank()) {
                    add("予想切れ日: ${item.estimatedRunoutDate}")
                }
                if (item.averageCycleDays != null) {
                    add("実績平均: ${item.averageCycleDays}日")
                } else if (item.typicalCycleDays != null) {
                    add("目安: ${item.typicalCycleDays}日")
                }
            }
            if (scheduleParts.isNotEmpty()) {
                Text(
                    text = scheduleParts.joinToString(" / "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.storeTags.isNotEmpty() || !item.defaultStoreName.isNullOrBlank()) {
                val storeInfo = buildList {
                    if (!item.defaultStoreName.isNullOrBlank()) add("定番店: ${item.defaultStoreName}")
                    if (item.storeTags.isNotEmpty()) add("種類: ${item.storeTags.joinToString(", ")}")
                }.joinToString(" / ")
                Text(
                    text = storeInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (!item.lastPurchasedAt.isNullOrBlank()) {
                val priceText = item.lastPrice?.let { "${it}円" } ?: "価格未記録"
                val storeText = item.lastStoreName?.let { " @ $it" } ?: ""
                Text(
                    text = "前回購入: ${item.lastPurchasedAt} ($priceText$storeText)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = onOpenDetail) { Text("詳細") }
                TextButton(onClick = onAddToShopping) { Text("買い物へ") }
                TextButton(onClick = onEditStock) { Text("残量更新") }
                TextButton(onClick = onRecordPurchase) { Text("購入記録") }
                TextButton(onClick = onDelete) {
                    Text("削除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CreateConsumableDialog(
    stores: List<StoreDto>,
    availableTags: List<String>,
    onConfirm: (
        name: String,
        category: String,
        status: String,
        remainingNote: String,
        estimatedRunoutDate: String?,
        typicalCycleDays: Int?,
        defaultStoreName: String?,
        memo: String,
        storeTags: List<String>,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(ConsumableStatus.InStock) }
    var remainingNote by remember { mutableStateOf("") }
    var runoutDate by remember { mutableStateOf("") }
    var cycleDaysText by remember { mutableStateOf("") }
    var defaultStore by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var memo by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("消耗品を登録") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("品目名 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("カテゴリ（任意）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("在庫状態", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsumableStatus.activeOptions.forEach { option ->
                        FilterChip(
                            selected = status == option,
                            onClick = { status = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = remainingNote,
                    onValueChange = { remainingNote = it },
                    label = { Text("残量メモ（例: あと1週間）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = runoutDate,
                    onValueChange = { runoutDate = it },
                    label = { Text("無くなりそうな予想日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cycleDaysText,
                    onValueChange = { cycleDaysText = it },
                    label = { Text("標準消費サイクル（日数・任意）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                StoreSelectorField(
                    value = defaultStore,
                    onValueChange = { defaultStore = it },
                    label = "特定の定番店（任意）",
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
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("メモ（任意）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onConfirm(
                        name,
                        category,
                        status.apiValue,
                        remainingNote,
                        runoutDate.ifBlank { null },
                        cycleDaysText.trim().toIntOrNull()?.takeIf { it > 0 },
                        defaultStore.ifBlank { null },
                        memo,
                        selectedTags.toList(),
                    )
                },
            ) {
                Text("登録")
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
private fun UpdateStockDialog(
    item: ItemDto,
    onConfirm: (status: String, remainingNote: String, estimatedRunoutDate: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var status by remember { mutableStateOf(ConsumableStatus.fromApi(item.status)) }
    var remainingNote by remember { mutableStateOf(item.remainingNote) }
    var runoutDate by remember { mutableStateOf(item.estimatedRunoutDate.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${item.name} の残量更新") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsumableStatus.activeOptions.forEach { option ->
                        FilterChip(
                            selected = status == option,
                            onClick = { status = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = remainingNote,
                    onValueChange = { remainingNote = it },
                    label = { Text("残量メモ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = runoutDate,
                    onValueChange = { runoutDate = it },
                    label = { Text("無くなりそうな予想日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        status.apiValue,
                        remainingNote,
                        runoutDate.ifBlank { null },
                    )
                },
            ) {
                Text("更新")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}
