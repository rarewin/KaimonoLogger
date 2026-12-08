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

    private companion object {
        const val PREFS_NAME = "kaimono_settings"
        const val KEY_BASE_URL = "base_url"
        const val KEY_API_TOKEN = "api_token"
        const val KEY_FONT_SIZE_PRESET = "font_size_preset"
    }
}
