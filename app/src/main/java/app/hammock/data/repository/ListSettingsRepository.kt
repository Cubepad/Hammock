package app.hammock.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.hammock.di.ListPrefsDataStore
import app.hammock.domain.model.ListViewSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/** Remembers each list's filter, sort and layout choice. */
@Singleton
class ListSettingsRepository @Inject constructor(@ListPrefsDataStore private val dataStore: DataStore<Preferences>) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observe(listId: Long): Flow<ListViewSettings> = dataStore.data
        .map { prefs -> prefs[key(listId)]?.let(::decode) ?: ListViewSettings() }
        .distinctUntilChanged()

    suspend fun update(listId: Long, change: (ListViewSettings) -> ListViewSettings) {
        dataStore.edit { prefs ->
            val current = prefs[key(listId)]?.let(::decode) ?: ListViewSettings()
            prefs[key(listId)] = json.encodeToString(ListViewSettings.serializer(), change(current))
        }
    }

    suspend fun clear(listId: Long) {
        dataStore.edit { it.remove(key(listId)) }
    }

    private fun decode(value: String): ListViewSettings? =
        runCatching { json.decodeFromString(ListViewSettings.serializer(), value) }.getOrNull()

    private fun key(listId: Long) = stringPreferencesKey("list_$listId")
}
