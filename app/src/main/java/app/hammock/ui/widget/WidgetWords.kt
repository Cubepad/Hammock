package app.hammock.ui.widget

import android.content.res.Resources
import android.text.format.DateFormat
import app.hammock.R
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.TvEpisode
import app.hammock.ui.components.ProgressSummary
import app.hammock.ui.components.leftText
import app.hammock.ui.components.progressText
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * What a widget card says about one item. Shows name the episode to watch next, since that is what
 * the button marks; books and games say where you are.
 */
data class WidgetWords(
    /** What [number] counts, in small above it: "Season 2", "Page", "Played". */
    val unit: String?,
    /** The one big thing to read: "E1", "214", "40%". Null when there is nothing to count. */
    val number: String?,
    /** The same in one line: "S2 · E1", "Page 214", "40%", "Playing". */
    val line: String,
    /** The episode's name, when it airs, or how much is left. Null when it isn't known. */
    val detail: String?,
    /** The step button's words, or null when the item has no step (movies, games that never end). */
    val step: String?,
    /** True when [line] is something still to watch rather than where you are. */
    val isNext: Boolean = false
)

/** The words for [item]. [upNext] is a show's next episode, or null once every known one is watched. */
fun widgetWords(
    resources: Resources,
    item: MediaItem,
    summary: ProgressSummary?,
    upNext: TvEpisode?,
    today: LocalDate
): WidgetWords = when (item.type) {
    MediaType.TV -> showWords(resources, item, summary, upNext, today)

    MediaType.BOOK -> {
        val page = summary?.page ?: 0
        WidgetWords(
            unit = resources.getString(R.string.widget_page),
            number = page.toString(),
            line = resources.getString(R.string.progress_page, page),
            detail = leftText(resources, item, summary),
            step = stepText(resources, summary) {
                getQuantityString(R.plurals.shelf_step_book, ProgressRepository.BOOK_STEP, ProgressRepository.BOOK_STEP)
            }
        )
    }

    MediaType.GAME -> {
        val percent = summary?.percent?.let { resources.getString(R.string.progress_percent, it) }
        WidgetWords(
            unit = percent?.let { resources.getString(R.string.status_verb_played) },
            number = percent,
            line = percent ?: resources.getString(R.string.status_verb_playing),
            detail = if (percent == null) summary?.note else leftText(resources, item, summary),
            step = percent?.let {
                stepText(resources, summary) { getString(R.string.shelf_step_game, ProgressRepository.GAME_STEP) }
            }
        )
    }

    MediaType.MOVIE -> WidgetWords(null, null, resources.getString(R.string.status_verb_watching), null, null)
}

private fun showWords(
    resources: Resources,
    item: MediaItem,
    summary: ProgressSummary?,
    upNext: TvEpisode?,
    today: LocalDate
): WidgetWords {
    val next = summary?.returned?.first ?: upNext.takeUnless { summary?.complete == true }
    // Caught up: the last episode watched, and that there's nothing after it.
    val season = next?.season ?: summary?.season
    val episode = next?.episode ?: summary?.episode
    val known = season != null && episode != null
    return WidgetWords(
        unit = if (known) resources.getString(R.string.detail_season, season) else null,
        number = if (known) resources.getString(R.string.widget_episode, episode) else null,
        line = if (known) {
            resources.getString(R.string.progress_episode, season, episode)
        } else {
            resources.getString(R.string.status_verb_watching)
        },
        detail = when {
            next == null -> leftText(resources, item, summary)

            summary?.returned != null ->
                next.title?.let { resources.getString(R.string.widget_new_episode, it) }
                    ?: progressText(resources, item, summary)

            next.airDate?.isAfter(today) == true ->
                resources.getString(R.string.episode_airs, shortDate(resources, next.airDate))

            else -> next.title ?: leftText(resources, item, summary)
        },
        step = stepText(resources, summary) { getString(R.string.shelf_step_tv) },
        isNext = next != null
    )
}

/** "Finish" once there is nothing left to step through, as on the Continue cards. */
private fun stepText(resources: Resources, summary: ProgressSummary?, step: Resources.() -> String): String =
    if (summary?.complete == true) resources.getString(R.string.action_finish) else resources.step()

private fun shortDate(resources: Resources, date: LocalDate): String {
    val locale = resources.configuration.locales[0]
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale))
}
