package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import java.time.LocalDate
import kotlin.random.Random

/** How much time the user has tonight. [minutes] is null for "any length". */
enum class TimeBudget(val minutes: Int?) {
    ANY(null),
    ONE_HOUR(60),
    TWO_HOURS(120),
    THREE_HOURS(180)
}

/**
 * Tonight's suggestions and "Pick for me", chosen only from Want-to items.
 *
 * - An item fits the time when a movie's runtime is within it, or one episode of a show is.
 *   Books and games fit any time, because you can stop after a chapter or a level. A movie with no
 *   known runtime fits only when the time is [TimeBudget.ANY].
 * - With a time chosen, games you can finish soonest come first among the games.
 * - Suggestions prefer older additions and mix media types: each type takes a turn, the type with
 *   the oldest item first.
 * - "Pick for me" draws at random from everything that fits, avoiding the previous pick when there
 *   is anything else.
 */
object TonightRules {
    const val MAX_SUGGESTIONS = 3

    fun fits(item: MediaItem, budget: TimeBudget): Boolean {
        val limit = budget.minutes ?: return true
        return when (item.type) {
            MediaType.MOVIE -> item.runtimeMinutes?.let { it <= limit } ?: false
            MediaType.TV -> (item.runtimeMinutes ?: TYPICAL_EPISODE_MINUTES) <= limit
            MediaType.BOOK, MediaType.GAME -> true
        }
    }

    /**
     * Want-to items that fit [budget], oldest addition first. With [today] given, anything not out
     * yet is left out: you can't watch it tonight.
     */
    fun candidates(items: List<MediaItem>, budget: TimeBudget, today: LocalDate? = null): List<MediaItem> = items
        .filter { it.status == Status.WANT && fits(it, budget) }
        .filter { today == null || ReleaseRules.isOut(it.releaseDate, today) }
        .sortedWith(compareBy({ it.addedAt }, { it.id }))

    fun suggestions(
        items: List<MediaItem>,
        budget: TimeBudget,
        max: Int = MAX_SUGGESTIONS,
        today: LocalDate? = null
    ): List<MediaItem> {
        // groupBy keeps first-seen order, so the type holding the oldest item leads.
        val queues = candidates(items, budget, today).groupBy { it.type }.map { (type, ofType) ->
            // The sort is stable, so games of unknown length keep their oldest-first order, at the end.
            val shortFirst = type == MediaType.GAME && budget != TimeBudget.ANY
            ArrayDeque(if (shortFirst) ofType.sortedBy { it.runtimeMinutes ?: Int.MAX_VALUE } else ofType)
        }
        return buildList {
            while (size < max && queues.any { it.isNotEmpty() }) {
                for (queue in queues) {
                    if (size == max) break
                    queue.removeFirstOrNull()?.let(::add)
                }
            }
        }
    }

    fun pick(items: List<MediaItem>, budget: TimeBudget, random: Random, avoidId: Long? = null): MediaItem? {
        val pool = candidates(items, budget)
        val choices = pool.filter { it.id != avoidId }.ifEmpty { pool }
        return choices.randomOrNull(random)
    }

    /** Assumed episode length when a show has none on record. */
    private const val TYPICAL_EPISODE_MINUTES = 45
}
