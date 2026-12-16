package app.hammock.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.hammock.R

// DM Sans (titleLarge and up) and Figtree (everything else), bundled as variable fonts in res/font.
// Both are licensed under the SIL Open Font License 1.1 (texts in res/raw).

private const val DM_SANS_MIN_OPSZ = 9f
private const val DM_SANS_MAX_OPSZ = 40f

/** Slightly tight tracking so DM Sans headings read as distinct from Figtree body text. */
private val HeadingLetterSpacing = (-0.01).em

/** DM Sans at one weight, with the optical-size axis matched to the style's size (capped at 40). */
private fun dmSans(
    weight: Int,
    fontSizeSp: Float
): FontFamily {
    val opsz = fontSizeSp.coerceIn(DM_SANS_MIN_OPSZ, DM_SANS_MAX_OPSZ)
    return FontFamily(
        Font(
            resId = R.font.dm_sans,
            weight = FontWeight(weight),
            variationSettings =
                FontVariation.Settings(
                    FontVariation.weight(weight),
                    FontVariation.Setting("opsz", opsz)
                )
        )
    )
}

private fun figtreeFont(weight: Int) =
    Font(
        resId = R.font.figtree,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight))
    )

internal val Figtree =
    FontFamily(
        figtreeFont(400),
        figtreeFont(500),
        figtreeFont(600),
        figtreeFont(700)
    )

private fun TextStyle.heading(
    weight: Int,
    tight: Boolean
): TextStyle =
    copy(
        fontFamily = dmSans(weight, fontSize.value),
        fontWeight = FontWeight(weight),
        letterSpacing = if (tight) HeadingLetterSpacing else letterSpacing
    )

private fun TextStyle.body(weight: Int): TextStyle =
    copy(
        fontFamily = Figtree,
        fontWeight = FontWeight(weight)
    )

private val Base = Typography()

/** A number that is the whole point of its page (year in review). Larger than any Material style. */
internal val HeroNumber: TextStyle =
    Base.displayLarge.copy(fontSize = 104.sp, lineHeight = 108.sp).heading(700, tight = true)

// Material's default sizes and line heights are kept; only families, weights and tracking change.
// Emphasized styles (Expressive) use the same family one weight step heavier.
internal val HammockTypography =
    Typography(
        displayLarge = Base.displayLarge.heading(600, tight = true),
        displayMedium = Base.displayMedium.heading(600, tight = true),
        displaySmall = Base.displaySmall.heading(600, tight = true),
        headlineLarge = Base.headlineLarge.heading(600, tight = true),
        headlineMedium = Base.headlineMedium.heading(600, tight = true),
        headlineSmall = Base.headlineSmall.heading(600, tight = true),
        titleLarge = Base.titleLarge.heading(500, tight = false),
        titleMedium = Base.titleMedium.body(600),
        titleSmall = Base.titleSmall.body(600),
        bodyLarge = Base.bodyLarge.body(400),
        bodyMedium = Base.bodyMedium.body(400),
        bodySmall = Base.bodySmall.body(400),
        labelLarge = Base.labelLarge.body(500),
        labelMedium = Base.labelMedium.body(500),
        labelSmall = Base.labelSmall.body(500),
        displayLargeEmphasized = Base.displayLargeEmphasized.heading(700, tight = true),
        displayMediumEmphasized = Base.displayMediumEmphasized.heading(700, tight = true),
        displaySmallEmphasized = Base.displaySmallEmphasized.heading(700, tight = true),
        headlineLargeEmphasized = Base.headlineLargeEmphasized.heading(700, tight = true),
        headlineMediumEmphasized = Base.headlineMediumEmphasized.heading(700, tight = true),
        headlineSmallEmphasized = Base.headlineSmallEmphasized.heading(700, tight = true),
        titleLargeEmphasized = Base.titleLargeEmphasized.heading(600, tight = false),
        titleMediumEmphasized = Base.titleMediumEmphasized.body(700),
        titleSmallEmphasized = Base.titleSmallEmphasized.body(700),
        bodyLargeEmphasized = Base.bodyLargeEmphasized.body(500),
        bodyMediumEmphasized = Base.bodyMediumEmphasized.body(500),
        bodySmallEmphasized = Base.bodySmallEmphasized.body(500),
        labelLargeEmphasized = Base.labelLargeEmphasized.body(600),
        labelMediumEmphasized = Base.labelMediumEmphasized.body(600),
        labelSmallEmphasized = Base.labelSmallEmphasized.body(600)
    )
