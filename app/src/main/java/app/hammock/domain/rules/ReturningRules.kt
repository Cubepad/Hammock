package app.hammock.domain.rules

import app.hammock.domain.model.TvEpisode
import java.time.LocalDate

/** A show you finished that has new episodes: the [first] of them, and how many are [out] so far. */
data class ReturnedShow(val first: TvEpisode, val out: Int) {
    val newSeason: Boolean get() = first.episode == 1
}

object ReturningRules {
    /**
     * What came out after a show was finished on [finished], up to [today], and isn't watched yet.
     * Older unticked episodes don't count: finishing a show without ticking them all is normal.
     */
    fun returned(unwatched: List<TvEpisode>, finished: LocalDate, today: LocalDate): ReturnedShow? {
        val out = unwatched
            .filter { it.season > 0 && !it.watched }
            .filter { e -> e.airDate?.let { it.isAfter(finished) && !it.isAfter(today) } == true }
            .sortedWith(compareBy({ it.season }, { it.episode }))
        return out.firstOrNull()?.let { ReturnedShow(it, out.size) }
    }

    /**
     * The seasons whose episodes need fetching: the latest one saved ([savedCounts], episodes per
     * season) when it has grown, and every one after it.
     */
    fun seasonsToFetch(savedCounts: Map<Int, Int>, listed: Map<Int, Int>, lastAired: AiredEpisode?): List<Int> {
        val latest = savedCounts.keys.maxOrNull() ?: return listed.keys.sorted()
        val announced = listed.filter { (season, count) ->
            season > latest || (season == latest && count > savedCounts.getValue(latest))
        }.keys
        val aired = lastAired?.takeIf { it.season > latest || it.episode > (savedCounts[it.season] ?: 0) }?.season
        return (announced + listOfNotNull(aired)).filter { it >= latest }.distinct().sorted()
    }
}
