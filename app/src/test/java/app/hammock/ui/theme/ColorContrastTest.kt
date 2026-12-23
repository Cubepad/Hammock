package app.hammock.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.ThemePreset
import app.hammock.domain.model.ThemeRecipe
import app.hammock.ui.detail.posterColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the sunset schemes and media tints against WCAG text contrast (4.5:1 for body text). */
class ColorContrastTest {
    private fun contrast(
        a: Color,
        b: Color
    ): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun textPairs(s: ColorScheme): Map<String, Pair<Color, Color>> =
        mapOf(
            "onPrimary/primary" to (s.onPrimary to s.primary),
            "onPrimaryContainer/primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
            "onSecondary/secondary" to (s.onSecondary to s.secondary),
            "onSecondaryContainer/secondaryContainer" to (s.onSecondaryContainer to s.secondaryContainer),
            "onTertiary/tertiary" to (s.onTertiary to s.tertiary),
            "onTertiaryContainer/tertiaryContainer" to (s.onTertiaryContainer to s.tertiaryContainer),
            "onError/error" to (s.onError to s.error),
            "onBackground/background" to (s.onBackground to s.background),
            "primary/background" to (s.primary to s.background),
            "primary/surfaceContainerLowest" to (s.primary to s.surfaceContainerLowest),
            "onSurfaceVariant/surface" to (s.onSurfaceVariant to s.surface),
            "onSurfaceVariant/surfaceContainerLowest" to (s.onSurfaceVariant to s.surfaceContainerLowest),
            "onSurfaceVariant/surfaceContainer" to (s.onSurfaceVariant to s.surfaceContainer),
            "onSurfaceVariant/surfaceContainerHighest" to (s.onSurfaceVariant to s.surfaceContainerHighest),
            "onSurface/surfaceContainerHighest" to (s.onSurface to s.surfaceContainerHighest),
            "error/surface" to (s.error to s.surface),
            "inversePrimary/inverseSurface" to (s.inversePrimary to s.inverseSurface)
        )

    private fun assertAllPass(
        name: String,
        pairs: Map<String, Pair<Color, Color>>,
        min: Double = 4.5
    ) {
        val failures =
            pairs.mapNotNull { (label, pair) ->
                val ratio = contrast(pair.first, pair.second)
                if (ratio < min) "$label = ${"%.2f".format(ratio)}" else null
            }
        assertTrue("$name below $min:1 -> $failures", failures.isEmpty())
    }

    @Test
    fun lightSchemeTextMeetsContrast() = assertAllPass("light", textPairs(HammockLightColors))

    @Test
    fun darkSchemeTextMeetsContrast() = assertAllPass("dark", textPairs(HammockDarkColors))

    @Test
    fun mediaTintChipsMeetContrast() {
        listOf("light" to LightMediaTints, "dark" to DarkMediaTints).forEach { (mode, tints) ->
            assertAllPass(
                "$mode tints",
                MediaType.entries.associate { type ->
                    val tint = tints.forType(type)
                    type.name to (tint.content to tint.container)
                }
            )
        }
    }

    /** Item detail takes its accents from the poster; every seed must still give readable text. */
    @Test
    fun posterDerivedSchemesMeetContrast() {
        val seeds = listOf(
            Color(0xFFD32F2F), Color(0xFFFFEB3B), Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFF8E24AA),
            Color(0xFF795548), Color(0xFF00BCD4), Color(0xFF111111), Color(0xFFF5F5F5), Color(0xFFFF9800)
        )
        seeds.forEach { seed ->
            assertAllPass("light poster $seed", textPairs(posterColorScheme(seed, HammockLightColors, isDark = false)))
            assertAllPass("dark poster $seed", textPairs(posterColorScheme(seed, HammockDarkColors, isDark = true)))
        }
    }

    /** Any theme the maker can make stays readable, on the page, the cards, the chips and the sky. */
    @Test
    fun everyThemeMeetsContrast() {
        val made = (0 until 360 step 20).flatMap { hue ->
            listOf(0, 50, 100).flatMap { vibrancy ->
                listOf(-180, -90, 60, 150).map { ThemeRecipe(hue, vibrancy, it) }
            }
        }
        (ThemePreset.entries.map { it.recipe } + made).forEach { recipe ->
            listOf(true, false).forEach { dark ->
                val (scheme, sky, tints) = recipeColors(recipe, dark)
                assertAllPass("$recipe dark=$dark", textPairs(scheme))
                assertAllPass(
                    "$recipe dark=$dark sky",
                    listOf(sky.skyTop, sky.skyMid, sky.horizon).flatMapIndexed { i, band ->
                        listOf(
                            "onBackground/band$i" to (scheme.onBackground to band),
                            "onSurfaceVariant/band$i" to (scheme.onSurfaceVariant to band)
                        )
                    }.toMap()
                )
                assertAllPass(
                    "$recipe dark=$dark chips",
                    MediaType.entries.associate { tints.forType(it).let { t -> it.name to (t.content to t.container) } }
                )
            }
        }
    }

    /** Header text sits on the sunset sky. */
    @Test
    fun textOnSunsetSkyMeetsContrast() {
        listOf(Triple("light", HammockLightColors, LightSunset), Triple("dark", HammockDarkColors, DarkSunset))
            .forEach { (mode, scheme, sky) ->
                assertAllPass(
                    "$mode sky",
                    listOf(sky.skyTop, sky.skyMid, sky.horizon).flatMapIndexed { i, band ->
                        listOf(
                            "onBackground/band$i" to (scheme.onBackground to band),
                            "onSurfaceVariant/band$i" to (scheme.onSurfaceVariant to band)
                        )
                    }.toMap()
                )
            }
    }
}
