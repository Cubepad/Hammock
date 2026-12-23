package app.hammock.domain.rules

import app.hammock.domain.model.ThemeRecipe
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/** Rules for making themes. */
object ThemeRules {
    const val MAX_NAME = 24
    private const val MIN_HUE_JUMP = 40
    private val VIBRANCIES = 45..90
    private val ACCENT_SIZES = 25..120

    /**
     * A theme from a roll of the dice. The colour always lands well away from the [current] one, so
     * every roll looks different, and it's never so grey or so close in accent that it looks dull.
     */
    fun random(current: ThemeRecipe, random: Random = Random.Default): ThemeRecipe {
        val jump = random.nextInt(MIN_HUE_JUMP, ThemeRecipe.FULL_TURN - MIN_HUE_JUMP + 1)
        return ThemeRecipe(
            hue = (current.hue + jump).mod(ThemeRecipe.FULL_TURN),
            vibrancy = random.nextInt(VIBRANCIES.first, VIBRANCIES.last + 1),
            accent = random.nextInt(ACCENT_SIZES.first, ACCENT_SIZES.last + 1) * if (random.nextBoolean()) 1 else -1
        )
    }

    /** How far apart two hues are, the short way round. */
    fun hueDistance(a: Int, b: Int): Int = abs(a - b).mod(ThemeRecipe.FULL_TURN).let {
        min(it, ThemeRecipe.FULL_TURN - it)
    }
}
