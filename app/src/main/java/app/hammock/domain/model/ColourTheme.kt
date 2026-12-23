package app.hammock.domain.model

import kotlinx.serialization.Serializable

/**
 * What a theme is made from. [hue] is the main colour, 0 to 359 around the wheel; [vibrancy] is how
 * strong it is, from 0 (grey) to 100; [accent] is how far round the wheel the second colour sits,
 * from -180 to 180, which also gives the sky its other end.
 */
@Serializable
data class ThemeRecipe(val hue: Int, val vibrancy: Int, val accent: Int) {
    /** Kept within range, whatever a saved file says. */
    fun coerced() = ThemeRecipe(hue.mod(FULL_TURN), vibrancy.coerceIn(0, MAX_VIBRANCY), accent.coerceIn(ACCENTS))

    companion object {
        const val FULL_TURN = 360
        const val MAX_VIBRANCY = 100
        val ACCENTS = -180..180
    }
}

/** A theme the user made. */
@Serializable
data class CustomTheme(val id: String, val name: String, val recipe: ThemeRecipe)

/** The ready-made themes, next to Hammock's own sunset. */
enum class ThemePreset(val recipe: ThemeRecipe) {
    DUSK(ThemeRecipe(hue = 302, vibrancy = 58, accent = 60)),
    BLOSSOM(ThemeRecipe(hue = 350, vibrancy = 62, accent = -60)),
    CHERRY(ThemeRecipe(hue = 18, vibrancy = 74, accent = 45)),
    HONEY(ThemeRecipe(hue = 82, vibrancy = 60, accent = -50)),
    PINE(ThemeRecipe(hue = 150, vibrancy = 46, accent = 60)),
    LAGOON(ThemeRecipe(hue = 196, vibrancy = 50, accent = 75)),
    MIDNIGHT(ThemeRecipe(hue = 268, vibrancy = 62, accent = 45)),
    SLATE(ThemeRecipe(hue = 260, vibrancy = 8, accent = 40))
}

/** The colours the app wears. */
sealed interface ColourTheme {
    /** How the choice is saved. */
    val key: String

    /** The sunset the app comes with. */
    data object Hammock : ColourTheme {
        override val key = "hammock"
    }

    /** Colours from the phone's wallpaper. */
    data object Wallpaper : ColourTheme {
        override val key = "wallpaper"
    }

    /** A theme built from a [recipe], ready-made or the user's own. */
    sealed interface Made : ColourTheme {
        val recipe: ThemeRecipe
    }

    data class Preset(val preset: ThemePreset) : Made {
        override val key get() = "preset-${preset.name}"
        override val recipe get() = preset.recipe
    }

    data class Custom(val theme: CustomTheme) : Made {
        override val key get() = "custom-${theme.id}"
        override val recipe get() = theme.recipe
    }

    companion object {
        /** The theme saved as [key], or Hammock's own if there's none, or it has since been deleted. */
        fun from(key: String?, custom: List<CustomTheme>): ColourTheme =
            (listOf(Wallpaper) + ThemePreset.entries.map(::Preset) + custom.map(::Custom))
                .firstOrNull { it.key == key } ?: Hammock
    }
}
