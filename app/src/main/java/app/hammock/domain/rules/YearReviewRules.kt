package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import java.time.LocalDate
import java.time.Month

/** One page of the year in review. A page is only there when the year has something to put on it. */
enum class ReviewPage { OPENING, TOTALS, MONTHS, TIME, FAVOURITES, TASTE, CARD }

/**
 * A year told as a short story.
 *
 * @property posters a few titles from across the year that have a poster, in the order they were finished.
 * @property favourites the best-rated titles, best first.
 * @property minutesWatched running time of the finished movies and shows whose length is known.
 * @property soFar the year still has a good while to run, so this is its story up to now.
 */
data class YearReview(
    val year: Int,
    val soFar: Boolean,
    val summary: YearSummary,
    val stats: YearStats,
    val posters: List<MediaItem>,
    val favourites: List<MediaItem>,
    val minutesWatched: Int,
    val pages: List<ReviewPage>
)

object YearReviewRules {
    /** Fewer finishes than this don't make a story worth telling. */
    const val MIN_FINISHED = 3

    /** The review of the year [history] shows, or null when too little was finished. */
    fun build(history: History, today: LocalDate): YearReview? {
        if (history.summary.total < MIN_FINISHED) return null
        val stats = history.stats
        val items = history.months.flatMap { it.entries }.sortedBy { it.item.finishedAt }.map { it.item }
        val favourites = items
            .filter { (it.rating ?: 0) >= MIN_FAVOURITE_RATING }
            // Stable sort, so of two with the same stars the later finish comes first.
            .reversed()
            .sortedByDescending { it.rating }
            .take(MAX_FAVOURITES)
        val minutes = items.sumOf { minutesOf(it) }
        val taste = stats.topGenre != null || stats.topCreator != null || (stats.streak?.weeks ?: 0) >= 2
        return YearReview(
            year = history.year,
            // By December the year is close enough to done.
            soFar = history.year == today.year && today.month != Month.DECEMBER,
            summary = history.summary,
            stats = stats,
            posters = posters(items, favourites),
            favourites = favourites,
            minutesWatched = minutes,
            pages = buildList {
                add(ReviewPage.OPENING)
                add(ReviewPage.TOTALS)
                if (stats.perMonth.count { it > 0 } >= 2) add(ReviewPage.MONTHS)
                if (minutes >= MINUTES_IN_HOUR || stats.pagesRead > 0) add(ReviewPage.TIME)
                if (favourites.isNotEmpty()) add(ReviewPage.FAVOURITES)
                if (taste) add(ReviewPage.TASTE)
                add(ReviewPage.CARD)
            }
        )
    }

    private fun minutesOf(item: MediaItem): Int = when (item.type) {
        MediaType.MOVIE -> item.runtimeMinutes ?: 0
        MediaType.TV -> (item.runtimeMinutes ?: 0) * (item.totalUnits ?: 0)
        else -> 0
    }

    /** Favourites first, then others spread evenly over the year; returned in the order they were finished. */
    private fun posters(items: List<MediaItem>, favourites: List<MediaItem>): List<MediaItem> {
        val withPoster = items.filter { it.imageRef != null }
        val loved = favourites.filter { it.imageRef != null }
        val others = withPoster - loved.toSet()
        val room = (MAX_POSTERS - loved.size).coerceAtMost(others.size)
        val spread = List(room) { others[it * others.size / room] }
        return (loved + spread).sortedBy { it.finishedAt }
    }

    private const val MINUTES_IN_HOUR = 60
    private const val MIN_FAVOURITE_RATING = 4
    private const val MAX_FAVOURITES = 3
    const val MAX_POSTERS = 5
}
