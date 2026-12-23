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
import app.hammock.domain.rules.ReturnedShow
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What a progress bar and its label show for one item. */
data class ProgressSummary(
    val fraction: Float?,
    val season: Int?,
    val episode: Int?,
    val page: Int?,
    val percent: Int?,
    /** Episodes or pages still to go, when the total is known. */
    val left: Int? = null,
    /** Where you are in your own words, for a game with no percent. */
    val note: String? = null,
    /** Set when a show you finished has new episodes. */
    val returned: ReturnedShow? = null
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

    MediaType.GAME -> if (progress?.endless == true) {
        ProgressSummary(null, null, null, null, null, note = progress.milestoneNote)
    } else {
        val percent = progress?.percent ?: 0
        ProgressSummary(percent / 100f, null, null, null, percent)
    }
}

/**
 * What's on the go, most recently moved first, with anything that has nothing left to step through
 * after the rest. A finished show that has come back ([returned]) joins in, placed by the day its
 * new episodes began. Home, the shelves and the widget all show this.
 */
fun onTheGo(
    items: List<MediaItem>,
    progressById: Map<Long, Progress>,
    episodeCounts: Map<Long, Pair<Int, Int>>,
    returned: Map<Long, ReturnedShow> = emptyMap()
): List<Pair<MediaItem, ProgressSummary?>> = items.filter { it.status == Status.IN_PROGRESS || it.id in returned }
    .sortedByDescending {
        returned[it.id]?.first?.airDate?.atStartOfDay(ZoneId.systemDefault())?.toInstant()
            ?: progressById[it.id]?.updatedAt
            ?: it.startedAt
    }
    .map { item ->
        item to (
            // The bar starts over with the new episodes, so it isn't shown until you begin them.
            returned[item.id]?.let { ProgressSummary(null, null, null, null, null, left = it.out, returned = it) }
                ?: progressSummary(item, progressById[item.id], episodeCounts[item.id])
            )
    }
    // The sort is stable, so each half keeps its most-recent-first order.
    .sortedBy { (_, summary) -> summary?.complete == true }

/** "S2 · E4", "Page 212 of 476", "60%", or a not-started label. */
@Composable
fun progressLabel(item: MediaItem, summary: ProgressSummary?): String? =
    progressText(LocalResources.current, item, summary)

/** [progressLabel] outside Compose, for the home screen widget. */
fun progressText(resources: Resources, item: MediaItem, summary: ProgressSummary?): String? {
    summary ?: return null
    return when (item.type) {
        MediaType.MOVIE -> null

        MediaType.TV -> if (summary.returned != null) {
            val first = summary.returned.first
            if (summary.returned.newSeason) {
                resources.getString(R.string.progress_new_season, first.season)
            } else {
                resources.getString(R.string.progress_new_episodes)
            }
        } else if (summary.season != null && summary.episode != null) {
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

        MediaType.GAME -> summary.percent?.let { resources.getString(R.string.progress_percent, it) }
            ?: summary.note
            ?: resources.getString(R.string.status_verb_playing)
    }
}

/** What's left, so you can tell what fits your evening: "3 episodes left, about 2 h 30 min", "120 pages to go". */
@Composable
fun leftLabel(item: MediaItem, summary: ProgressSummary?): String? = leftText(LocalResources.current, item, summary)

/** [leftLabel] outside Compose. Null when the total isn't known or nothing's left. */
fun leftText(resources: Resources, item: MediaItem, summary: ProgressSummary?): String? {
    if (item.type == MediaType.GAME) return gameLeftText(resources, item, summary)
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

/** A game's usual length less the share already played: "About 9 h left". */
private fun gameLeftText(resources: Resources, item: MediaItem, summary: ProgressSummary?): String? {
    val percent = summary?.percent?.takeIf { it < FULL_PERCENT } ?: return null
    val total = item.runtimeMinutes?.takeIf { it > 0 } ?: return null
    val left = total * (FULL_PERCENT - percent) / FULL_PERCENT
    return resources.getString(R.string.left_time_about, aboutDuration(resources, left))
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

/** "2 h 5 min", or "50 min" under an hour. */
@Composable
fun runtimeText(minutes: Int): String = if (minutes >= MINUTES_PER_HOUR) {
    stringResource(R.string.detail_runtime_hm, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
} else {
    stringResource(R.string.detail_runtime_m, minutes)
}

/** How much there is of something: a movie's runtime, a show's episodes, a book's pages, a game's usual length. */
@Composable
fun lengthLabel(item: MediaItem): String? = when (item.type) {
    MediaType.MOVIE -> item.runtimeMinutes?.let { runtimeText(it) }

    MediaType.TV -> item.totalUnits?.let { pluralStringResource(R.plurals.detail_episodes, it, it) }

    MediaType.BOOK -> item.totalUnits?.let { pluralStringResource(R.plurals.detail_pages, it, it) }

    MediaType.GAME -> item.runtimeMinutes?.let {
        stringResource(R.string.duration_about, aboutDuration(LocalResources.current, it))
    }
}

private const val MINUTES_PER_HOUR = 60
private const val QUARTER = 15
private const val LONG_MINUTES = 600

/** [releaseLabel] for something on a shelf, plus "Out now" for the first few weeks after its release. */
@Composable
fun shelfReleaseLabel(releaseDate: LocalDate?): String? {
    val today = remember { LocalDate.now() }
    return if (ReleaseRules.justReleased(releaseDate, today)) {
        stringResource(R.string.release_out_now)
    } else {
        releaseLabel(releaseDate)
    }
}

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
