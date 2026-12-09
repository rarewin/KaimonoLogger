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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.sortPurchases
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
import org.tirasweel.kaimonologger.ui.components.RecordPurchaseDialog
import org.tirasweel.kaimonologger.ui.components.SortDropdownChip
import org.tirasweel.kaimonologger.ui.components.StatusNoticeBanner
import org.tirasweel.kaimonologger.ui.components.UnconfiguredBanner

@Composable
fun HistoryScreen(
    isConfigured: Boolean,
    isFromCache: Boolean,
    errorMessage: String?,
    purchases: List<PurchaseDto>,
    selectedStoreFilter: String?,
    sortOrder: HistorySortOrder,
    consumables: List<ItemDto>,
    stores: List<StoreDto>,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onSelectStoreFilter: (String?) -> Unit,
    onSelectSortOrder: (HistorySortOrder) -> Unit,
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
    if (!isConfigured) {
        UnconfiguredBanner(onOpenSettings = onOpenSettings)
        return
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<PurchaseDto?>(null) }

    val filteredPurchases = remember(purchases, selectedStoreFilter, sortOrder) {
        val storeFiltered = if (selectedStoreFilter == null) {
            purchases
        } else {
            purchases.filter { it.storeName == selectedStoreFilter }
        }
        sortPurchases(storeFiltered, sortOrder)
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "購入ログを追加")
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
                    options = HistorySortOrder.entries,
                    onSelect = onSelectSortOrder,
                )
                if (stores.isNotEmpty()) {
                    FilterChip(
                        selected = selectedStoreFilter == null,
                        onClick = { onSelectStoreFilter(null) },
                        label = { Text("すべての店舗") },
                    )
                    stores.forEach { store ->
                        FilterChip(
                            selected = selectedStoreFilter == store.name,
                            onClick = { onSelectStoreFilter(store.name) },
                            label = { Text(store.name) },
                        )
                    }
                }
            }

            if (filteredPurchases.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "購入ログがありません",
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
                    items(filteredPurchases, key = { it.id }) { log ->
                        PurchaseLogCard(
                            log = log,
                            onRequestDelete = { deleteTarget = log },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        RecordPurchaseDialog(
            initialItem = null,
            consumables = consumables,
            stores = stores,
            onConfirm = { itemId, itemName, date, price, qty, store, note, restock ->
                onRecordPurchase(itemId, itemName, date, price, qty, store, note, restock)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "購入ログの削除",
            message = "${target.purchasedAt} の「${target.itemName}」の記録を削除しますか？",
            onConfirm = {
                onDeletePurchase(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun PurchaseLogCard(
    log: PurchaseDto,
    onRequestDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 1.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = log.itemName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = log.price?.let { "¥$it" } ?: "-",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val metaParts = buildList {
                    add(log.purchasedAt)
                    if (!log.storeName.isNullOrBlank()) add(log.storeName)
                    if (log.quantity.isNotBlank() && log.quantity != "1") add(log.quantity)
                    if (log.note.isNotBlank()) add(log.note)
                }
                Text(
                    text = metaParts.joinToString(" ・ "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(30.dp),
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
