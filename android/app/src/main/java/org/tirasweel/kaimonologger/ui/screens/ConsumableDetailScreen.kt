package org.tirasweel.kaimonologger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.extractAllCategories
import org.tirasweel.kaimonologger.data.finalizeCategories
import org.tirasweel.kaimonologger.data.isCategoryLengthValid
import org.tirasweel.kaimonologger.data.model.ConsumableStatus
import org.tirasweel.kaimonologger.data.model.ConsumptionLogDto
import org.tirasweel.kaimonologger.data.model.ItemDetailDto
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import org.tirasweel.kaimonologger.data.parseCategories
import org.tirasweel.kaimonologger.ui.components.CategoryTagInputField
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
import org.tirasweel.kaimonologger.ui.components.RecordPurchaseDialog
import org.tirasweel.kaimonologger.ui.components.StatusNoticeBanner
import org.tirasweel.kaimonologger.ui.components.StatusPill
import org.tirasweel.kaimonologger.ui.components.StoreSelectorField
import org.tirasweel.kaimonologger.ui.components.StoreTagsSelector
import java.time.LocalDate

@Composable
fun ConsumableDetailScreen(
    itemId: Int,
    detail: ItemDetailDto?,
    isLoading: Boolean,
    isFromCache: Boolean,
    errorMessage: String?,
    allConsumables: List<ItemDto>,
    stores: List<StoreDto>,
    storeTags: List<StoreTagDto>,
    onLoadDetail: (Int) -> Unit,
    onEditItem: (
        itemId: Int,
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
    onStartUsing: (itemId: Int, startedAt: String, note: String) -> Unit,
    onFinishUsing: (itemId: Int, finishedAt: String, note: String, statusAfter: String) -> Unit,
    onCreateConsumptionLog: (itemId: Int, startedAt: String?, finishedAt: String?, note: String) -> Unit,
    onDeleteConsumptionLog: (itemId: Int, logId: Int) -> Unit,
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
    onAddToShopping: (ItemDto) -> Unit,
    onDeleteItem: (Int) -> Unit,
    showEditDialog: Boolean,
    onDismissEditDialog: () -> Unit,
    showDeleteConfirm: Boolean,
    onDismissDeleteConfirm: () -> Unit,
) {
    LaunchedEffect(itemId) {
        onLoadDetail(itemId)
    }

    var showStartDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showManualLogDialog by remember { mutableStateOf(false) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var deleteLogTarget by remember { mutableStateOf<ConsumptionLogDto?>(null) }
    var deletePurchaseTarget by remember { mutableStateOf<PurchaseDto?>(null) }

    if (detail == null && isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (detail == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = errorMessage ?: "消耗品の詳細を取得できませんでした",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { onLoadDetail(itemId) }) {
                Text("再試行")
            }
        }
        return
    }

    val item = detail.item
    val status = ConsumableStatus.fromApi(item.status)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            StatusNoticeBanner(
                isFromCache = isFromCache,
                errorMessage = errorMessage,
                onRetry = { onLoadDetail(itemId) },
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(item.name, style = MaterialTheme.typography.titleLarge)
                            val categories = remember(item.category) { parseCategories(item.category) }
                            if (categories.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    categories.forEach { category ->
                                        StatusPill(
                                            label = category,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                        Badge { Text(status.label) }
                    }

                    if (item.remainingNote.isNotBlank()) {
                        Text("残量メモ: ${item.remainingNote}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!item.currentStartedAt.isNullOrBlank()) {
                        Text(
                            text = "現在使用中: ${item.currentStartedAt}〜",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (!item.lastFinishedAt.isNullOrBlank()) {
                        Text(
                            text = "直近使い切り日: ${item.lastFinishedAt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!item.estimatedRunoutDate.isNullOrBlank()) {
                        Text(
                            text = "予想切れ日: ${item.estimatedRunoutDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val cycleInfo = buildList {
                        if (item.averageCycleDays != null) add("実績平均: ${item.averageCycleDays}日")
                        if (item.typicalCycleDays != null) add("設定目安: ${item.typicalCycleDays}日")
                    }
                    if (cycleInfo.isNotEmpty()) {
                        Text(
                            text = cycleInfo.joinToString(" / "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!item.defaultStoreName.isNullOrBlank()) {
                        Text(
                            text = "特定の定番店: ${item.defaultStoreName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.storeTags.isNotEmpty()) {
                        Text(
                            text = "買える店の種類: ${item.storeTags.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (item.memo.isNotBlank()) {
                        Text(
                            text = "メモ: ${item.memo}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = { showStartDialog = true }) {
                            Text("使い始め")
                        }
                        Button(onClick = { showFinishDialog = true }) {
                            Text("使い切り")
                        }
                        OutlinedButton(onClick = { showPurchaseDialog = true }) {
                            Text("購入記録")
                        }
                        OutlinedButton(onClick = { onAddToShopping(item) }) {
                            Text("買い物へ")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "使用期間履歴 (${detail.consumptionLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = { showManualLogDialog = true }) {
                    Text("期間を手動追加")
                }
            }
        }

        if (detail.consumptionLogs.isEmpty()) {
            item {
                Text(
                    text = "使い始め・使い切りの記録はまだありません",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(detail.consumptionLogs, key = { "log-${it.id}" }) { log ->
                ConsumptionLogCard(
                    log = log,
                    onRequestDelete = { deleteLogTarget = log },
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "購入履歴 (${detail.purchases.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = { showPurchaseDialog = true }) {
                    Text("購入を記録")
                }
            }
        }

        if (detail.purchases.isEmpty()) {
            item {
                Text(
                    text = "購入記録はまだありません",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(detail.purchases, key = { "purchase-${it.id}" }) { purchase ->
                DetailPurchaseCard(
                    log = purchase,
                    onRequestDelete = { deletePurchaseTarget = purchase },
                )
            }
        }
    }

    if (showEditDialog) {
        val allCategories = remember(allConsumables) { extractAllCategories(allConsumables) }
        EditConsumableDialog(
            item = item,
            stores = stores,
            availableTags = storeTags.map { it.name },
            allCategories = allCategories,
            onConfirm = { name, cat, st, note, runout, cycle, store, memo, tags ->
                onEditItem(item.id, name, cat, st, note, runout, cycle, store, memo, tags)
                onDismissEditDialog()
            },
            onDismiss = onDismissEditDialog,
        )
    }

    if (showStartDialog) {
        StartUsingDialog(
            itemName = item.name,
            onConfirm = { date, note ->
                onStartUsing(item.id, date, note)
                showStartDialog = false
            },
            onDismiss = { showStartDialog = false },
        )
    }

    if (showFinishDialog) {
        FinishUsingDialog(
            itemName = item.name,
            onConfirm = { date, note, statusAfter ->
                onFinishUsing(item.id, date, note, statusAfter)
                showFinishDialog = false
            },
            onDismiss = { showFinishDialog = false },
        )
    }

    if (showManualLogDialog) {
        ManualConsumptionLogDialog(
            onConfirm = { startedAt, finishedAt, note ->
                onCreateConsumptionLog(item.id, startedAt, finishedAt, note)
                showManualLogDialog = false
            },
            onDismiss = { showManualLogDialog = false },
        )
    }

    if (showPurchaseDialog) {
        RecordPurchaseDialog(
            initialItem = item,
            consumables = allConsumables,
            stores = stores,
            onConfirm = { id, itemName, date, price, qty, store, note, restock ->
                onRecordPurchase(id, itemName, date, price, qty, store, note, restock)
                showPurchaseDialog = false
            },
            onDismiss = { showPurchaseDialog = false },
        )
    }

    deleteLogTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "使用履歴の削除",
            message = "この使用期間ログを削除しますか？",
            onConfirm = {
                onDeleteConsumptionLog(item.id, target.id)
                deleteLogTarget = null
            },
            onDismiss = { deleteLogTarget = null },
        )
    }

    deletePurchaseTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "購入履歴の削除",
            message = "${target.purchasedAt} の購入ログを削除しますか？",
            onConfirm = {
                onDeletePurchase(target.id)
                deletePurchaseTarget = null
            },
            onDismiss = { deletePurchaseTarget = null },
        )
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "消耗品の削除",
            message = "「${item.name}」を削除しますか？",
            onConfirm = {
                onDismissDeleteConfirm()
                onDeleteItem(item.id)
            },
            onDismiss = onDismissDeleteConfirm,
        )
    }
}

@Composable
private fun ConsumptionLogCard(
    log: ConsumptionLogDto,
    onRequestDelete: () -> Unit,
) {
    val periodText = when {
        log.startedAt != null && log.finishedAt != null -> {
            val days = log.durationDays?.let { " (${it}日)" } ?: ""
            "${log.startedAt} 〜 ${log.finishedAt}$days"
        }
        log.startedAt != null -> "${log.startedAt} 〜 使用中"
        log.finishedAt != null -> "使い切り: ${log.finishedAt}"
        else -> "-"
    }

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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = periodText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (log.note.isNotBlank()) {
                    Text(
                        text = log.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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

@Composable
private fun DetailPurchaseCard(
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
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = log.purchasedAt,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = log.price?.let { "¥$it" } ?: "-",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val meta = buildList {
                    if (!log.storeName.isNullOrBlank()) add(log.storeName)
                    if (log.quantity.isNotBlank() && log.quantity != "1") add(log.quantity)
                    if (log.note.isNotBlank()) add(log.note)
                }
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta.joinToString(" ・ "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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

@Composable
private fun StartUsingDialog(
    itemName: String,
    onConfirm: (startedAt: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var startedAt by remember { mutableStateOf(LocalDate.now().toString()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$itemName を使い始め") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startedAt,
                    onValueChange = { startedAt = it },
                    label = { Text("使い始め日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("メモ（任意）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = startedAt.isNotBlank(),
                onClick = { onConfirm(startedAt, note) },
            ) {
                Text("記録")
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
private fun FinishUsingDialog(
    itemName: String,
    onConfirm: (finishedAt: String, note: String, statusAfter: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var finishedAt by remember { mutableStateOf(LocalDate.now().toString()) }
    var statusAfter by remember { mutableStateOf(ConsumableStatus.OutOfStock) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$itemName を使い切り") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = finishedAt,
                    onValueChange = { finishedAt = it },
                    label = { Text("使い切り日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("使い切り後の在庫状態", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsumableStatus.activeOptions.forEach { opt ->
                        FilterChip(
                            selected = statusAfter == opt,
                            onClick = { statusAfter = opt },
                            label = { Text(opt.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("メモ（任意）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = finishedAt.isNotBlank(),
                onClick = { onConfirm(finishedAt, note, statusAfter.apiValue) },
            ) {
                Text("記録")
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
private fun ManualConsumptionLogDialog(
    onConfirm: (startedAt: String?, finishedAt: String?, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var startedAt by remember { mutableStateOf("") }
    var finishedAt by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("使用期間を手動追加") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "使い始め日・使い切り日のどちらか片方だけでも記録できます。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = startedAt,
                    onValueChange = { startedAt = it },
                    label = { Text("使い始め日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = finishedAt,
                    onValueChange = { finishedAt = it },
                    label = { Text("使い切り日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("メモ（任意）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = startedAt.isNotBlank() || finishedAt.isNotBlank(),
                onClick = {
                    onConfirm(
                        startedAt.ifBlank { null },
                        finishedAt.ifBlank { null },
                        note,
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
private fun EditConsumableDialog(
    item: ItemDto,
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
    var name by remember { mutableStateOf(item.name) }
    var selectedCategories by remember { mutableStateOf(parseCategories(item.category)) }
    var pendingCategory by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(ConsumableStatus.fromApi(item.status)) }
    var remainingNote by remember { mutableStateOf(item.remainingNote) }
    var runoutDate by remember { mutableStateOf(item.estimatedRunoutDate.orEmpty()) }
    var cycleDaysText by remember { mutableStateOf(item.typicalCycleDays?.toString().orEmpty()) }
    var defaultStore by remember { mutableStateOf(item.defaultStoreName.orEmpty()) }
    var selectedTags by remember { mutableStateOf(item.storeTags.toSet()) }
    var memo by remember { mutableStateOf(item.memo) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("消耗品情報を編集") },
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
                )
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
                    label = { Text("予想切れ日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cycleDaysText,
                    onValueChange = { cycleDaysText = it },
                    label = { Text("標準消費サイクル（日数）") },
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
                    label = { Text("メモ") },
                    maxLines = 3,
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
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}
