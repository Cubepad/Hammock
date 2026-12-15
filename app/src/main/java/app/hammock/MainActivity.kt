package app.hammock

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.ThemeMode
import app.hammock.ui.navigation.HammockApp
import app.hammock.ui.theme.HammockTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The settings file is tiny; reading it before the first frame means a dark-mode choice
        // never flashes the light theme on launch.
        val initial = runBlocking { settingsRepository.settings.first() }
        // A notification or the widget can ask for one item's page; only on a fresh start, so
        // rotating the phone does not open it again.
        val openItemId = if (savedInstanceState == null) {
            intent.getLongExtra(AppIntents.EXTRA_ITEM_ID, 0L).takeIf { it > 0L }
        } else {
            null
        }
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initial)
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Status and navigation bar icons follow the app's theme, not only the system's.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark }
                )
                onDispose {}
            }
            HammockTheme(darkTheme = dark, dynamicColor = settings.dynamicColor) {
                HammockApp(openItemId = openItemId)
            }
        }
    }

    private companion object {
        // The same scrims enableEdgeToEdge() uses by default, for three-button navigation.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
