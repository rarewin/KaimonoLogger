package org.tirasweel.kaimonologger.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import org.tirasweel.kaimonologger.data.model.ItemDetailDto
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.KaimonoJson
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import org.tirasweel.kaimonologger.data.model.StoreTagDto
import java.io.File

class LocalCacheStore(private val cacheDir: File) {
    fun saveShopping(items: List<ShoppingItemDto>) =
        writeJson(SHOPPING_FILE, ListSerializer(ShoppingItemDto.serializer()), items)

    fun loadShopping(): List<ShoppingItemDto>? =
        readJson(SHOPPING_FILE, ListSerializer(ShoppingItemDto.serializer()))

    fun saveItems(items: List<ItemDto>) =
        writeJson(ITEMS_FILE, ListSerializer(ItemDto.serializer()), items)

    fun loadItems(): List<ItemDto>? =
        readJson(ITEMS_FILE, ListSerializer(ItemDto.serializer()))

    fun savePurchases(purchases: List<PurchaseDto>) =
        writeJson(PURCHASES_FILE, ListSerializer(PurchaseDto.serializer()), purchases)

    fun loadPurchases(): List<PurchaseDto>? =
        readJson(PURCHASES_FILE, ListSerializer(PurchaseDto.serializer()))

    fun saveStores(stores: List<StoreDto>) =
        writeJson(STORES_FILE, ListSerializer(StoreDto.serializer()), stores)

    fun loadStores(): List<StoreDto>? =
        readJson(STORES_FILE, ListSerializer(StoreDto.serializer()))

    fun saveStoreTags(tags: List<StoreTagDto>) =
        writeJson(STORE_TAGS_FILE, ListSerializer(StoreTagDto.serializer()), tags)

    fun loadStoreTags(): List<StoreTagDto>? =
        readJson(STORE_TAGS_FILE, ListSerializer(StoreTagDto.serializer()))

    fun saveItemDetail(detail: ItemDetailDto) =
        writeJson("item_detail_${detail.item.id}.json", ItemDetailDto.serializer(), detail)

    fun loadItemDetail(itemId: Int): ItemDetailDto? =
        readJson("item_detail_$itemId.json", ItemDetailDto.serializer())

    fun saveStorePurchases(storeId: Int, purchases: List<PurchaseDto>) =
        writeJson("store_purchases_$storeId.json", ListSerializer(PurchaseDto.serializer()), purchases)

    fun loadStorePurchases(storeId: Int): List<PurchaseDto>? =
        readJson("store_purchases_$storeId.json", ListSerializer(PurchaseDto.serializer()))

    private fun <T> writeJson(fileName: String, serializer: KSerializer<T>, data: T) {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val target = File(cacheDir, fileName)
        val tmp = File(cacheDir, "$fileName.tmp")
        tmp.writeText(KaimonoJson.encodeToString(serializer, data), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun <T> readJson(fileName: String, serializer: KSerializer<T>): T? {
        val target = File(cacheDir, fileName)
        if (!target.exists()) return null
        return runCatching {
            val raw = target.readText(Charsets.UTF_8)
            KaimonoJson.decodeFromString(serializer, raw)
        }.getOrNull()
    }

    private companion object {
        const val SHOPPING_FILE = "shopping.json"
        const val ITEMS_FILE = "items.json"
        const val PURCHASES_FILE = "purchases.json"
        const val STORES_FILE = "stores.json"
        const val STORE_TAGS_FILE = "store_tags.json"
    }
}
