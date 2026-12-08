package org.tirasweel.kaimonologger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.StoreSortOrder
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import org.tirasweel.kaimonologger.data.sortStores
import org.tirasweel.kaimonologger.ui.components.ConfirmDeleteDialog
import org.tirasweel.kaimonologger.ui.components.SortDropdownChip
import org.tirasweel.kaimonologger.ui.components.StatusNoticeBanner
import org.tirasweel.kaimonologger.ui.components.StoreTagsSelector
import org.tirasweel.kaimonologger.ui.components.UnconfiguredBanner

@Composable
fun StoreManagementScreen(
    isConfigured: Boolean,
    isFromCache: Boolean,
    errorMessage: String?,
    stores: List<StoreDto>,
    storeTags: List<StoreTagDto>,
    sortOrder: StoreSortOrder,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onOpenStoreDetail: (Int) -> Unit,
    onSelectSortOrder: (StoreSortOrder) -> Unit,
    onCreateTag: (String) -> Unit,
    onDeleteTag: (Int) -> Unit,
    onCreateStore: (name: String, storeTags: List<String>, memo: String) -> Unit,
    onUpdateStore: (storeId: Int, name: String, storeTags: List<String>, memo: String) -> Unit,
    onDeleteStore: (Int) -> Unit,
) {
    if (!isConfigured) {
        UnconfiguredBanner(onOpenSettings = onOpenSettings)
        return
    }
    var newTagName by remember { mutableStateOf("") }
    var showCreateStoreDialog by remember { mutableStateOf(false) }
    var editStoreTarget by remember { mutableStateOf<StoreDto?>(null) }
    var deleteStoreTarget by remember { mutableStateOf<StoreDto?>(null) }
    var deleteTagTarget by remember { mutableStateOf<StoreTagDto?>(null) }

    val availableTagNames = remember(storeTags) { storeTags.map { it.name } }
    val sortedStores = remember(stores, sortOrder) { sortStores(stores, sortOrder) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateStoreDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "店舗を登録")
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

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 84.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "stores_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "登録済み店舗 (${stores.size})",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "タップで購入履歴",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SortDropdownChip(
                            selected = sortOrder,
                            options = StoreSortOrder.entries,
                            onSelect = onSelectSortOrder,
                        )
                    }
                }

                if (sortedStores.isEmpty()) {
                    item(key = "stores_empty") {
                        Text(
                            text = "右下の＋ボタンからよく行く店舗を事前登録できます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(sortedStores, key = { it.id }) { store ->
                        StoreManageCard(
                            store = store,
                            onOpenDetail = { onOpenStoreDetail(store.id) },
                            onEdit = { editStoreTarget = store },
                            onDelete = { deleteStoreTarget = store },
                        )
                    }
                }

                item(key = "tags_divider") {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }

                item(key = "tags_header") {
                    Text(
                        text = "店の種類タグ（業態）",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                item(key = "tags_input") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newTagName,
                            onValueChange = { newTagName = it },
                            label = { Text("新しい店の種類") },
                            placeholder = { Text("例: 業務スーパー") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            enabled = newTagName.isNotBlank(),
                            onClick = {
                                onCreateTag(newTagName)
                                newTagName = ""
                            },
                        ) {
                            Text("追加")
                        }
                    }
                }

                item(key = "tags_list") {
                    if (storeTags.isEmpty()) {
                        Text(
                            text = "店の種類タグがありません",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            storeTags.forEach { tag ->
                                InputChip(
                                    selected = false,
                                    onClick = { deleteTagTarget = tag },
                                    label = { Text(tag.name) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "タグ削除",
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateStoreDialog) {
        StoreEditDialog(
            title = "店舗を登録",
            initialName = "",
            initialTags = emptyList(),
            initialMemo = "",
            availableTags = availableTagNames,
            onConfirm = { name, tags, memo ->
                onCreateStore(name, tags, memo)
                showCreateStoreDialog = false
            },
            onDismiss = { showCreateStoreDialog = false },
        )
    }

    editStoreTarget?.let { target ->
        StoreEditDialog(
            title = "店舗を編集",
            initialName = target.name,
            initialTags = target.storeTags,
            initialMemo = target.memo,
            availableTags = availableTagNames,
            onConfirm = { name, tags, memo ->
                onUpdateStore(target.id, name, tags, memo)
                editStoreTarget = null
            },
            onDismiss = { editStoreTarget = null },
        )
    }

    deleteStoreTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "店舗の削除",
            message = "「${target.name}」を削除しますか？（購入履歴の店名は残ります）",
            onConfirm = {
                onDeleteStore(target.id)
                deleteStoreTarget = null
            },
            onDismiss = { deleteStoreTarget = null },
        )
    }

    deleteTagTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "店の種類タグの削除",
            message = "タグ「${target.name}」を削除しますか？",
            onConfirm = {
                onDeleteTag(target.id)
                deleteTagTarget = null
            },
            onDismiss = { deleteTagTarget = null },
        )
    }
}

@Composable
private fun StoreManageCard(
    store: StoreDto,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onOpenDetail,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 1.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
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
                Text(
                    text = store.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (store.storeTags.isNotEmpty()) {
                    Text(
                        text = "種類: ${store.storeTags.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (store.memo.isNotBlank()) {
                    Text(
                        text = store.memo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "編集")
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "削除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
    }
}

@Composable
private fun StoreEditDialog(
    title: String,
    initialName: String,
    initialTags: List<String>,
    initialMemo: String,
    availableTags: List<String>,
    onConfirm: (name: String, storeTags: List<String>, memo: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedTags by remember { mutableStateOf(initialTags.toSet()) }
    var memo by remember { mutableStateOf(initialMemo) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("店舗名 *") },
                    placeholder = { Text("例: マツキヨ / イオン") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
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
                    label = "店の種類（複数選択可）",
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
                onClick = { onConfirm(name, selectedTags.toList(), memo) },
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
