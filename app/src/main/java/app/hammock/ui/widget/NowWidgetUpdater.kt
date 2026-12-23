package app.hammock.ui.widget

import android.content.Context
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.ui.components.onTheGo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Redraws the widget when what it shows changes: progress, status, title or poster of anything
 * on the go, or the colour theme. Quick taps are gathered into one redraw. The daily redraw comes from the widget's
 * own update period.
 */
@Singleton
class NowWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val media: MediaRepository,
    private val progress: ProgressRepository,
    private val settings: SettingsRepository
) {
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(
                media.observeLibrary(),
                progress.observeAllProgress(),
                progress.observeEpisodeCounts(),
                progress.observeReturned(),
                settings.settings.map { it.colours }
            ) { items, progressById, counts, returned, colours ->
                colours to onTheGo(items, progressById, counts, returned).map { (item, summary) ->
                    listOf(item.id, item.title, item.imageRef, item.totalUnits, summary)
                }
            }
                .distinctUntilChanged()
                .debounce(REDRAW_DELAY_MS)
                .collect { runCatching { NowWidget.refresh(context) } }
        }
    }

    private companion object {
        const val REDRAW_DELAY_MS = 750L
    }
}
