package app.hammock.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hammock.domain.model.MediaType

/** Chip background and text/icon colour for one media type. */
@Immutable
data class MediaTint(val container: Color, val content: Color)

@Immutable
data class MediaTints(val movie: MediaTint, val tv: MediaTint, val book: MediaTint, val game: MediaTint) {
    fun forType(type: MediaType): MediaTint =
        when (type) {
            MediaType.MOVIE -> movie
            MediaType.TV -> tv
            MediaType.BOOK -> book
            MediaType.GAME -> game
        }
}

/** Colours of the sunset sky drawn behind headers. */
@Immutable
data class SunsetColors(
    val skyTop: Color,
    val skyMid: Color,
    val horizon: Color,
    val sunCore: Color,
    val sunGlow: Color,
    /** The far wave of the horizon; the near wave is the background colour. */
    val waveBack: Color
)

/**
 * 4 dp spacing grid, plus the four distances every screen uses:
 * [screenEdge] to the screen side, [section] between sections, [gutter] between cards and between
 * a heading and its content, [card] inside a card.
 */
@Immutable
data class Spacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    /** Horizontal padding between screen content and the screen edge. */
    val screenEdge: Dp = 20.dp,
    /** Between one section and the next. */
    val section: Dp = 32.dp,
    /** Between cards in a stack or row, and between a heading and what it heads. */
    val gutter: Dp = 12.dp,
    /** Inside a card. */
    val card: Dp = 16.dp
)

/** Hammock design tokens that Material's theme has no slot for. Read through [HammockTheme]. */
@Immutable
data class HammockTokens(
    val isDark: Boolean,
    val spacing: Spacing = Spacing(),
    /** Posters everywhere, at any size. */
    val posterCorner: Dp = 12.dp,
    /** Every content card: grouped details, result rows, list cards, notices. */
    val cardCorner: Dp = 24.dp,
    /** The one feature card per screen (the poster-backed card). */
    val featureCorner: Dp = 32.dp,
    val mediaTints: MediaTints,
    val sunset: SunsetColors,
    /** True when the user turned animations off; skip decorative motion when set. */
    val reduceMotion: Boolean = false,
    /** Minimum touch target for anything tappable. */
    val minTouchTarget: Dp = 48.dp
) {
    val posterShape: RoundedCornerShape get() = RoundedCornerShape(posterCorner)
    val cardShape: RoundedCornerShape get() = RoundedCornerShape(cardCorner)
    val featureShape: RoundedCornerShape get() = RoundedCornerShape(featureCorner)
}

fun hammockTokens(
    darkTheme: Boolean,
    reduceMotion: Boolean = false,
    sunset: SunsetColors = if (darkTheme) DarkSunset else LightSunset,
    mediaTints: MediaTints = if (darkTheme) DarkMediaTints else LightMediaTints
): HammockTokens =
    HammockTokens(
        isDark = darkTheme,
        mediaTints = mediaTints,
        sunset = sunset,
        reduceMotion = reduceMotion
    )

/** Media-type chips in a theme's own colours: one container role each. */
internal fun schemeTints(scheme: ColorScheme) = MediaTints(
    movie = MediaTint(scheme.tertiaryContainer, scheme.onTertiaryContainer),
    tv = MediaTint(scheme.primaryContainer, scheme.onPrimaryContainer),
    book = MediaTint(scheme.secondaryContainer, scheme.onSecondaryContainer),
    game = MediaTint(scheme.surfaceContainerHighest, scheme.onSurface)
)

/**
 * The sky in any theme's colours: the same three bands as the sunset (high sky, middle, horizon),
 * taken from the tertiary, secondary and primary containers, so the header matches the rest.
 */
internal fun schemeSky(scheme: ColorScheme, darkTheme: Boolean): SunsetColors {
    val bg = scheme.background
    return if (darkTheme) {
        SunsetColors(
            // Dark skies stay close to the background, so the glow fades into the page smoothly.
            skyTop = lerp(scheme.tertiaryContainer, bg, DARK_TOP_TOWARD_BG),
            skyMid = lerp(scheme.secondaryContainer, bg, DARK_SKY_TOWARD_BG),
            horizon = lerp(scheme.primaryContainer, bg, DARK_SKY_TOWARD_BG),
            sunCore = scheme.primary,
            sunGlow = scheme.tertiary,
            waveBack = scheme.surfaceContainer
        )
    } else {
        SunsetColors(
            skyTop = scheme.tertiaryContainer,
            skyMid = scheme.secondaryContainer,
            horizon = lerp(scheme.primaryContainer, bg, LIGHT_HORIZON_TOWARD_BG),
            sunCore = scheme.primary,
            sunGlow = scheme.tertiary,
            waveBack = scheme.surfaceContainer
        )
    }
}

private const val DARK_TOP_TOWARD_BG = 0.55f
private const val DARK_SKY_TOWARD_BG = 0.5f
private const val LIGHT_HORIZON_TOWARD_BG = 0.3f

val LocalHammockTokens = staticCompositionLocalOf { hammockTokens(darkTheme = false) }
