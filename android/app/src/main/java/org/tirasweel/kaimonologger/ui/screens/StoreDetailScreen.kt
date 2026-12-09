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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.HistorySortOrder
import org.tirasweel.kaimonologger.data.StoreSummarySortOrder
import org.tirasweel.kaimonologger.data.compareJaText
import org.tirasweel.kaimonologger.data.compareNullableIntAsc
import org.tirasweel.kaimonologger.data.createJaCollator
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.sortPurchases
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
import org.tirasweel.kaimonologger.ui.components.RecordPurchaseDialog
import org.tirasweel.kaimonologger.ui.components.SortDropdownChip
import org.tirasweel.kaimonologger.ui.components.StatusNoticeBanner
import org.tirasweel.kaimonologger.ui.components.StatusPill

data class StoreItemPurchaseSummary(
    val key: String,
    val itemId: Int?,
    val displayName: String,
    val purchaseCount: Int,
    val lastPurchasedAt: String,
    val lastPrice: Int?,
    val minPrice: Int?,
    val latestNote: String,
)

fun summarizePurchasesByItem(purchases: List<PurchaseDto>): List<StoreItemPurchaseSummary> {
    if (purchases.isEmpty()) return emptyList()
    return purchases
        .groupBy { purchase ->
            if (purchase.itemId != null) {
                "item:${purchase.itemId}"
            } else {
                "name:${purchase.itemName.trim().lowercase()}"
            }
        }
        .map { (key, group) ->
            val sortedGroup = group.sortedWith(
                compareByDescending<PurchaseDto> { it.purchasedAt }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id },
            )
            val latest = sortedGroup.first()
            val prices = sortedGroup.mapNotNull { it.price }
            StoreItemPurchaseSummary(
                key = key,
                itemId = latest.itemId,
                displayName = latest.itemName.ifBlank { "名称未設定" },
                purchaseCount = sortedGroup.size,
                lastPurchasedAt = latest.purchasedAt,
                lastPrice = latest.price,
                minPrice = prices.minOrNull(),
                latestNote = latest.note,
            )
        }
        .sortedWith(
            compareByDescending<StoreItemPurchaseSummary> { it.lastPurchasedAt }
                .thenByDescending { it.purchaseCount }
                .thenBy { it.displayName.lowercase() },
        )
}

fun sortStoreSummaries(
    summaries: List<StoreItemPurchaseSummary>,
    order: StoreSummarySortOrder,
): List<StoreItemPurchaseSummary> {
    val collator = createJaCollator()
    val comparator = when (order) {
        StoreSummarySortOrder.LastPurchasedDesc -> Comparator<StoreItemPurchaseSummary> { a, b ->
            b.lastPurchasedAt.compareTo(a.lastPurchasedAt).takeIf { it != 0 }
                ?: b.purchaseCount.compareTo(a.purchaseCount).takeIf { it != 0 }
                ?: compareJaText(a.displayName, b.displayName, collator).takeIf { it != 0 }
                ?: a.key.compareTo(b.key)
        }
        StoreSummarySortOrder.PurchaseCountDesc -> Comparator { a, b ->
            b.purchaseCount.compareTo(a.purchaseCount).takeIf { it != 0 }
                ?: b.lastPurchasedAt.compareTo(a.lastPurchasedAt).takeIf { it != 0 }
                ?: compareJaText(a.displayName, b.displayName, collator).takeIf { it != 0 }
                ?: a.key.compareTo(b.key)
        }
        StoreSummarySortOrder.MinPriceAsc -> Comparator { a, b ->
            compareNullableIntAsc(a.minPrice, b.minPrice).takeIf { it != 0 }
                ?: compareJaText(a.displayName, b.displayName, collator).takeIf { it != 0 }
                ?: a.key.compareTo(b.key)
        }
        StoreSummarySortOrder.NameAsc -> Comparator { a, b ->
            compareJaText(a.displayName, b.displayName, collator).takeIf { it != 0 }
                ?: a.key.compareTo(b.key)
        }
    }
    return summaries.sortedWith(comparator)
}

private enum class StoreDetailTab {
    History,
    Summary,
}

@Composable
fun StoreDetailScreen(
    storeId: Int,
    store: StoreDto?,
    purchases: List<PurchaseDto>,
    isLoading: Boolean,
    isFromCache: Boolean,
    errorMessage: String?,
    consumables: List<ItemDto>,
    stores: List<StoreDto>,
    historySortOrder: HistorySortOrder,
    summarySortOrder: StoreSummarySortOrder,
    onSelectHistorySortOrder: (HistorySortOrder) -> Unit,
    onSelectSummarySortOrder: (StoreSummarySortOrder) -> Unit,
    onLoadPurchases: (Int) -> Unit,
    onOpenItemDetail: (Int) -> Unit,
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
    onDeletePurchase: (Int) -> Unit,
) {
    LaunchedEffect(storeId) {
        onLoadPurchases(storeId)
    }

    var activeTab by remember(storeId) { mutableStateOf(StoreDetailTab.History) }
    var showRecordDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<PurchaseDto?>(null) }

    val summaries = remember(purchases) { summarizePurchasesByItem(purchases) }
    val sortedPurchases = remember(purchases, historySortOrder) {
        sortPurchases(purchases, historySortOrder)
    }
    val sortedSummaries = remember(summaries, summarySortOrder) {
        sortStoreSummaries(summaries, summarySortOrder)
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showRecordDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "この店での購入を記録")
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
                onRetry = { onLoadPurchases(storeId) },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "store_header") {
                    StoreHeaderCard(
                        store = store,
                        totalPurchases = purchases.size,
                        uniqueItems = summaries.size,
                    )
                }

                item(key = "mode_toggle") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = activeTab == StoreDetailTab.History,
                            onClick = { activeTab = StoreDetailTab.History },
                            label = { Text("購入履歴 (${purchases.size})") },
                        )
                        FilterChip(
                            selected = activeTab == StoreDetailTab.Summary,
                            onClick = { activeTab = StoreDetailTab.Summary },
                            label = { Text("品目別まとめ (${summaries.size})") },
                        )
                        if (activeTab == StoreDetailTab.History) {
                            SortDropdownChip(
                                selected = historySortOrder,
                                options = HistorySortOrder.entries,
                                onSelect = onSelectHistorySortOrder,
                            )
                        } else {
                            SortDropdownChip(
                                selected = summarySortOrder,
                                options = StoreSummarySortOrder.entries,
                                onSelect = onSelectSummarySortOrder,
                            )
                        }
                    }
                }

                if (isLoading && purchases.isEmpty()) {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (purchases.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "この店舗での購入履歴はまだありません。右下の「＋」から記録できます。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else if (activeTab == StoreDetailTab.History) {
                    items(sortedPurchases, key = { it.id }) { purchase ->
                        StorePurchaseHistoryRow(
                            purchase = purchase,
                            onOpenItemDetail = purchase.itemId?.let { itemId ->
                                { onOpenItemDetail(itemId) }
                            },
                            onDelete = { deleteTarget = purchase },
                        )
                    }
                } else {
                    items(sortedSummaries, key = { it.key }) { summary ->
                        StoreItemSummaryRow(
                            summary = summary,
                            onOpenItemDetail = summary.itemId?.let { itemId ->
                                { onOpenItemDetail(itemId) }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showRecordDialog) {
        RecordPurchaseDialog(
            initialItem = null,
            consumables = consumables,
            stores = stores,
            initialStoreName = store?.name,
            onConfirm = { itemId, itemName, purchasedAt, price, quantity, storeName, note, restockItem ->
                onRecordPurchase(itemId, itemName, purchasedAt, price, quantity, storeName, note, restockItem)
                showRecordDialog = false
            },
            onDismiss = { showRecordDialog = false },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "購入ログを削除",
            message = "「${target.itemName} (${target.purchasedAt})」の購入記録を削除しますか？",
            onConfirm = {
                onDeletePurchase(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun StoreHeaderCard(
    store: StoreDto?,
    totalPurchases: Int,
    uniqueItems: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 1.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = store?.name ?: "店舗",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPill(
                    label = "${totalPurchases}件 / ${uniqueItems}品目",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            val tags = store?.storeTags.orEmpty()
            if (tags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tags.forEach { tag ->
                        StatusPill(
                            label = tag,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            val memo = store?.memo.orEmpty()
            if (memo.isNotBlank()) {
                Text(
                    text = memo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StorePurchaseHistoryRow(
    purchase: PurchaseDto,
    onOpenItemDetail: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = purchase.itemName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (onOpenItemDetail != null) {
                        StatusPill(
                            label = "消耗品",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                val details = buildList {
                    add(purchase.purchasedAt)
                    if (purchase.price != null) add("¥${purchase.price}")
                    if (purchase.quantity.isNotBlank() && purchase.quantity != "1") {
                        add("数量: ${purchase.quantity}")
                    }
                }.joinToString(" ・ ")
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (purchase.note.isNotBlank()) {
                    Text(
                        text = purchase.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onOpenItemDetail != null) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "消耗品詳細へ",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "購入履歴を削除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    StoreRowSurface(onClick = onOpenItemDetail, content = content)
}

@Composable
private fun StoreItemSummaryRow(
    summary: StoreItemPurchaseSummary,
    onOpenItemDetail: (() -> Unit)?,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = summary.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusPill(
                        label = "${summary.purchaseCount}回",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (onOpenItemDetail != null) {
                        StatusPill(
                            label = "消耗品",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                val meta = buildList {
                    add("最終: ${summary.lastPurchasedAt}")
                    if (summary.lastPrice != null) add("直近 ¥${summary.lastPrice}")
                    if (summary.minPrice != null && summary.minPrice != summary.lastPrice) {
                        add("最安 ¥${summary.minPrice}")
                    }
                }.joinToString(" ・ ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (summary.latestNote.isNotBlank()) {
                    Text(
                        text = summary.latestNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onOpenItemDetail != null) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "消耗品詳細へ",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    StoreRowSurface(onClick = onOpenItemDetail, content = content)
}

@Composable
private fun StoreRowSurface(
    onClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            tonalElevation = 1.dp,
            border = border,
            content = content,
        )
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            tonalElevation = 1.dp,
            border = border,
            content = content,
        )
    }
}
