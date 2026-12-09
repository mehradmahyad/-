package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val persianTitle: String) {
    DARK("تیره (پیش‌فرض)"),
    LIGHT("روشن"),
    SYSTEM("هماهنگ با سیستم");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hesabdar_prefs")

class ThemePreferences(context: Context) {
    private val appContext = context.applicationContext

    private val themeKey = stringPreferencesKey("theme_mode")
    private val lastSyncKey = longPreferencesKey("last_cloud_sync_millis")

    val themeModeFlow: Flow<ThemeMode> = appContext.dataStore.data.map { prefs ->
        ThemeMode.fromRaw(prefs[themeKey])
    }

    val lastSyncMillisFlow: Flow<Long?> = appContext.dataStore.data.map { prefs ->
        prefs[lastSyncKey]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.dataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun setLastSyncMillis(millis: Long) {
        appContext.dataStore.edit { prefs ->
            prefs[lastSyncKey] = millis
        }
    }
}
