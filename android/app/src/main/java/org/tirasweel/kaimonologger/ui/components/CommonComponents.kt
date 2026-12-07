package org.tirasweel.kaimonologger.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import java.time.LocalDate

@Composable
fun UnconfiguredBanner(onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "サーバが未設定です",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "VPN内のローカルサーバURLとAPIトークンを設定してください。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onOpenSettings) {
            Text("設定を開く")
        }
    }
}

@Composable
fun StatusNoticeBanner(
    isFromCache: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
) {
    if (!isFromCache && errorMessage == null) return
    val text = if (isFromCache) {
        "オフラインキャッシュを表示中 (${errorMessage ?: "接続エラー"})"
    } else {
        errorMessage ?: ""
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("再試行")
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("削除", color = MaterialTheme.colorScheme.error)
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
fun StoreSelectorField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    stores: List<StoreDto>,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (stores.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            stores.take(8).forEach { store ->
                FilterChip(
                    selected = value == store.name,
                    onClick = { onValueChange(store.name) },
                    label = { Text(store.name) },
                )
            }
        }
    }
}

@Composable
fun RecordPurchaseDialog(
    initialItem: ItemDto?,
    consumables: List<ItemDto>,
    stores: List<StoreDto>,
    onConfirm: (
        itemId: Int?,
        itemName: String?,
        purchasedAt: String,
        price: Int?,
        quantity: String,
        storeName: String?,
        note: String,
        restockItem: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedItem by remember { mutableStateOf(initialItem) }
    var itemName by remember { mutableStateOf(initialItem?.name.orEmpty()) }
    var purchasedAt by remember { mutableStateOf(LocalDate.now().toString()) }
    var priceText by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var storeName by remember { mutableStateOf(initialItem?.defaultStoreName.orEmpty()) }
    var note by remember { mutableStateOf("") }
    var restockItem by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("購入ログを記録") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (initialItem == null && consumables.isNotEmpty()) {
                    Text("消耗品から選ぶ（任意）", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        consumables.take(12).forEach { item ->
                            val selected = selectedItem?.id == item.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) {
                                        selectedItem = null
                                    } else {
                                        selectedItem = item
                                        itemName = item.name
                                        if (storeName.isBlank() && !item.defaultStoreName.isNullOrBlank()) {
                                            storeName = item.defaultStoreName
                                        }
                                    }
                                },
                                label = { Text(item.name) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = itemName,
                    onValueChange = {
                        itemName = it
                        if (selectedItem != null && it != selectedItem?.name) {
                            selectedItem = null
                        }
                    },
                    label = { Text("品目名 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = purchasedAt,
                    onValueChange = { purchasedAt = it },
                    label = { Text("購入日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("価格（円・任意）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("数量・容量") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                StoreSelectorField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = "購入店（任意）",
                    stores = stores,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("メモ（任意）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedItem != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = restockItem,
                            onCheckedChange = { restockItem = it },
                        )
                        Text(
                            text = "消耗品を補充済み(在庫あり)に戻す",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = itemName.isNotBlank() || selectedItem != null,
                onClick = {
                    onConfirm(
                        selectedItem?.id,
                        itemName.ifBlank { null },
                        purchasedAt,
                        priceText.trim().toIntOrNull(),
                        quantity,
                        storeName.ifBlank { null },
                        note,
                        restockItem,
                    )
                },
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
