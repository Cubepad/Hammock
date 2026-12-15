package app.hammock.data.remote.igdb

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.first

data class StoredToken(val accessToken: String, val expiresAt: Instant)

interface IgdbTokenStore {
    suspend fun read(): StoredToken?
    suspend fun write(token: StoredToken?)
}

class DataStoreIgdbTokenStore @Inject constructor(private val dataStore: DataStore<Preferences>) : IgdbTokenStore {
    override suspend fun read(): StoredToken? {
        val prefs = dataStore.data.first()
        val token = prefs[TOKEN] ?: return null
        val expiresAt = prefs[EXPIRES_AT] ?: return null
        return StoredToken(token, Instant.ofEpochMilli(expiresAt))
    }

    override suspend fun write(token: StoredToken?) {
        dataStore.edit {
            if (token == null) {
                it.remove(TOKEN)
                it.remove(EXPIRES_AT)
            } else {
                it[TOKEN] = token.accessToken
                it[EXPIRES_AT] = token.expiresAt.toEpochMilli()
            }
        }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("igdb_access_token")
        val EXPIRES_AT = longPreferencesKey("igdb_token_expires_at")
    }
}
