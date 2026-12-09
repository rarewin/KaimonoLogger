package org.tirasweel.kaimonologger.data

import android.content.Context
import android.content.SharedPreferences

enum class FontSizePreset(
    val key: String,
    val label: String,
    val scale: Float,
) {
    Small("small", "小", 0.82f),
    Compact("compact", "やや小", 0.90f),
    Standard("standard", "標準", 1.00f),
    Large("large", "大", 1.12f),
    ;

    companion object {
        fun fromKey(key: String?): FontSizePreset =
            entries.find { it.key == key } ?: Compact
    }
}

data class ServerConfig(
    val baseUrl: String = "",
    val apiToken: String = "",
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank()
}

fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "http://$trimmed"
    }
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ServerConfig {
        val baseUrl = prefs.getString(KEY_BASE_URL, "").orEmpty()
        val apiToken = prefs.getString(KEY_API_TOKEN, "").orEmpty()
        return ServerConfig(baseUrl = baseUrl, apiToken = apiToken)
    }

    fun save(rawUrl: String, rawToken: String): ServerConfig {
        val normalized = ServerConfig(
            baseUrl = normalizeBaseUrl(rawUrl),
            apiToken = rawToken.trim(),
        )
        prefs.edit()
            .putString(KEY_BASE_URL, normalized.baseUrl)
            .putString(KEY_API_TOKEN, normalized.apiToken)
            .apply()
        return normalized
    }

    fun loadFontSizePreset(): FontSizePreset =
        FontSizePreset.fromKey(prefs.getString(KEY_FONT_SIZE_PRESET, null))

    fun saveFontSizePreset(preset: FontSizePreset) {
        prefs.edit()
            .putString(KEY_FONT_SIZE_PRESET, preset.key)
            .apply()
    }

    fun loadShoppingSortOrder(): ShoppingSortOrder =
        ShoppingSortOrder.fromKey(prefs.getString(KEY_SHOPPING_SORT, null))

    fun saveShoppingSortOrder(order: ShoppingSortOrder) = saveSortKey(KEY_SHOPPING_SORT, order)

    fun loadConsumableSortOrder(): ConsumableSortOrder =
        ConsumableSortOrder.fromKey(prefs.getString(KEY_CONSUMABLE_SORT, null))

    fun saveConsumableSortOrder(order: ConsumableSortOrder) = saveSortKey(KEY_CONSUMABLE_SORT, order)

    fun loadStoreSortOrder(): StoreSortOrder =
        StoreSortOrder.fromKey(prefs.getString(KEY_STORE_SORT, null))

    fun saveStoreSortOrder(order: StoreSortOrder) = saveSortKey(KEY_STORE_SORT, order)

    fun loadHistorySortOrder(): HistorySortOrder =
        HistorySortOrder.fromKey(prefs.getString(KEY_HISTORY_SORT, null))

    fun saveHistorySortOrder(order: HistorySortOrder) = saveSortKey(KEY_HISTORY_SORT, order)

    fun loadStoreSummarySortOrder(): StoreSummarySortOrder =
        StoreSummarySortOrder.fromKey(prefs.getString(KEY_STORE_SUMMARY_SORT, null))

    fun saveStoreSummarySortOrder(order: StoreSummarySortOrder) = saveSortKey(KEY_STORE_SUMMARY_SORT, order)

    private fun saveSortKey(prefKey: String, option: SortOption) {
        prefs.edit()
            .putString(prefKey, option.key)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "kaimono_settings"
        const val KEY_BASE_URL = "base_url"
        const val KEY_API_TOKEN = "api_token"
        const val KEY_FONT_SIZE_PRESET = "font_size_preset"
        const val KEY_SHOPPING_SORT = "shopping_sort_order"
        const val KEY_CONSUMABLE_SORT = "consumable_sort_order"
        const val KEY_STORE_SORT = "store_sort_order"
        const val KEY_HISTORY_SORT = "history_sort_order"
        const val KEY_STORE_SUMMARY_SORT = "store_summary_sort_order"
    }
}
