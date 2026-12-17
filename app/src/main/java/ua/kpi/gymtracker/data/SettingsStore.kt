package ua.kpi.gymtracker.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class Settings(
    val token: String? = null,
    val email: String? = null,
    val revision: Long = 0,
    val serverUrl: String = DEFAULT_SERVER_URL,
    val restSeconds: Int = 90,
    val lastSyncAt: Long = 0
) {
    val signedIn: Boolean get() = token != null

    companion object {
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8080"
    }
}

class SettingsStore(private val store: DataStore<Preferences>) {

    val settings: Flow<Settings> = store.data.map { prefs ->
        Settings(
            token = prefs[TOKEN],
            email = prefs[EMAIL],
            revision = prefs[REVISION] ?: 0,
            serverUrl = prefs[SERVER_URL] ?: Settings.DEFAULT_SERVER_URL,
            restSeconds = prefs[REST_SECONDS] ?: 90,
            lastSyncAt = prefs[LAST_SYNC] ?: 0
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun signIn(token: String, email: String) {
        store.edit {
            it[TOKEN] = token
            it[EMAIL] = email
            it[REVISION] = 0
            it.remove(LAST_SYNC)
        }
    }

    suspend fun signOut() {
        store.edit {
            it.remove(TOKEN)
            it.remove(EMAIL)
            it.remove(REVISION)
            it.remove(LAST_SYNC)
        }
    }

    suspend fun saveSync(revision: Long, time: Long) {
        store.edit {
            it[REVISION] = revision
            it[LAST_SYNC] = time
        }
    }

    suspend fun setServerUrl(url: String) {
        store.edit { it[SERVER_URL] = url }
    }

    suspend fun setRestSeconds(seconds: Int) {
        store.edit { it[REST_SECONDS] = seconds }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val EMAIL = stringPreferencesKey("email")
        val REVISION = longPreferencesKey("revision")
        val SERVER_URL = stringPreferencesKey("server_url")
        val REST_SECONDS = intPreferencesKey("rest_seconds")
        val LAST_SYNC = longPreferencesKey("last_sync")
    }
}
