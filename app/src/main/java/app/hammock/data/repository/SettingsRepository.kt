package app.hammock.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.hammock.di.SettingsDataStore
import app.hammock.domain.model.AppSettings
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.CustomTheme
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.ThemeMode
import app.hammock.domain.model.WaitingSort
import app.hammock.domain.rules.ThemeRules
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/** Theme, colours (with the themes the user made) and release alerts, kept in their own DataStore. */
@Singleton
class SettingsRepository @Inject constructor(@SettingsDataStore private val dataStore: DataStore<Preferences>) {
    val settings: Flow<AppSettings> = dataStore.data
        .map { prefs ->
            val custom = prefs.customThemes()
            AppSettings(
                theme = prefs[THEME]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                    ?: ThemeMode.SYSTEM,
                colours = prefs.colours(custom),
                customThemes = custom,
                releaseAlerts = prefs[RELEASE_ALERTS] ?: false
            )
        }
        .distinctUntilChanged()

    suspend fun setTheme(mode: ThemeMode) {
        dataStore.edit { it[THEME] = mode.name }
    }

    suspend fun setColours(theme: ColourTheme) {
        dataStore.edit { it[COLOURS] = theme.key }
    }

    /** Saves a theme the user made, new or changed, and puts it on. */
    suspend fun saveTheme(theme: CustomTheme) {
        dataStore.edit { prefs ->
            val current = prefs.customThemes()
            val next = if (current.any { it.id == theme.id }) {
                current.map { if (it.id == theme.id) theme else it }
            } else {
                current + theme
            }
            prefs[CUSTOM_THEMES] = Json.encodeToString(next)
            prefs[COLOURS] = ColourTheme.Custom(theme).key
        }
    }

    /**
     * Adds [themes] from a backup, keeping any of the same id that's already here. If the app is still
     * in its own colours, it also puts on the theme saved as [wearing].
     */
    suspend fun addThemes(themes: List<CustomTheme>, wearing: String?) {
        dataStore.edit { prefs ->
            val current = prefs.customThemes()
            val known = current.map { it.id }.toSet()
            val new = themes
                .filter { it.id.isNotBlank() && it.name.isNotBlank() && it.id !in known }
                .distinctBy { it.id }
                .map { CustomTheme(it.id, it.name.trim().take(ThemeRules.MAX_NAME), it.recipe.coerced()) }
            if (new.isNotEmpty()) prefs[CUSTOM_THEMES] = Json.encodeToString(current + new)
            if (wearing != null && prefs.colours(current) == ColourTheme.Hammock) {
                prefs[COLOURS] = ColourTheme.from(wearing, current + new).key
            }
        }
    }

    /** Removes a theme the user made. If it was on, the app goes back to its own sunset. */
    suspend fun deleteTheme(id: String) {
        dataStore.edit { prefs ->
            val wearing = prefs.colours(prefs.customThemes())
            prefs[CUSTOM_THEMES] = Json.encodeToString(prefs.customThemes().filterNot { it.id == id })
            if (wearing is ColourTheme.Custom && wearing.theme.id == id) prefs[COLOURS] = ColourTheme.Hammock.key
        }
    }

    /** The saved choice. Before themes there was only a wallpaper switch, which still counts. */
    private fun Preferences.colours(custom: List<CustomTheme>): ColourTheme = when {
        this[COLOURS] == null && this[DYNAMIC_COLOR] == true -> ColourTheme.Wallpaper
        else -> ColourTheme.from(this[COLOURS], custom)
    }

    private fun Preferences.customThemes(): List<CustomTheme> = this[CUSTOM_THEMES]
        ?.let { runCatching { Json.decodeFromString<List<CustomTheme>>(it) }.getOrNull() }
        .orEmpty()
        .map { it.copy(recipe = it.recipe.coerced()) }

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
        val COLOURS = stringPreferencesKey("colour_theme")
        val CUSTOM_THEMES = stringPreferencesKey("custom_themes")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val RELEASE_ALERTS = booleanPreferencesKey("release_alerts")
        val LAST_RELEASE_CHECK = stringPreferencesKey("last_release_check")
        val EPISODE_STILLS = booleanPreferencesKey("episode_stills")

        fun sortKey(type: MediaType) = stringPreferencesKey("waiting_sort_${type.name}")
    }
}
