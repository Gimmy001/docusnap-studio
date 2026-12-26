package com.docusnap.studio.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "docusnap_prefs")

/**
 * Persists theme preference and tracks usage counts + recency for the
 * "Frequently Used & Recent Tools" top-6 horizontal row on Studio Home.
 */
class PreferencesManager(private val context: Context) {

    companion object {
        private val DARK_MODE_KEY = booleanPreferencesKey("dark_mode_enabled")
        private val TOOL_COUNTS_KEY = stringPreferencesKey("tool_usage_counts")
        private val RECENT_TOOLS_KEY = stringPreferencesKey("recent_tool_ids")
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[DARK_MODE_KEY] ?: false
    }

    val topToolIds: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val countsMap = parseCounts(prefs[TOOL_COUNTS_KEY].orEmpty())
        val recents = prefs[RECENT_TOOLS_KEY]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            .orEmpty()

        val sortedByUsage = countsMap.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { recents.indexOf(it.key).let { idx -> if (idx == -1) Int.MAX_VALUE else idx } }
            )
            .map { it.key }

        val combined = LinkedHashSet<String>()
        combined.addAll(sortedByUsage)
        combined.addAll(recents)
        combined.addAll(ToolRegistry.defaultFrequentIds)
        combined.filter { ToolRegistry.findById(it) != null }.take(6)
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[DARK_MODE_KEY] = enabled
        }
    }

    suspend fun recordToolUsage(toolId: String) {
        context.dataStore.edit { prefs ->
            val counts = parseCounts(prefs[TOOL_COUNTS_KEY].orEmpty()).toMutableMap()
            counts[toolId] = (counts[toolId] ?: 0) + 1
            prefs[TOOL_COUNTS_KEY] = counts.entries.joinToString(";") { "${it.key}:${it.value}" }

            val currentRecents = prefs[RECENT_TOOLS_KEY]
                ?.split(",")
                ?.filter { it.isNotBlank() && it != toolId }
                .orEmpty()
            val updatedRecents = (listOf(toolId) + currentRecents).take(12)
            prefs[RECENT_TOOLS_KEY] = updatedRecents.joinToString(",")
        }
    }

    private fun parseCounts(raw: String): Map<String, Int> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val count = parts[1].toIntOrNull()
                if (count != null && parts[0].isNotBlank()) parts[0] to count else null
            } else null
        }.toMap()
    }
}
