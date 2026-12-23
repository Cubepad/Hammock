package app.hammock.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.ThemeRecipe
import com.materialkolor.palettes.TonalPalette

/** Everything a colour theme sets, for light or for dark. */
@Immutable
data class ThemeColors(val scheme: ColorScheme, val sunset: SunsetColors, val mediaTints: MediaTints)

/** The colours of [theme]. The [context] is only read for wallpaper colours. */
fun themeColors(theme: ColourTheme, dark: Boolean, context: Context): ThemeColors = when (theme) {
    ColourTheme.Hammock -> if (dark) {
        ThemeColors(HammockDarkColors, DarkSunset, DarkMediaTints)
    } else {
        ThemeColors(HammockLightColors, LightSunset, LightMediaTints)
    }

    ColourTheme.Wallpaper ->
        (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).withSky(dark)

    is ColourTheme.Made -> recipeColors(theme.recipe, dark)
}

/**
 * Builds a whole theme from a [recipe]. Every role is a tone of one of four palettes: the main
 * colour, a quieter version of it, the accent, and a barely tinted neutral for the page and cards.
 * The tones are fixed, so text stays readable for any recipe (ColorContrastTest checks many).
 */
fun recipeColors(recipe: ThemeRecipe, dark: Boolean): ThemeColors {
    val chroma = recipe.vibrancy * CHROMA_PER_STEP
    val hue = recipe.hue.toDouble()
    val main = palette(hue, chroma)
    val quiet = palette(hue, chroma * QUIET)
    val accent = palette(hue + recipe.accent, chroma * ACCENT)
    val neutral = palette(hue, chroma * NEUTRAL)
    val outline = palette(hue, chroma * OUTLINE)
    return (
        if (dark) {
            darkScheme(
                main,
                quiet,
                accent,
                neutral,
                outline
            )
        } else {
            lightScheme(main, quiet, accent, neutral, outline)
        }
        )
        .withSky(dark)
}

private fun ColorScheme.withSky(dark: Boolean) = ThemeColors(this, schemeSky(this, dark), schemeTints(this))

private fun lightScheme(
    main: TonalPalette,
    quiet: TonalPalette,
    accent: TonalPalette,
    neutral: TonalPalette,
    outline: TonalPalette
) = lightColorScheme(
    primary = main[40],
    onPrimary = main[100],
    primaryContainer = main[90],
    onPrimaryContainer = main[10],
    inversePrimary = main[80],
    secondary = quiet[40],
    onSecondary = quiet[100],
    secondaryContainer = quiet[92],
    onSecondaryContainer = quiet[10],
    tertiary = accent[40],
    onTertiary = accent[100],
    tertiaryContainer = accent[90],
    onTertiaryContainer = accent[10],
    background = neutral[98],
    onBackground = neutral[10],
    surface = neutral[98],
    onSurface = neutral[10],
    surfaceVariant = outline[90],
    onSurfaceVariant = outline[30],
    surfaceTint = main[40],
    inverseSurface = neutral[20],
    inverseOnSurface = neutral[95],
    outline = outline[50],
    outlineVariant = outline[80],
    surfaceBright = neutral[98],
    surfaceDim = neutral[87],
    surfaceContainerLowest = neutral[100],
    surfaceContainerLow = neutral[96],
    surfaceContainer = neutral[94],
    surfaceContainerHigh = neutral[92],
    surfaceContainerHighest = neutral[90],
    error = HammockLightColors.error,
    onError = HammockLightColors.onError
)

private fun darkScheme(
    main: TonalPalette,
    quiet: TonalPalette,
    accent: TonalPalette,
    neutral: TonalPalette,
    outline: TonalPalette
) = darkColorScheme(
    primary = main[80],
    onPrimary = main[20],
    primaryContainer = main[30],
    onPrimaryContainer = main[90],
    inversePrimary = main[40],
    secondary = quiet[80],
    onSecondary = quiet[20],
    secondaryContainer = quiet[27],
    onSecondaryContainer = quiet[90],
    tertiary = accent[80],
    onTertiary = accent[20],
    tertiaryContainer = accent[30],
    onTertiaryContainer = accent[90],
    background = neutral[6],
    onBackground = neutral[90],
    surface = neutral[6],
    onSurface = neutral[90],
    surfaceVariant = outline[30],
    onSurfaceVariant = outline[80],
    surfaceTint = main[80],
    inverseSurface = neutral[90],
    inverseOnSurface = neutral[20],
    outline = outline[60],
    outlineVariant = outline[30],
    surfaceBright = neutral[24],
    surfaceDim = neutral[6],
    surfaceContainerLowest = neutral[4],
    surfaceContainerLow = neutral[10],
    surfaceContainer = neutral[12],
    surfaceContainerHigh = neutral[17],
    surfaceContainerHighest = neutral[22],
    error = HammockDarkColors.error,
    onError = HammockDarkColors.onError
)

/** A colour for the sliders and swatches: [hue] at [vibrancy], at a middle brightness. */
fun recipeSwatch(hue: Int, vibrancy: Int, tone: Int = SWATCH_TONE): Color =
    palette(hue.toDouble(), vibrancy * CHROMA_PER_STEP)[tone]

private fun palette(hue: Double, chroma: Double) = TonalPalette.fromHueAndChroma(hue.mod(360.0), chroma)

private operator fun TonalPalette.get(tone: Int) = Color(tone(tone))

private const val CHROMA_PER_STEP = 0.84
private const val QUIET = 0.45
private const val ACCENT = 0.8
private const val NEUTRAL = 0.12
private const val OUTLINE = 0.2
private const val SWATCH_TONE = 65

/** The three colours that stand for a theme in the picker. Much cheaper than building all of it. */
@Immutable
data class ThemeSwatch(val main: Color, val accent: Color, val quiet: Color)

fun themeSwatch(theme: ColourTheme, dark: Boolean, context: Context): ThemeSwatch {
    if (theme !is ColourTheme.Made) {
        val scheme = themeColors(theme, dark, context).scheme
        return ThemeSwatch(scheme.primary, scheme.tertiaryContainer, scheme.secondaryContainer)
    }
    val (hue, vibrancy, accent) = theme.recipe
    val chroma = vibrancy * CHROMA_PER_STEP
    return ThemeSwatch(
        main = palette(hue.toDouble(), chroma)[if (dark) 80 else 40],
        accent = palette(hue.toDouble() + accent, chroma * ACCENT)[if (dark) 30 else 90],
        quiet = palette(hue.toDouble(), chroma * QUIET)[if (dark) 27 else 92]
    )
}
