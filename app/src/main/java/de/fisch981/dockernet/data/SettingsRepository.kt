package de.fisch981.dockernet.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dockernet_settings")

data class AppSettings(
    val serverUrl: String = "https://contrack.server1.lokal",
    val trustLocalTls: Boolean = true,
    val mockMode: Boolean = false,
    val defaultHistorySeconds: Long = 300L,
    val groupInternet: Boolean = false,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val TRUST_LOCAL_TLS = booleanPreferencesKey("trust_local_tls")
        val MOCK_MODE = booleanPreferencesKey("mock_mode")
        val DEFAULT_HISTORY_SECONDS = longPreferencesKey("default_history_seconds")
        val GROUP_INTERNET = booleanPreferencesKey("group_internet")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val rawUrl = prefs[Keys.SERVER_URL]
        val migratedUrl = when (rawUrl) {
            null, "", "https://dockernet.server1.lokal" -> "https://contrack.server1.lokal"
            else -> rawUrl
        }
        AppSettings(
            serverUrl = migratedUrl,
            trustLocalTls = prefs[Keys.TRUST_LOCAL_TLS] ?: true,
            mockMode = prefs[Keys.MOCK_MODE] ?: false,
            defaultHistorySeconds = prefs[Keys.DEFAULT_HISTORY_SECONDS] ?: 300L,
            groupInternet = prefs[Keys.GROUP_INTERNET] ?: false,
        )
    }

    suspend fun updateServerUrl(url: String) {
        context.dataStore.edit { it[Keys.SERVER_URL] = url.trim().trimEnd('/') }
    }

    suspend fun updateTrustLocalTls(trust: Boolean) {
        context.dataStore.edit { it[Keys.TRUST_LOCAL_TLS] = trust }
    }

    suspend fun updateMockMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MOCK_MODE] = enabled }
    }

    suspend fun updateDefaultHistorySeconds(seconds: Long) {
        context.dataStore.edit { it[Keys.DEFAULT_HISTORY_SECONDS] = seconds }
    }

    suspend fun updateGroupInternet(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GROUP_INTERNET] = enabled }
    }
}
