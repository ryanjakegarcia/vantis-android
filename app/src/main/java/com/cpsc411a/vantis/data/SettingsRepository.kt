package com.cpsc411a.vantis.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val baseUrl: String = DEFAULT_BASE_URL,
    val username: String = "",
    val session: String = "",
    val demoMode: Boolean = false,
    val autoRefreshSeconds: Int = 15,
    val logLines: Int = 100
) {
    /** Signed in = we hold a session cookie, or we are pretending to. */
    val signedIn: Boolean get() = demoMode || session.isNotBlank()

    companion object {
        const val DEFAULT_BASE_URL = "https://fleet.vantis.nexus"
        val REFRESH_OPTIONS = listOf(0, 5, 15, 60)
        val LOG_LINE_OPTIONS = listOf(50, 100, 300)
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vantis_settings")

/** Server address, session cookie and UI preferences, persisted with DataStore. */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val BASE_URL = stringPreferencesKey("base_url")
        val USERNAME = stringPreferencesKey("username")
        val SESSION = stringPreferencesKey("session")
        val DEMO = booleanPreferencesKey("demo_mode")
        val REFRESH = intPreferencesKey("auto_refresh_seconds")
        val LOG_LINES = intPreferencesKey("log_lines")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            baseUrl = p[Keys.BASE_URL] ?: Settings.DEFAULT_BASE_URL,
            username = p[Keys.USERNAME] ?: "",
            session = p[Keys.SESSION] ?: "",
            demoMode = p[Keys.DEMO] ?: false,
            autoRefreshSeconds = p[Keys.REFRESH] ?: 15,
            logLines = p[Keys.LOG_LINES] ?: 100
        )
    }

    suspend fun saveSession(baseUrl: String, username: String, session: String) {
        context.dataStore.edit {
            it[Keys.BASE_URL] = baseUrl
            it[Keys.USERNAME] = username
            it[Keys.SESSION] = session
            it[Keys.DEMO] = false
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEMO] = enabled }
    }

    suspend fun clearSession() {
        context.dataStore.edit {
            it.remove(Keys.SESSION)
            it[Keys.DEMO] = false
        }
    }

    suspend fun setBaseUrl(url: String) {
        context.dataStore.edit { it[Keys.BASE_URL] = url }
    }

    suspend fun setAutoRefreshSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.REFRESH] = seconds }
    }

    suspend fun setLogLines(lines: Int) {
        context.dataStore.edit { it[Keys.LOG_LINES] = lines }
    }
}
