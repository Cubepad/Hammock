package app.hammock.domain.model

/** Light, dark, or whatever the system uses. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The user's app-wide settings. */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** The colours the app wears. */
    val colours: ColourTheme = ColourTheme.Hammock,
    /** The themes the user made, oldest first. */
    val customThemes: List<CustomTheme> = emptyList(),
    /** Notify when something on a Want to list is released; the worker reads this. */
    val releaseAlerts: Boolean = false
)
