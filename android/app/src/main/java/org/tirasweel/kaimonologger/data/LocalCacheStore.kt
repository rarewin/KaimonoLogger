package org.tirasweel.kaimonologger.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import org.tirasweel.kaimonologger.data.model.ItemDto
import org.tirasweel.kaimonologger.data.model.KaimonoJson
import org.tirasweel.kaimonologger.data.model.PurchaseDto
import org.tirasweel.kaimonologger.data.model.ShoppingItemDto
import org.tirasweel.kaimonologger.data.model.StoreDto
import java.io.File

class LocalCacheStore(private val cacheDir: File) {
    fun saveShopping(items: List<ShoppingItemDto>) =
        writeList(SHOPPING_FILE, ListSerializer(ShoppingItemDto.serializer()), items)

    fun loadShopping(): List<ShoppingItemDto>? =
        readList(SHOPPING_FILE, ListSerializer(ShoppingItemDto.serializer()))

    fun saveItems(items: List<ItemDto>) =
        writeList(ITEMS_FILE, ListSerializer(ItemDto.serializer()), items)

    fun loadItems(): List<ItemDto>? =
        readList(ITEMS_FILE, ListSerializer(ItemDto.serializer()))

    fun savePurchases(purchases: List<PurchaseDto>) =
        writeList(PURCHASES_FILE, ListSerializer(PurchaseDto.serializer()), purchases)

    fun loadPurchases(): List<PurchaseDto>? =
        readList(PURCHASES_FILE, ListSerializer(PurchaseDto.serializer()))

    fun saveStores(stores: List<StoreDto>) =
        writeList(STORES_FILE, ListSerializer(StoreDto.serializer()), stores)

    fun loadStores(): List<StoreDto>? =
        readList(STORES_FILE, ListSerializer(StoreDto.serializer()))

    private fun <T> writeList(fileName: String, serializer: KSerializer<List<T>>, data: List<T>) {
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

    private fun <T> readList(fileName: String, serializer: KSerializer<List<T>>): List<T>? {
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
    }
}
