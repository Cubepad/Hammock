package app.hammock.domain.rules

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.WaitingSort
import java.time.LocalDate

/** The order of what's waiting on a shelf. */
object WaitingRules {
    /** Ties, and titles whose length or date isn't known (they go last), keep the latest addition first. */
    fun sort(items: List<MediaItem>, by: WaitingSort, today: LocalDate): List<MediaItem> {
        val recent = items.sortedByDescending { it.addedAt }
        return when (by) {
            WaitingSort.RECENT -> recent
            WaitingSort.LONGEST_WAIT -> recent.asReversed()
            WaitingSort.SHORTEST -> recent.sortedWith(compareBy(nullsLast()) { length(it) })
            WaitingSort.NEWEST -> recent.sortedWith(newest(today))
        }
    }

    /** Out already, latest first; then what's still to come, soonest first; then no date at all. */
    private fun newest(today: LocalDate): Comparator<MediaItem> {
        fun date(item: MediaItem) = item.releaseDate ?: item.year?.let { LocalDate.of(it, 1, 1) }
        return compareBy<MediaItem> { item ->
            when (date(item)?.isAfter(today)) {
                false -> 0
                true -> 1
                null -> 2
            }
        }.thenBy { item ->
            val day = date(item)?.toEpochDay() ?: 0L
            if (day > today.toEpochDay()) day else -day
        }
    }

    /** Minutes for movies, games and whole shows, pages for books: only ever compared within one shelf. */
    private fun length(item: MediaItem): Int? = when (item.type) {
        MediaType.MOVIE, MediaType.GAME -> item.runtimeMinutes
        MediaType.TV -> item.totalUnits?.let { it * (item.runtimeMinutes ?: TYPICAL_EPISODE_MINUTES) }
        MediaType.BOOK -> item.totalUnits
    }?.takeIf { it > 0 }

    private const val TYPICAL_EPISODE_MINUTES = 45
}
