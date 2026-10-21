package com.cpsc411a.shelflife.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class SortOrder(val label: String) {
    EXPIRY("Expiration date"),
    NAME("Name"),
    RECENTLY_ADDED("Recently added")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Follow system"),
    LIGHT("Light"),
    DARK("Dark")
}

data class UserSettings(
    val expiringSoonDays: Int = 3,
    val sortOrder: SortOrder = SortOrder.EXPIRY,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Persists lightweight user preferences with Jetpack DataStore.
 * Room holds the pantry; DataStore holds "how the user likes the app to behave".
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val EXPIRING_SOON_DAYS = intPreferencesKey("expiring_soon_days")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            expiringSoonDays = prefs[Keys.EXPIRING_SOON_DAYS] ?: 3,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
                ?: SortOrder.EXPIRY,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM
        )
    }

    suspend fun setExpiringSoonDays(days: Int) {
        context.settingsDataStore.edit { it[Keys.EXPIRING_SOON_DAYS] = days.coerceIn(1, 14) }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.settingsDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
