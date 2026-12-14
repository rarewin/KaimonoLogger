package org.tirasweel.kaimonologger.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.MAX_CATEGORY_LENGTH
import org.tirasweel.kaimonologger.data.SortOption
import org.tirasweel.kaimonologger.data.addCategoryTag
import org.tirasweel.kaimonologger.data.commitPendingCategoryInput
import org.tirasweel.kaimonologger.data.finalizeCategories
import org.tirasweel.kaimonologger.data.model.ConsumableStatus
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.parseCategories
import org.tirasweel.kaimonologger.data.suggestCategories
import java.time.LocalDate
import java.util.Locale

fun filterConsumables(consumables: List<ItemDto>, query: String): List<ItemDto> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return consumables
    return consumables.filter { item ->
        item.name.contains(trimmed, ignoreCase = true) ||
            item.category.contains(trimmed, ignoreCase = true) ||
            item.memo.contains(trimmed, ignoreCase = true)
    }
}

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
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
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
fun ConsumableSearchPicker(
    consumables: List<ItemDto>,
    selectedItem: ItemDto?,
    onSelect: (ItemDto?) -> Unit,
    initialQuery: String = "",
    onUseQueryAsFreeText: ((String) -> Unit)? = null,
) {
    if (consumables.isEmpty()) return

    var query by remember { mutableStateOf(initialQuery) }
    val filtered = remember(consumables, query) {
        filterConsumables(consumables, query)
    }

    Text(
        text = "消耗品から検索して選ぶ（任意）",
        style = MaterialTheme.typography.labelMedium,
    )

    if (selectedItem != null) {
        FilterChip(
            selected = true,
            onClick = { onSelect(null) },
            label = { Text("選択中: ${selectedItem.name} (タップで解除)") },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "選択解除",
                )
            },
        )
    }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("品目名・カテゴリで絞り込み") },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Clear, contentDescription = "検索クリア")
                }
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    val trimmedQuery = query.trim()
    val freeTextHandler = if (onUseQueryAsFreeText != null && trimmedQuery.isNotEmpty()) {
        onUseQueryAsFreeText
    } else {
        null
    }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (freeTextHandler != null) {
                        "一致する消耗品がありません"
                    } else {
                        "一致する消耗品がありません（下の品目名で自由入力できます）"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (freeTextHandler != null) {
                    SpotItemInputButton(
                        query = trimmedQuery,
                        onClick = { freeTextHandler(trimmedQuery) },
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 160.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                filtered.forEachIndexed { index, item ->
                    val isSelected = selectedItem?.id == item.id
                    ConsumablePickerRow(
                        item = item,
                        isSelected = isSelected,
                        onClick = {
                            onSelect(if (isSelected) null else item)
                        },
                    )
                    if (index < filtered.lastIndex) {
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (filtered.isNotEmpty() && freeTextHandler != null) {
        SpotItemInputButton(
            query = trimmedQuery,
            onClick = { freeTextHandler(trimmedQuery) },
        )
    }
}

@Composable
fun ConsumablePickerRow(
    item: ItemDto,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val statusLabel = ConsumableStatus.fromApi(item.status).label
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
            )
            val sub = buildList {
                val categoryLabel = parseCategories(item.category).joinToString("・")
                if (categoryLabel.isNotEmpty()) add(categoryLabel)
                add(statusLabel)
                if (!item.defaultStoreName.isNullOrBlank()) add(item.defaultStoreName)
            }.joinToString(" / ")
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "選択済み",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SpotItemInputButton(
    query: String,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick) {
        Text(
            text = "「$query」をスポット品目として入力",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun RecordPurchaseDialog(
    initialItem: ItemDto?,
    consumables: List<ItemDto>,
    stores: List<StoreDto>,
    initialStoreName: String? = null,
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
    var storeName by remember {
        mutableStateOf(initialItem?.defaultStoreName ?: initialStoreName.orEmpty())
    }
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
                    ConsumableSearchPicker(
                        consumables = consumables,
                        selectedItem = selectedItem,
                        onSelect = { item ->
                            selectedItem = item
                            if (item != null) {
                                itemName = item.name
                                if (storeName.isBlank() && !item.defaultStoreName.isNullOrBlank()) {
                                    storeName = item.defaultStoreName
                                }
                            }
                        },
                    )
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

@Composable
fun <T : SortOption> SortDropdownChip(
    selected: T,
    options: List<T>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        FilterChip(
            selected = false,
            onClick = { expanded = true },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = "並び替え",
                    modifier = Modifier.size(16.dp),
                )
            },
            label = { Text(selected.label) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    trailingIcon = if (option == selected) {
                        { Icon(Icons.Default.Check, contentDescription = "選択中") }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        if (option != selected) {
                            onSelect(option)
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun CategoryTagInputField(
    selectedCategories: List<String>,
    pendingInput: String,
    allCategories: List<String>,
    onSelectedCategoriesChange: (List<String>) -> Unit,
    onPendingInputChange: (String) -> Unit,
    label: String = "カテゴリ（カンマ・スペース区切りで複数可）",
) {
    val suggestions = remember(allCategories, selectedCategories, pendingInput) {
        suggestCategories(allCategories, selectedCategories, pendingInput)
    }
    val trimmedPending = pendingInput.trim()
    val normalizedPending = trimmedPending.lowercase(Locale.JAPANESE)
    val canAddNew = trimmedPending.isNotEmpty() &&
        selectedCategories.none { it.lowercase(Locale.JAPANESE) == normalizedPending } &&
        allCategories.none { it.lowercase(Locale.JAPANESE) == normalizedPending }

    val formattedLength = remember(selectedCategories, pendingInput) {
        finalizeCategories(selectedCategories, pendingInput).length
    }
    val isOverLimit = formattedLength > MAX_CATEGORY_LENGTH

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(pendingInput, TextRange(pendingInput.length)))
    }
    LaunchedEffect(pendingInput) {
        if (pendingInput != textFieldValue.text) {
            textFieldValue = TextFieldValue(pendingInput, TextRange(pendingInput.length))
        }
    }

    val commitCurrentInput: () -> Unit = {
        if (pendingInput.isNotBlank()) {
            onSelectedCategoriesChange(addCategoryTag(selectedCategories, pendingInput))
            textFieldValue = TextFieldValue("")
            onPendingInputChange("")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (selectedCategories.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                selectedCategories.forEach { category ->
                    InputChip(
                        selected = true,
                        onClick = {
                            onSelectedCategoriesChange(selectedCategories - category)
                        },
                        label = { Text(category) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "${category}を削除",
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = textFieldValue,
            onValueChange = { newValue ->
                if (newValue.composition != null) {
                    textFieldValue = newValue
                    onPendingInputChange(newValue.text)
                    return@OutlinedTextField
                }
                val (nextSelected, nextPending) = commitPendingCategoryInput(
                    selectedCategories,
                    newValue.text,
                )
                if (nextSelected != selectedCategories) {
                    onSelectedCategoriesChange(nextSelected)
                }
                textFieldValue = if (nextPending == newValue.text) {
                    newValue
                } else {
                    TextFieldValue(nextPending, TextRange(nextPending.length))
                }
                onPendingInputChange(nextPending)
            },
            label = { Text(label) },
            placeholder = { Text("例: 日用品, 洗濯") },
            singleLine = true,
            isError = isOverLimit,
            supportingText = if (isOverLimit) {
                {
                    Text("カテゴリは合計${MAX_CATEGORY_LENGTH}文字以内にしてください（現在 ${formattedLength}文字）")
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commitCurrentInput() }),
            trailingIcon = {
                if (pendingInput.isNotBlank()) {
                    IconButton(onClick = commitCurrentInput) {
                        Icon(Icons.Default.Add, contentDescription = "カテゴリを追加")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        if (suggestions.isNotEmpty() || canAddNew) {
            Text(
                text = if (pendingInput.isBlank()) "よく使うカテゴリから選ぶ" else "候補",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                suggestions.forEach { candidate ->
                    SuggestionChip(
                        onClick = {
                            onSelectedCategoriesChange(addCategoryTag(selectedCategories, candidate))
                            textFieldValue = TextFieldValue("")
                            onPendingInputChange("")
                        },
                        label = { Text(candidate) },
                    )
                }
                if (canAddNew) {
                    SuggestionChip(
                        onClick = commitCurrentInput,
                        label = { Text("「${trimmedPending}」を追加") },
                    )
                }
            }
        }
    }
}

@Composable
fun StoreTagsSelector(
    availableTags: List<String>,
    selectedTags: Set<String>,
    onToggleTag: (String) -> Unit,
    label: String = "買える店の種類（複数選択可）",
) {
    if (availableTags.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            availableTags.forEach { tag ->
                FilterChip(
                    selected = tag in selectedTags,
                    onClick = { onToggleTag(tag) },
                    label = { Text(tag) },
                )
            }
        }
    }
}
