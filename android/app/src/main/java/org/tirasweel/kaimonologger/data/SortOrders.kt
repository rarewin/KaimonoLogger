package org.tirasweel.kaimonologger.data

import org.tirasweel.kaimonologger.data.model.ConsumableStatus
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import java.text.Collator
import java.util.Locale

interface SortOption {
    val key: String
    val label: String
}

enum class ShoppingSortOrder(
    override val key: String,
    override val label: String,
) : SortOption {
    PriorityDesc("priority_desc", "優先度順"),
    NameAsc("name_asc", "名前順"),
    StoreAsc("store_asc", "店舗順"),
    CreatedDesc("created_desc", "追加が新しい順"),
    CreatedAsc("created_asc", "追加が古い順"),
    ;

    companion object {
        fun fromKey(key: String?): ShoppingSortOrder =
            entries.find { it.key == key } ?: PriorityDesc
    }
}

enum class ConsumableSortOrder(
    override val key: String,
    override val label: String,
) : SortOption {
    StatusPriority("status_priority", "在庫優先"),
    RunoutAsc("runout_asc", "切れそうな順"),
    LastPurchasedDesc("last_purchased_desc", "最近買った順"),
    NameAsc("name_asc", "名前順"),
    CategoryAsc("category_asc", "カテゴリ順"),
    PriceAsc("price_asc", "価格が安い順"),
    ;

    companion object {
        fun fromKey(key: String?): ConsumableSortOrder =
            entries.find { it.key == key } ?: StatusPriority
    }
}

enum class StoreSortOrder(
    override val key: String,
    override val label: String,
) : SortOption {
    NameAsc("name_asc", "名前順"),
    NameDesc("name_desc", "名前逆順"),
    CreatedDesc("created_desc", "登録が新しい順"),
    TagCountDesc("tag_count_desc", "タグが多い順"),
    ;

    companion object {
        fun fromKey(key: String?): StoreSortOrder =
            entries.find { it.key == key } ?: NameAsc
    }
}

enum class HistorySortOrder(
    override val key: String,
    override val label: String,
) : SortOption {
    DateDesc("date_desc", "新しい順"),
    DateAsc("date_asc", "古い順"),
    PriceDesc("price_desc", "価格が高い順"),
    PriceAsc("price_asc", "価格が安い順"),
    NameAsc("name_asc", "品目名順"),
    ;

    companion object {
        fun fromKey(key: String?): HistorySortOrder =
            entries.find { it.key == key } ?: DateDesc
    }
}

enum class StoreSummarySortOrder(
    override val key: String,
    override val label: String,
) : SortOption {
    LastPurchasedDesc("last_purchased_desc", "最近買った順"),
    PurchaseCountDesc("purchase_count_desc", "購入回数が多い順"),
    MinPriceAsc("min_price_asc", "最安値が安い順"),
    NameAsc("name_asc", "品目名順"),
    ;

    companion object {
        fun fromKey(key: String?): StoreSummarySortOrder =
            entries.find { it.key == key } ?: LastPurchasedDesc
    }
}

fun compareJaText(a: String, b: String): Int {
    val collator = Collator.getInstance(Locale.JAPANESE)
    val cmp = collator.compare(a, b)
    return if (cmp != 0) cmp else a.lowercase(Locale.JAPANESE).compareTo(b.lowercase(Locale.JAPANESE))
}

fun compareNonBlankAsc(a: String?, b: String?): Int {
    val aVal = a?.trim()?.takeIf { it.isNotEmpty() }
    val bVal = b?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        aVal == null && bVal == null -> 0
        aVal == null -> 1
        bVal == null -> -1
        else -> aVal.compareTo(bVal)
    }
}

fun compareNonBlankDesc(a: String?, b: String?): Int {
    val aVal = a?.trim()?.takeIf { it.isNotEmpty() }
    val bVal = b?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        aVal == null && bVal == null -> 0
        aVal == null -> 1
        bVal == null -> -1
        else -> bVal.compareTo(aVal)
    }
}

fun compareNonBlankJaAsc(a: String?, b: String?): Int {
    val aVal = a?.trim()?.takeIf { it.isNotEmpty() }
    val bVal = b?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        aVal == null && bVal == null -> 0
        aVal == null -> 1
        bVal == null -> -1
        else -> compareJaText(aVal, bVal)
    }
}

fun compareNullableIntAsc(a: Int?, b: Int?): Int = when {
    a == null && b == null -> 0
    a == null -> 1
    b == null -> -1
    else -> a.compareTo(b)
}

fun compareNullableIntDesc(a: Int?, b: Int?): Int = when {
    a == null && b == null -> 0
    a == null -> 1
    b == null -> -1
    else -> b.compareTo(a)
}

private fun consumableStatusPriority(status: String): Int =
    when (ConsumableStatus.fromApi(status)) {
        ConsumableStatus.OutOfStock -> 0
        ConsumableStatus.Low -> 1
        ConsumableStatus.InStock -> 2
        ConsumableStatus.Archived -> 3
    }

fun sortShoppingItems(items: List<ShoppingItemDto>, order: ShoppingSortOrder): List<ShoppingItemDto> {
    val comparator = when (order) {
        ShoppingSortOrder.PriorityDesc -> Comparator<ShoppingItemDto> { a, b ->
            a.isChecked.compareTo(b.isChecked).takeIf { it != 0 }
                ?: b.priority.compareTo(a.priority).takeIf { it != 0 }
                ?: b.createdAt.compareTo(a.createdAt).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
        ShoppingSortOrder.NameAsc -> Comparator { a, b ->
            a.isChecked.compareTo(b.isChecked).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        ShoppingSortOrder.StoreAsc -> Comparator { a, b ->
            a.isChecked.compareTo(b.isChecked).takeIf { it != 0 }
                ?: compareNonBlankJaAsc(a.targetStoreName, b.targetStoreName).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        ShoppingSortOrder.CreatedDesc -> Comparator { a, b ->
            a.isChecked.compareTo(b.isChecked).takeIf { it != 0 }
                ?: b.createdAt.compareTo(a.createdAt).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
        ShoppingSortOrder.CreatedAsc -> Comparator { a, b ->
            a.isChecked.compareTo(b.isChecked).takeIf { it != 0 }
                ?: a.createdAt.compareTo(b.createdAt).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
    }
    return items.sortedWith(comparator)
}

fun sortConsumables(items: List<ItemDto>, order: ConsumableSortOrder): List<ItemDto> {
    val comparator = when (order) {
        ConsumableSortOrder.StatusPriority -> Comparator<ItemDto> { a, b ->
            consumableStatusPriority(a.status).compareTo(consumableStatusPriority(b.status)).takeIf { it != 0 }
                ?: compareNonBlankAsc(a.estimatedRunoutDate, b.estimatedRunoutDate).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        ConsumableSortOrder.RunoutAsc -> Comparator { a, b ->
            compareNonBlankAsc(a.estimatedRunoutDate, b.estimatedRunoutDate).takeIf { it != 0 }
                ?: consumableStatusPriority(a.status).compareTo(consumableStatusPriority(b.status)).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        ConsumableSortOrder.LastPurchasedDesc -> Comparator { a, b ->
            compareNonBlankDesc(a.lastPurchasedAt, b.lastPurchasedAt).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        ConsumableSortOrder.NameAsc -> Comparator { a, b ->
            compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        ConsumableSortOrder.CategoryAsc -> Comparator { a, b ->
            compareNonBlankJaAsc(a.category, b.category).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        ConsumableSortOrder.PriceAsc -> Comparator { a, b ->
            compareNullableIntAsc(a.lastPrice, b.lastPrice).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
    }
    return items.sortedWith(comparator)
}

fun sortStores(stores: List<StoreDto>, order: StoreSortOrder): List<StoreDto> {
    val comparator = when (order) {
        StoreSortOrder.NameAsc -> Comparator<StoreDto> { a, b ->
            compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        StoreSortOrder.NameDesc -> Comparator { a, b ->
            compareJaText(b.name, a.name).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
        StoreSortOrder.CreatedDesc -> Comparator { a, b ->
            b.createdAt.compareTo(a.createdAt).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
        StoreSortOrder.TagCountDesc -> Comparator { a, b ->
            b.storeTags.size.compareTo(a.storeTags.size).takeIf { it != 0 }
                ?: compareJaText(a.name, b.name).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
    }
    return stores.sortedWith(comparator)
}

fun sortPurchases(purchases: List<PurchaseDto>, order: HistorySortOrder): List<PurchaseDto> {
    val comparator = when (order) {
        HistorySortOrder.DateDesc -> Comparator<PurchaseDto> { a, b ->
            b.purchasedAt.compareTo(a.purchasedAt).takeIf { it != 0 }
                ?: b.createdAt.compareTo(a.createdAt).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
        HistorySortOrder.DateAsc -> Comparator { a, b ->
            a.purchasedAt.compareTo(b.purchasedAt).takeIf { it != 0 }
                ?: a.createdAt.compareTo(b.createdAt).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }
        HistorySortOrder.PriceDesc -> Comparator { a, b ->
            compareNullableIntDesc(a.price, b.price).takeIf { it != 0 }
                ?: b.purchasedAt.compareTo(a.purchasedAt).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
        HistorySortOrder.PriceAsc -> Comparator { a, b ->
            compareNullableIntAsc(a.price, b.price).takeIf { it != 0 }
                ?: b.purchasedAt.compareTo(a.purchasedAt).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
        HistorySortOrder.NameAsc -> Comparator { a, b ->
            compareJaText(a.itemName, b.itemName).takeIf { it != 0 }
                ?: b.purchasedAt.compareTo(a.purchasedAt).takeIf { it != 0 }
                ?: b.id.compareTo(a.id)
        }
    }
    return purchases.sortedWith(comparator)
}
