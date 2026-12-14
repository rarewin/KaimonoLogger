package org.tirasweel.kaimonologger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.ConsumableSortOrder
import org.tirasweel.kaimonologger.data.extractAllCategories
import org.tirasweel.kaimonologger.data.finalizeCategories
import org.tirasweel.kaimonologger.data.isCategoryLengthValid
import org.tirasweel.kaimonologger.data.model.ConsumableStatus
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import org.tirasweel.kaimonologger.data.parseCategories
import org.tirasweel.kaimonologger.data.sortConsumables
import org.tirasweel.kaimonologger.ui.components.CategoryTagInputField
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
import org.tirasweel.kaimonologger.ui.components.RecordPurchaseDialog
import org.tirasweel.kaimonologger.ui.components.SortDropdownChip
import org.tirasweel.kaimonologger.ui.components.StatusNoticeBanner
import org.tirasweel.kaimonologger.ui.components.StatusPill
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
    sortOrder: ConsumableSortOrder,
    stores: List<StoreDto>,
    storeTags: List<StoreTagDto>,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onSelectStatusFilter: (String?) -> Unit,
    onSelectStoreFilter: (StoreFilter) -> Unit,
    onSelectSortOrder: (ConsumableSortOrder) -> Unit,
    onOpenStoreDetail: (Int) -> Unit,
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
    val filteredItems = remember(
        items,
        selectedStatusFilter,
        selectedStoreFilter,
        storesById,
        searchQuery,
        sortOrder,
    ) {
        val statusFiltered = if (selectedStatusFilter == null) {
            items.filter { it.status != ConsumableStatus.Archived.apiValue }
        } else {
            items.filter { it.status == selectedStatusFilter }
        }
        val storeFiltered = statusFiltered.filter {
            matchesItemStoreFilter(it, selectedStoreFilter, storesById)
        }
        sortConsumables(filterConsumables(storeFiltered, searchQuery), sortOrder)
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
                onOpenStoreDetail = onOpenStoreDetail,
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("消耗品を検索（名前・カテゴリ・メモ）") },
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
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SortDropdownChip(
                    selected = sortOrder,
                    options = ConsumableSortOrder.entries,
                    onSelect = onSelectSortOrder,
                )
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
                        start = 12.dp,
                        end = 12.dp,
                        top = 2.dp,
                        bottom = 84.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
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
        val allCategories = remember(items) { extractAllCategories(items) }
        CreateConsumableDialog(
            stores = stores,
            availableTags = storeTags.map { it.name },
            allCategories = allCategories,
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

    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpenDetail,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 1.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val categoryLabel = remember(item.category) {
                        parseCategories(item.category).joinToString("・")
                    }
                    if (categoryLabel.isNotEmpty()) {
                        Text(
                            text = categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 120.dp),
                        )
                    }
                    StatusPill(
                        label = status.label,
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                    )
                }

                IconButton(
                    onClick = onAddToShopping,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AddShoppingCart,
                        contentDescription = "買い物へ追加",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "メニュー",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("詳細を見る") },
                            onClick = {
                                menuExpanded = false
                                onOpenDetail()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("残量更新") },
                            onClick = {
                                menuExpanded = false
                                onEditStock()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("購入記録") },
                            onClick = {
                                menuExpanded = false
                                onRecordPurchase()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("削除", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            val statusMeta = buildList {
                if (item.remainingNote.isNotBlank()) add(item.remainingNote)
                if (!item.currentStartedAt.isNullOrBlank()) add("使用中 ${item.currentStartedAt}〜")
                if (!item.estimatedRunoutDate.isNullOrBlank()) add("切れ予想 ${item.estimatedRunoutDate}")
                if (item.averageCycleDays != null) {
                    add("平均${item.averageCycleDays}日")
                } else if (item.typicalCycleDays != null) {
                    add("目安${item.typicalCycleDays}日")
                }
            }
            if (statusMeta.isNotEmpty()) {
                Text(
                    text = statusMeta.joinToString(" ・ "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }

            val bottomMeta = buildList {
                if (!item.lastPurchasedAt.isNullOrBlank()) {
                    val priceText = item.lastPrice?.let { "¥$it" } ?: "-"
                    val storeText = item.lastStoreName?.let { "@$it" } ?: ""
                    add("前回 ${item.lastPurchasedAt} $priceText$storeText")
                }
                if (!item.defaultStoreName.isNullOrBlank()) add("定番:${item.defaultStoreName}")
                if (item.storeTags.isNotEmpty()) add(item.storeTags.joinToString("/"))
            }
            if (bottomMeta.isNotEmpty()) {
                Text(
                    text = bottomMeta.joinToString(" ・ "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun CreateConsumableDialog(
    stores: List<StoreDto>,
    availableTags: List<String>,
    allCategories: List<String>,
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
    var selectedCategories by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingCategory by remember { mutableStateOf("") }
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
                CategoryTagInputField(
                    selectedCategories = selectedCategories,
                    pendingInput = pendingCategory,
                    allCategories = allCategories,
                    onSelectedCategoriesChange = { selectedCategories = it },
                    onPendingInputChange = { pendingCategory = it },
                    label = "カテゴリ（任意・カンマ/スペース区切りで複数可）",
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
                enabled = name.isNotBlank() && isCategoryLengthValid(selectedCategories, pendingCategory),
                onClick = {
                    onConfirm(
                        name,
                        finalizeCategories(selectedCategories, pendingCategory),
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
