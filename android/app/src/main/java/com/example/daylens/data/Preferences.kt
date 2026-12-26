package com.example.daylens.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first

private val Context.daylensDataStore by preferencesDataStore(name = "settings")
enum class ThemeMode { SYSTEM, LIGHT, DARK }
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val historyStart: Long = 0,
    val lastSync: Long = 0,
    val cloudEnabled: Boolean = false,
    val cloudUploaded: Long = 0,
    val cloudError: String? = null,
    val cloudErrorAt: Long = 0,
    val deviceName: String? = null
)
class Preferences(context: Context) {
    private val store = context.applicationContext.daylensDataStore
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val historyStart = longPreferencesKey("history_start")
        val purgedHistoryStart = longPreferencesKey("purged_history_start")
        val lastSync = longPreferencesKey("last_sync")
        val cloudEnabled = booleanPreferencesKey("cloud_enabled")
        val cloudUploaded = longPreferencesKey("cloud_uploaded")
        val cloudError = stringPreferencesKey("cloud_error")
        val cloudErrorAt = longPreferencesKey("cloud_error_at")
        val deviceName = stringPreferencesKey("device_name")
    }
    val values = store.data.map {
        Settings(
            runCatching { ThemeMode.valueOf(it[Keys.theme] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            it[Keys.historyStart] ?: 0, it[Keys.lastSync] ?: 0,
            it[Keys.cloudEnabled] ?: false, it[Keys.cloudUploaded] ?: 0, it[Keys.cloudError],
            it[Keys.cloudErrorAt] ?: 0, it[Keys.deviceName]
        )
    }
    suspend fun theme(value: ThemeMode) { store.edit { it[Keys.theme] = value.name } }
    suspend fun deviceName(value: String) {
        val name = value.trim()
        require(name.isNotEmpty() && name.length <= MAX_DEVICE_NAME_LENGTH)
        store.edit { it[Keys.deviceName] = name }
    }
    suspend fun synced(time: Long) { store.edit { it[Keys.lastSync] = time } }
    suspend fun needsHistoryPurge(cutoff: Long) = store.data.first()[Keys.purgedHistoryStart] != cutoff
    suspend fun historyPurged(cutoff: Long) { store.edit { it[Keys.purgedHistoryStart] = cutoff } }
    suspend fun cloudEnabled(enabled: Boolean) {
        store.edit { it[Keys.cloudEnabled] = enabled; it.remove(Keys.cloudError); it.remove(Keys.cloudErrorAt) }
    }
    suspend fun cloudSuccess(time: Long) {
        store.edit { it[Keys.cloudUploaded] = time; it.remove(Keys.cloudError); it.remove(Keys.cloudErrorAt) }
    }
    suspend fun clearCloudError() {
        store.edit { it.remove(Keys.cloudError); it.remove(Keys.cloudErrorAt) }
    }
    suspend fun cloudFailure(message: String) {
        store.edit { it[Keys.cloudError] = message; it[Keys.cloudErrorAt] = System.currentTimeMillis() }
    }
}
