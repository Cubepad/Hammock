package app.hammock.domain

import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.CustomTheme
import app.hammock.domain.model.ThemePreset
import app.hammock.domain.model.ThemeRecipe
import app.hammock.domain.rules.ThemeRules
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeRulesTest {
    @Test
    fun everyRollLooksDifferentAndStaysInRange() {
        val random = Random(7)
        var current = ThemeRecipe(350, 50, 60)
        repeat(500) {
            val next = ThemeRules.random(current, random)
            assertEquals(next, next.coerced())
            assertTrue("$current -> $next", ThemeRules.hueDistance(current.hue, next.hue) >= 40)
            assertTrue(next.vibrancy >= 45)
            assertTrue(abs(next.accent) >= 25)
            current = next
        }
    }

    @Test
    fun outOfRangeRecipesAreBroughtBack() {
        assertEquals(ThemeRecipe(350, 100, -180), ThemeRecipe(-10, 400, -999).coerced())
    }

    @Test
    fun everyThemeIsFoundByItsKey() {
        val mine = CustomTheme("a1", "Mine", ThemeRecipe(10, 50, 60))
        val all = listOf(ColourTheme.Hammock, ColourTheme.Wallpaper, ColourTheme.Custom(mine)) +
            ThemePreset.entries.map { ColourTheme.Preset(it) }
        all.forEach { assertEquals(it, ColourTheme.from(it.key, listOf(mine))) }
        assertEquals(all.size, all.map { it.key }.toSet().size)
        assertEquals(ColourTheme.Hammock, ColourTheme.from("custom-a1", emptyList()))
        assertEquals(ColourTheme.Hammock, ColourTheme.from(null, emptyList()))
    }
}
