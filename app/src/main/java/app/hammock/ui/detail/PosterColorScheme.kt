package app.hammock.ui.detail

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import app.hammock.domain.model.Source
import app.hammock.ui.components.PosterSeeds
import app.hammock.ui.components.rememberPosterSeed
import app.hammock.ui.theme.HammockTheme
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.ktx.animateColorScheme

/**
 * Builds a colour scheme from a seed taken from the poster. Every role comes from the poster's
 * tonal palette, background and surfaces included, so the whole page sits in one colour family:
 * near-neutral surfaces with the poster's hue, and the poster's accent on buttons and progress.
 * Only the error roles stay Hammock's. ColorContrastTest checks text contrast for many seeds.
 */
fun posterColorScheme(seed: Color, base: ColorScheme, isDark: Boolean): ColorScheme = dynamicColorScheme(
    seedColor = seed,
    isDark = isDark,
    style = PaletteStyle.TonalSpot,
    modifyColorScheme = {
        it.copy(
            error = base.error,
            onError = base.onError,
            errorContainer = base.errorContainer,
            onErrorContainer = base.onErrorContainer
        )
    }
)

/**
 * The scheme for one poster. The seed is usually ready before the page opens (posters work it out
 * as they appear in lists, see [PosterSeeds]), so the page starts in the poster's colours. If not,
 * it is read from the cached poster and blended in quickly; with no poster, Hammock's own scheme stays.
 */
@Composable
fun rememberPosterColorScheme(source: Source, imageRef: String?): ColorScheme {
    val base = MaterialTheme.colorScheme
    val isDark = HammockTheme.tokens.isDark
    val seed = rememberPosterSeed(source, imageRef)
    // A seed already in the cache switches at once (the item itself arrives a frame or two after
    // the page opens); only a seed worked out late is blended in.
    val cached = remember(source, imageRef) { imageRef?.let { PosterSeeds.get(PosterSeeds.key(source, it)) } != null }
    val target = remember(seed, base, isDark) { seed?.let { posterColorScheme(it, base, isDark) } ?: base }
    return animateColorScheme(target, { if (cached) snap() else tween(BLEND_MS) })
}

private const val BLEND_MS = 220
