package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.domain.model.TvEpisode
import java.time.LocalDate
import java.time.YearMonth

/**
 * Something coming out on [date]: a title from the library that isn't out yet, or, when [episode]
 * is set, a new episode of a show in the library.
 */
data class Release(val item: MediaItem, val date: LocalDate, val episode: TvEpisode? = null)

/** One day of the calendar that has releases, in date order. */
data class ReleaseDay(val date: LocalDate, val releases: List<Release>)

/**
 * The release calendar's months: from this month to the last month with a release (at least this
 * month), and each day's releases.
 */
data class Upcoming(val months: List<YearMonth>, val days: List<ReleaseDay>) {
    val isEmpty: Boolean get() = days.isEmpty()

    fun daysIn(month: YearMonth): List<ReleaseDay> = days.filter { YearMonth.from(it.date) == month }
}

object UpcomingRules {
    /**
     * Builds the calendar from the library and the episodes airing from [today] on.
     * - Titles count while their release date is today or later, unless you dropped or finished
     *   them.
     * - Episodes count for shows you haven't dropped. A show's first episode is left out when it
     *   airs on the show's own premiere date, so the premiere shows once.
     */
    fun build(items: List<MediaItem>, episodes: List<TvEpisode>, today: LocalDate): Upcoming {
        val byId = items.associateBy { it.id }
        val titles = items
            .filter { it.status != Status.DROPPED && it.status != Status.FINISHED }
            .mapNotNull { item -> item.releaseDate?.takeIf { !it.isBefore(today) }?.let { Release(item, it) } }
        val premieres = titles.filter { it.item.type == MediaType.TV }.map { it.item.id to it.date }.toSet()
        val airing = episodes.mapNotNull { episode ->
            val show = byId[episode.itemId]?.takeIf { it.status != Status.DROPPED } ?: return@mapNotNull null
            val date = episode.airDate?.takeIf { !it.isBefore(today) } ?: return@mapNotNull null
            val premiere = episode.season == 1 && episode.episode == 1 && (show.id to date) in premieres
            if (premiere) null else Release(show, date, episode)
        }
        val days = (titles + airing)
            .groupBy { it.date }
            .toSortedMap()
            .map { (date, releases) ->
                ReleaseDay(
                    date,
                    releases.sortedWith(
                        compareBy<Release> { it.episode != null }
                            .thenBy { it.item.title.lowercase() }
                            .thenBy { it.episode?.season }
                            .thenBy { it.episode?.episode }
                    )
                )
            }
        val first = YearMonth.from(today)
        val last = days.lastOrNull()?.let { YearMonth.from(it.date) }?.takeIf { it.isAfter(first) } ?: first
        val months = generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.toList()
        return Upcoming(months, days)
    }
}
