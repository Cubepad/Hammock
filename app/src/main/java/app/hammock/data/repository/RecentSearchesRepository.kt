package app.hammock.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.hammock.di.SettingsDataStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The last few searches that led somewhere (a title opened or saved), newest first. Kept on the
 * phone only, in the settings DataStore, and never sent anywhere.
 */
interface RecentSearchStore {
    fun observe(): Flow<List<String>>

    suspend fun add(query: String)

    suspend fun clear()
}

@Singleton
class RecentSearchesRepository @Inject constructor(@SettingsDataStore private val dataStore: DataStore<Preferences>) :
    RecentSearchStore {
    override fun observe(): Flow<List<String>> = dataStore.data
        .map { prefs -> RecentSearches.decode(prefs[KEY]) }
        .distinctUntilChanged()

    override suspend fun add(query: String) {
        dataStore.edit { prefs ->
            prefs[KEY] = RecentSearches.encode(RecentSearches.add(RecentSearches.decode(prefs[KEY]), query))
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(KEY) }
    }

    private companion object {
        val KEY = stringPreferencesKey("recent_searches")
    }
}

/** The rules for the recent list, kept pure so they can be tested on their own. */
object RecentSearches {
    const val MAX = 8
    private const val SEPARATOR = '\n'

    /** Puts [query] first, drops an earlier copy (ignoring case, spaces and end punctuation), keeps [MAX]. */
    fun add(current: List<String>, query: String): List<String> {
        // Stray end punctuation ("dune.") would otherwise keep a near-copy of the same search.
        val clean = query.trim().trimEnd('.', ',', ';', ':', '!', '?').trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return current
        return (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(MAX)
    }

    fun encode(list: List<String>): String = list.joinToString(SEPARATOR.toString())

    fun decode(value: String?): List<String> =
        value?.split(SEPARATOR)?.map(String::trim)?.filter(String::isNotEmpty)?.take(MAX).orEmpty()
}
