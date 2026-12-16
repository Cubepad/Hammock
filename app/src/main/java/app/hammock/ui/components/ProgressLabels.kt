package app.hammock.ui.components

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.hammock.R
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Progress
import app.hammock.domain.model.Status
import app.hammock.domain.rules.Countdown
import app.hammock.domain.rules.ProgressRules
import app.hammock.domain.rules.ReleaseRules
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What a progress bar and its label show for one item. */
data class ProgressSummary(
    val fraction: Float?,
    val season: Int?,
    val episode: Int?,
    val page: Int?,
    val percent: Int?,
    /** Episodes or pages still to go, when the total is known. */
    val left: Int? = null
) {
    /** Every known episode watched, the last page reached or the game at 100%: ready to be stamped. */
    val complete: Boolean get() = left?.let { it <= 0 } ?: ((percent ?: 0) >= FULL_PERCENT)
}

private const val FULL_PERCENT = 100

/**
 * Builds the summary. TV uses watched/total regular episodes when known ([episodeCounts]),
 * books page/total, games percent. Movies have none.
 */
fun progressSummary(
    item: MediaItem,
    progress: Progress?,
    episodeCounts: Pair<Int, Int>?
): ProgressSummary? = when (item.type) {
    MediaType.MOVIE -> null

    MediaType.TV -> {
        val (watched, total) = episodeCounts ?: (0 to (item.totalUnits ?: 0))
        ProgressSummary(
            ProgressRules.fraction(watched, total),
            progress?.season,
            progress?.episode,
            null,
            null,
            left = (total - watched).takeIf { total > 0 }
        )
    }

    MediaType.BOOK -> {
        val page = progress?.page ?: 0
        ProgressSummary(
            ProgressRules.fraction(page, item.totalUnits),
            null,
            null,
            page,
            null,
            left = item.totalUnits?.let { it - page }
        )
    }

    MediaType.GAME -> {
        val percent = progress?.percent ?: 0
        ProgressSummary(percent / 100f, null, null, null, percent)
    }
}

/**
 * What's on the go, most recently moved first: the Home "Now" row and the widget both show this.
 */
fun onTheGo(
    items: List<MediaItem>,
    progressById: Map<Long, Progress>,
    episodeCounts: Map<Long, Pair<Int, Int>>
): List<Pair<MediaItem, ProgressSummary?>> = items.filter { it.status == Status.IN_PROGRESS }
    .sortedByDescending { progressById[it.id]?.updatedAt ?: it.startedAt }
    .map { it to progressSummary(it, progressById[it.id], episodeCounts[it.id]) }

/** "S2 · E4", "Page 212 of 476", "60%", or a not-started label. */
@Composable
fun progressLabel(item: MediaItem, summary: ProgressSummary?): String? =
    progressText(LocalResources.current, item, summary)

/** [progressLabel] outside Compose, for the home screen widget. */
fun progressText(resources: Resources, item: MediaItem, summary: ProgressSummary?): String? {
    summary ?: return null
    return when (item.type) {
        MediaType.MOVIE -> null

        MediaType.TV -> if (summary.season != null && summary.episode != null) {
            resources.getString(R.string.progress_episode, summary.season, summary.episode)
        } else {
            resources.getString(R.string.progress_not_started)
        }

        MediaType.BOOK -> {
            val page = summary.page ?: 0
            val total = item.totalUnits
            if (total != null) {
                resources.getString(R.string.progress_page_of, page, total)
            } else {
                resources.getString(R.string.progress_page, page)
            }
        }

        MediaType.GAME -> resources.getString(R.string.progress_percent, summary.percent ?: 0)
    }
}

/** What's left, so you can tell what fits your evening: "3 episodes left, about 2 h 30 min", "120 pages to go". */
@Composable
fun leftLabel(item: MediaItem, summary: ProgressSummary?): String? = leftText(LocalResources.current, item, summary)

/** [leftLabel] outside Compose. Null when the total isn't known, when nothing's left, and for games. */
fun leftText(resources: Resources, item: MediaItem, summary: ProgressSummary?): String? {
    val left = summary?.left ?: return null
    if (left <= 0) {
        return when (item.type) {
            MediaType.TV -> resources.getString(R.string.left_caught_up)
            MediaType.BOOK -> resources.getString(R.string.left_last_page)
            else -> null
        }
    }
    return when (item.type) {
        MediaType.TV -> {
            val episodes = resources.getQuantityString(R.plurals.left_episodes, left, left)
            item.runtimeMinutes?.takeIf { it > 0 }?.let {
                resources.getString(R.string.left_with_time, episodes, aboutDuration(resources, left * it))
            } ?: episodes
        }

        MediaType.BOOK -> resources.getQuantityString(R.plurals.left_pages, left, left)

        MediaType.MOVIE, MediaType.GAME -> null
    }
}

/**
 * A rough length: to the nearest 5 minutes under an hour, the nearest quarter hour up to ten
 * hours, then whole hours.
 */
fun aboutDuration(resources: Resources, minutes: Int): String {
    if (minutes < MINUTES_PER_HOUR) {
        val rounded = ((minutes + 2) / 5 * 5).coerceAtLeast(5)
        return resources.getString(R.string.detail_runtime_m, rounded)
    }
    val step = if (minutes >= LONG_MINUTES) MINUTES_PER_HOUR else QUARTER
    val rounded = (minutes + step / 2) / step * step
    val hours = rounded / MINUTES_PER_HOUR
    val rest = rounded % MINUTES_PER_HOUR
    return if (rest == 0) {
        resources.getString(R.string.duration_hours, hours)
    } else {
        resources.getString(R.string.detail_runtime_hm, hours, rest)
    }
}

private const val MINUTES_PER_HOUR = 60
private const val QUARTER = 15
private const val LONG_MINUTES = 600

/**
 * When something not out yet arrives: "Out tomorrow", "Out in 5 days", "Out Mar 20" or, further
 * off, "Out Mar 2027". [full] always gives the whole date. Null once it's out or with no date.
 */
@Composable
fun releaseLabel(releaseDate: LocalDate?, full: Boolean = false): String? {
    val today = remember { LocalDate.now() }
    val countdown = ReleaseRules.countdown(releaseDate, today) ?: return null
    val locale = LocalConfiguration.current.locales[0]
    return when (countdown) {
        Countdown.Tomorrow -> stringResource(R.string.release_tomorrow)

        is Countdown.Days -> pluralStringResource(R.plurals.release_in_days, countdown.days, countdown.days)

        is Countdown.On -> {
            val skeleton = when {
                full -> "yMMMd"
                countdown.soon -> "MMMd"
                else -> "yMMM"
            }
            val pattern = remember(locale, skeleton) { DateFormat.getBestDateTimePattern(locale, skeleton) }
            stringResource(R.string.release_on, countdown.date.format(DateTimeFormatter.ofPattern(pattern, locale)))
        }
    }
}

/** An audience score to one decimal, in the reader's own number format: "8.3" or "8,3". */
@Composable
fun scoreText(score: Double): String = String.format(LocalConfiguration.current.locales[0], "%.1f", score)
