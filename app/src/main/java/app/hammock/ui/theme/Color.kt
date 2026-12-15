package app.hammock.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Sunset colour scheme: a deep sunset orange leads, a coral rose and a dusk violet follow, on warm
// peach-tinted surfaces. Roles not set here keep Material's default for the scheme.
// These are the only place in the app where raw colour values may appear.

internal val HammockLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFFB33F0C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDBC9),
        onPrimaryContainer = Color(0xFF4A1500),
        // Snackbar actions sit on inverseSurface; a light sunset orange keeps them on-brand (7.8:1).
        inversePrimary = Color(0xFFFFB68E),
        inverseSurface = Color(0xFF3B2C27),
        inverseOnSurface = Color(0xFFFFEDE5),
        secondary = Color(0xFFA8344F),
        onSecondary = Color(0xFFFFFFFF),
        // Tonal buttons and other secondary containers: warm sand, so they sit in the orange family.
        secondaryContainer = Color(0xFFFCE3D3),
        onSecondaryContainer = Color(0xFF4A1D0B),
        tertiary = Color(0xFF6A4A9C),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFEBDCFF),
        onTertiaryContainer = Color(0xFF250C4B),
        background = Color(0xFFFFF6EF),
        onBackground = Color(0xFF25150F),
        surface = Color(0xFFFFF6EF),
        onSurface = Color(0xFF25150F),
        onSurfaceVariant = Color(0xFF6B5045),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFF0E6),
        surfaceContainer = Color(0xFFFBE8DC),
        surfaceContainerHigh = Color(0xFFF6E1D4),
        surfaceContainerHighest = Color(0xFFF0D9CB),
        outline = Color(0xFF8C7064),
        outlineVariant = Color(0xFFE0C2B5),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF)
    )

internal val HammockDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFFFB38A),
        onPrimary = Color(0xFF561F00),
        primaryContainer = Color(0xFF7E2E08),
        onPrimaryContainer = Color(0xFFFFDBC9),
        // On the light inverseSurface of dark mode, a deep sunset orange reads at 5.7:1.
        inversePrimary = Color(0xFF9A3412),
        inverseSurface = Color(0xFFF5DFD6),
        inverseOnSurface = Color(0xFF3B2C27),
        secondary = Color(0xFFFFB1C0),
        onSecondary = Color(0xFF5E1129),
        secondaryContainer = Color(0xFF5C2F1E),
        onSecondaryContainer = Color(0xFFFFDBC9),
        tertiary = Color(0xFFD6BBFF),
        onTertiary = Color(0xFF3B1D6A),
        tertiaryContainer = Color(0xFF533685),
        onTertiaryContainer = Color(0xFFEBDCFF),
        background = Color(0xFF1A110F),
        onBackground = Color(0xFFF5DFD6),
        surface = Color(0xFF1A110F),
        onSurface = Color(0xFFF5DFD6),
        onSurfaceVariant = Color(0xFFD8BFB4),
        surfaceContainerLowest = Color(0xFF140C0A),
        surfaceContainerLow = Color(0xFF221815),
        surfaceContainer = Color(0xFF281C19),
        surfaceContainerHigh = Color(0xFF33261F),
        surfaceContainerHighest = Color(0xFF3E302A),
        outline = Color(0xFFA08C82),
        outlineVariant = Color(0xFF52423B),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005)
    )

// The sunset sky behind headers: rose high up, apricot towards the horizon, then the background.
// Text on the sky uses onBackground and onSurfaceVariant (checked in ColorContrastTest).

internal val LightSunset =
    SunsetColors(
        skyTop = Color(0xFFFBC6CC),
        skyMid = Color(0xFFFFD1AE),
        horizon = Color(0xFFFFE3CC),
        sunCore = Color(0xFFFF7A2F),
        sunGlow = Color(0xFFFFA25C),
        waveBack = Color(0xFFFFEADB)
    )

// Dark mode keeps the same hues but much dimmer, so the glow sits only a few steps above the
// background and fades into it without a visible band.
internal val DarkSunset =
    SunsetColors(
        skyTop = Color(0xFF241529),
        skyMid = Color(0xFF34192A),
        horizon = Color(0xFF41201F),
        sunCore = Color(0xFFFF8A4C),
        sunGlow = Color(0xFFFF5E3A),
        waveBack = Color(0xFF2A1A17)
    )

// Media-type tints: small chips and icons only, never large backgrounds.

internal val LightMediaTints =
    MediaTints(
        movie = MediaTint(container = Color(0xFFFFDDE3), content = Color(0xFF7D1E36)),
        tv = MediaTint(container = Color(0xFFFFE2BF), content = Color(0xFF6B3800)),
        book = MediaTint(container = Color(0xFFFADADD), content = Color(0xFF6E2840)),
        game = MediaTint(container = Color(0xFFFFDBCC), content = Color(0xFF7E2B0C))
    )

internal val DarkMediaTints =
    MediaTints(
        movie = MediaTint(container = Color(0xFF4D1C29), content = Color(0xFFFFB3C2)),
        tv = MediaTint(container = Color(0xFF4A2E0E), content = Color(0xFFFFC98F)),
        book = MediaTint(container = Color(0xFF4A1F2C), content = Color(0xFFF5BCC9)),
        game = MediaTint(container = Color(0xFF4E2314), content = Color(0xFFFFB59A))
    )
