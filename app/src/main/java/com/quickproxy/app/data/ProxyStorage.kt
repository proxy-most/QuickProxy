package com.quickproxy.app.data

import android.content.Context
import com.quickproxy.app.model.ProxyConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ProxyStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun loadSavedProxies(): List<ProxyConfig> {
        val raw = prefs.getString(KEY_PROXIES, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<ProxyConfig>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveProxy(config: ProxyConfig): List<ProxyConfig> {
        val current = loadSavedProxies().toMutableList()
        // Deduplicate by protocol + host + port + username
        current.removeAll {
            it.protocol == config.protocol &&
                it.host.equals(config.host, ignoreCase = true) &&
                it.port == config.port &&
                it.username == config.username
        }
        current.add(0, config)
        val trimmed = current.take(MAX_SAVED)
        persist(trimmed)
        return trimmed
    }

    fun deleteProxy(id: String): List<ProxyConfig> {
        val updated = loadSavedProxies().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    fun saveLastInput(raw: String) {
        prefs.edit().putString(KEY_LAST_INPUT, raw).apply()
    }

    fun loadLastInput(): String {
        return prefs.getString(KEY_LAST_INPUT, "").orEmpty()
    }

    private fun persist(list: List<ProxyConfig>) {
        prefs.edit().putString(KEY_PROXIES, json.encodeToString(list)).apply()
    }

    companion object {
        private const val PREFS_NAME = "quickproxy_prefs"
        private const val KEY_PROXIES = "saved_proxies"
        private const val KEY_LAST_INPUT = "last_input"
        private const val MAX_SAVED = 20
    }
}
