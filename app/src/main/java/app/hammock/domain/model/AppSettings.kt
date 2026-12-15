package app.hammock.domain.model

/** Light, dark, or whatever the system uses. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The user's app-wide settings. */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Wallpaper (dynamic) colour instead of the sunset palette. */
    val dynamicColor: Boolean = false,
    /** Notify when something on a Want to list is released; the worker reads this. */
    val releaseAlerts: Boolean = false
)
