package app.hammock.data.alerts

import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.MediaType
import app.hammock.domain.rules.ReleaseAlert
import app.hammock.domain.rules.ReleaseRules
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** What one release check found, and whether it reached every source it needed. */
data class ReleaseCheckResult(val alerts: List<ReleaseAlert>, val complete: Boolean)

/**
 * The weekly release check. Shows are fetched from TMDB for their latest aired episode; movies
 * and games are refreshed only when their date is unknown or near, then compared with the window
 * since the previous check. Only TMDB, IGDB and Open Library are contacted, as everywhere else.
 */
class ReleaseChecker @Inject constructor(
    private val media: MediaRepository,
    private val progress: ProgressRepository,
    private val settings: SettingsRepository,
    private val clock: Clock
) {
    /**
     * Runs the check. The window only moves on when every show was reached, or when [lastTry]
     * says the caller will not try again; otherwise the caller retries and nothing is lost.
     */
    suspend fun check(lastTry: Boolean = false): ReleaseCheckResult {
        if (!settings.settings.first().releaseAlerts) return ReleaseCheckResult(emptyList(), complete = true)
        val today = LocalDate.now(clock)
        val since = ReleaseRules.since(settings.lastReleaseCheck(), today)
        var complete = true
        val alerts = media.observeLibrary().first()
            .filter(ReleaseRules::isTracked)
            .mapNotNull { item ->
                when (item.type) {
                    MediaType.TV -> when (val result = media.refreshShow(item.id)) {
                        is NetworkResult.Success -> {
                            progress.syncNewEpisodes(item.id, result.data)
                            ReleaseRules.aired(item, result.data.lastAired, since, today)
                        }

                        is NetworkResult.Failure -> {
                            complete = false
                            null
                        }
                    }

                    else -> {
                        val fresh = if (ReleaseRules.needsDateRefresh(item, today)) {
                            media.refresh(item.id, force = true)
                            media.getItem(item.id) ?: item
                        } else {
                            item
                        }
                        ReleaseRules.dated(fresh, since, today)
                    }
                }
            }
        if (complete || lastTry) settings.setLastReleaseCheck(today)
        return ReleaseCheckResult(alerts, complete)
    }
}
