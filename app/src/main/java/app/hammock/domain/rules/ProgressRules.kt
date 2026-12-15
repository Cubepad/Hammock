package app.hammock.domain.rules

import app.hammock.domain.model.Status
import java.time.Instant

/** An episode position: season and episode numbers, specials (season 0) excluded. */
data class EpisodeRef(val season: Int, val episode: Int) : Comparable<EpisodeRef> {
    override fun compareTo(other: EpisodeRef): Int = compareValuesBy(this, other, { it.season }, { it.episode })
}

/** When an item was started and finished, as a status change leaves them. */
data class StatusDates(val startedAt: Instant?, val finishedAt: Instant?)

object ProgressRules {
    const val MIN_RATING = 1
    const val MAX_RATING = 5

    /**
     * The episode after [lastWatched]. With a known episode list ([knownEpisodes], any order) this is
     * the next listed episode, or null when the list is exhausted. With no list it guesses the next
     * number in the same season.
     */
    fun nextEpisode(knownEpisodes: List<EpisodeRef>, lastWatched: EpisodeRef?): EpisodeRef? {
        val regular = knownEpisodes.filter { it.season > 0 }.sorted()
        if (regular.isEmpty()) {
            return lastWatched?.let { EpisodeRef(it.season, it.episode + 1) } ?: EpisodeRef(1, 1)
        }
        return if (lastWatched == null) regular.first() else regular.firstOrNull { it > lastWatched }
    }

    /** Latest watched episode, used as the progress position after watched flags change. */
    fun lastWatched(watched: List<EpisodeRef>): EpisodeRef? = watched.filter { it.season > 0 }.maxOrNull()

    fun clampPage(page: Int, totalPages: Int?): Int = page.coerceIn(0, totalPages?.takeIf { it > 0 } ?: Int.MAX_VALUE)

    fun clampPercent(percent: Int): Int = percent.coerceIn(0, 100)

    /** A fraction 0..1 for progress indicators, or null when the total is unknown. */
    fun fraction(done: Int, total: Int?): Float? {
        if (total == null || total <= 0) return null
        return (done.toFloat() / total).coerceIn(0f, 1f)
    }

    /**
     * Timestamps after moving from [from] to [to]: starting sets [StatusDates.startedAt] once;
     * finishing sets the finish date (and the start date if it was never set); leaving Finished
     * clears the finish date so History only shows finished items.
     */
    fun transition(from: Status, to: Status, dates: StatusDates, now: Instant): StatusDates {
        if (from == to) return dates
        return when (to) {
            Status.WANT -> StatusDates(startedAt = null, finishedAt = null)
            Status.IN_PROGRESS -> StatusDates(startedAt = dates.startedAt ?: now, finishedAt = null)
            Status.FINISHED -> StatusDates(startedAt = dates.startedAt ?: now, finishedAt = now)
            Status.DROPPED -> StatusDates(startedAt = dates.startedAt, finishedAt = null)
        }
    }

    fun isValidRating(rating: Int?): Boolean = rating == null || rating in MIN_RATING..MAX_RATING
}
