package app.hammock.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.hammock.di.SettingsDataStore
import app.hammock.domain.model.AppSettings
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.ThemeMode
import app.hammock.domain.model.WaitingSort
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Theme, wallpaper colour and release alerts, kept in their own DataStore. */
@Singleton
class SettingsRepository @Inject constructor(@SettingsDataStore private val dataStore: DataStore<Preferences>) {
    val settings: Flow<AppSettings> = dataStore.data
        .map { prefs ->
            AppSettings(
                theme = prefs[THEME]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                    ?: ThemeMode.SYSTEM,
                dynamicColor = prefs[DYNAMIC_COLOR] ?: false,
                releaseAlerts = prefs[RELEASE_ALERTS] ?: false
            )
        }
        .distinctUntilChanged()

    suspend fun setTheme(mode: ThemeMode) {
        dataStore.edit { it[THEME] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    }

    suspend fun setReleaseAlerts(enabled: Boolean) {
        dataStore.edit { it[RELEASE_ALERTS] = enabled }
    }

    /** Whether TV episode lists show each episode's still. Off by default. */
    val episodeStills: Flow<Boolean> = dataStore.data.map { it[EPISODE_STILLS] ?: false }.distinctUntilChanged()

    suspend fun setEpisodeStills(show: Boolean) {
        dataStore.edit { it[EPISODE_STILLS] = show }
    }

    /** How a shelf orders what's waiting on it; each media type keeps its own. */
    fun waitingSort(type: MediaType): Flow<WaitingSort> = dataStore.data
        .map { prefs -> WaitingSort.entries.firstOrNull { it.name == prefs[sortKey(type)] } ?: WaitingSort.RECENT }
        .distinctUntilChanged()

    suspend fun setWaitingSort(type: MediaType, sort: WaitingSort) {
        dataStore.edit { it[sortKey(type)] = sort.name }
    }

    /** The day release alerts last checked, so the next check only reports what is newer. */
    suspend fun lastReleaseCheck(): LocalDate? =
        dataStore.data.first()[LAST_RELEASE_CHECK]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    suspend fun setLastReleaseCheck(date: LocalDate) {
        dataStore.edit { it[LAST_RELEASE_CHECK] = date.toString() }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val RELEASE_ALERTS = booleanPreferencesKey("release_alerts")
        val LAST_RELEASE_CHECK = stringPreferencesKey("last_release_check")
        val EPISODE_STILLS = booleanPreferencesKey("episode_stills")

        fun sortKey(type: MediaType) = stringPreferencesKey("waiting_sort_${type.name}")
    }
}
