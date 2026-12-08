package org.tirasweel.kaimonologger.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto

sealed interface StoreFilter {
    data object All : StoreFilter
    data class ByStore(val storeId: Int) : StoreFilter
    data class ByTag(val tagName: String) : StoreFilter
}

private fun matchesStoreFilterCore(
    targetStoreId: Int?,
    itemTags: List<String>,
    filter: StoreFilter,
    storesById: Map<Int, StoreDto>,
): Boolean = when (filter) {
    StoreFilter.All -> true
    is StoreFilter.ByStore -> {
        if (targetStoreId == filter.storeId) {
            true
        } else if (targetStoreId == null) {
            val selectedStoreTags = storesById[filter.storeId]?.storeTags.orEmpty()
            selectedStoreTags.isNotEmpty() && itemTags.any { it in selectedStoreTags }
        } else {
            false
        }
    }
    is StoreFilter.ByTag -> {
        if (filter.tagName in itemTags) {
            true
        } else if (targetStoreId != null) {
            val linkedStoreTags = storesById[targetStoreId]?.storeTags.orEmpty()
            filter.tagName in linkedStoreTags
        } else {
            false
        }
    }
}

fun matchesShoppingStoreFilter(
    item: ShoppingItemDto,
    filter: StoreFilter,
    storesById: Map<Int, StoreDto>,
): Boolean = matchesStoreFilterCore(
    targetStoreId = item.targetStoreId,
    itemTags = item.storeTags,
    filter = filter,
    storesById = storesById,
)

fun matchesItemStoreFilter(
    item: ItemDto,
    filter: StoreFilter,
    storesById: Map<Int, StoreDto>,
): Boolean = matchesStoreFilterCore(
    targetStoreId = item.defaultStoreId,
    itemTags = item.storeTags,
    filter = filter,
    storesById = storesById,
)

@Composable
fun StoreFilterBar(
    stores: List<StoreDto>,
    storeTags: List<StoreTagDto>,
    selectedFilter: StoreFilter,
    onSelectFilter: (StoreFilter) -> Unit,
) {
    if (stores.isEmpty() && storeTags.isEmpty()) return

    val selectedStore = remember(selectedFilter, stores) {
        if (selectedFilter is StoreFilter.ByStore) {
            stores.find { it.id == selectedFilter.storeId }
        } else {
            null
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = selectedFilter == StoreFilter.All,
                onClick = { onSelectFilter(StoreFilter.All) },
                label = { Text("すべての店") },
            )
            stores.forEach { store ->
                val active = selectedFilter is StoreFilter.ByStore && selectedFilter.storeId == store.id
                FilterChip(
                    selected = active,
                    onClick = {
                        onSelectFilter(if (active) StoreFilter.All else StoreFilter.ByStore(store.id))
                    },
                    label = { Text(store.name) },
                )
            }
            storeTags.forEach { tag ->
                val active = selectedFilter is StoreFilter.ByTag && selectedFilter.tagName == tag.name
                FilterChip(
                    selected = active,
                    onClick = {
                        onSelectFilter(if (active) StoreFilter.All else StoreFilter.ByTag(tag.name))
                    },
                    label = { Text("#${tag.name}") },
                )
            }
        }
        if (selectedStore != null && selectedStore.storeTags.isNotEmpty()) {
            Text(
                text = "「${selectedStore.name}」指定 ＋ ${selectedStore.storeTags.joinToString("・")} で買える項目を表示中",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }
    }
}
