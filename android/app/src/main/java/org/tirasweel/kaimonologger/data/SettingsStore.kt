package org.tirasweel.kaimonologger.data

import android.content.Context
import android.content.SharedPreferences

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

    private companion object {
        const val PREFS_NAME = "kaimono_settings"
        const val KEY_BASE_URL = "base_url"
        const val KEY_API_TOKEN = "api_token"
    }
}
