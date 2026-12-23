package app.hammock.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import app.hammock.domain.model.ColourTheme

/**
 * The only theme entry point. Every screen is wrapped in this; no screen sets up
 * MaterialTheme itself or hard-codes a colour, font size or corner radius.
 *
 * @param theme the colours the user chose; the header sky and media chips follow it too.
 */
@Composable
fun HammockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    theme: ColourTheme = ColourTheme.Hammock,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    // Wallpaper colours change with the wallpaper, which arrives as a configuration change.
    val colors = remember(theme, darkTheme, LocalConfiguration.current) { themeColors(theme, darkTheme, context) }
    val inPreview = LocalInspectionMode.current
    val reduceMotion =
        remember(context, inPreview) {
            !inPreview && Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }
    val tokens = remember(colors, darkTheme, reduceMotion) {
        hammockTokens(darkTheme, reduceMotion, colors.sunset, colors.mediaTints)
    }
    CompositionLocalProvider(LocalHammockTokens provides tokens) {
        MaterialExpressiveTheme(
            colorScheme = colors.scheme,
            typography = HammockTypography,
            shapes = HammockShapes,
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}

/** Accessors for Hammock's extra tokens, mirroring `MaterialTheme.colorScheme` and friends. */
object HammockTheme {
    val tokens: HammockTokens
        @Composable @ReadOnlyComposable
        get() = LocalHammockTokens.current

    val spacing: Spacing
        @Composable @ReadOnlyComposable
        get() = LocalHammockTokens.current.spacing

    val mediaTints: MediaTints
        @Composable @ReadOnlyComposable
        get() = LocalHammockTokens.current.mediaTints

    val sunset: SunsetColors
        @Composable @ReadOnlyComposable
        get() = LocalHammockTokens.current.sunset

    /** The one card colour: white on the warm background in light mode, surfaceContainer in dark mode. */
    val cardColor: Color
        @Composable @ReadOnlyComposable
        get() =
            if (LocalHammockTokens.current.isDark) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }

    /**
     * Header buttons sitting on the sky. The dark sky is about as dark as [cardColor], so there
     * they are a see-through cream that lifts off it and takes on its colour.
     */
    val skyButtonColor: Color
        @Composable @ReadOnlyComposable
        get() =
            if (LocalHammockTokens.current.isDark) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = SKY_BUTTON_ALPHA)
            } else {
                cardColor
            }
}

private const val SKY_BUTTON_ALPHA = 0.12f
