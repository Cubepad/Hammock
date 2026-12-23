package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.WaitingSort
import app.hammock.domain.rules.WaitingRules
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WaitingRulesTest {
    private val today = LocalDate.of(2026, 12, 22)

    /** [id] doubles as the order added: 1 has waited longest. */
    private fun item(
        id: Long,
        minutes: Int? = null,
        units: Int? = null,
        date: LocalDate? = null,
        year: Int? = null,
        type: MediaType = MediaType.MOVIE
    ) = MediaItem(
        id = id, type = type, source = Source.TMDB, externalId = "$id", title = "T$id", subtitle = null, year = year,
        imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = minutes, totalUnits = units,
        releaseDate = date, status = Status.WANT, rating = null, note = null, addedAt = Instant.ofEpochSecond(id),
        startedAt = null, finishedAt = null, lastRefreshedAt = Instant.EPOCH
    )

    private fun order(sort: WaitingSort, vararg items: MediaItem) =
        WaitingRules.sort(items.toList(), sort, today).map { it.id }

    @Test
    fun byWhenItWasAdded() {
        val items = arrayOf(item(2), item(3), item(1))
        assertEquals(listOf(3L, 2L, 1L), order(WaitingSort.RECENT, *items))
        assertEquals(listOf(1L, 2L, 3L), order(WaitingSort.LONGEST_WAIT, *items))
    }

    @Test
    fun shortestFirstWithUnknownLengthsLast() {
        assertEquals(
            listOf(3L, 1L, 4L, 2L),
            order(WaitingSort.SHORTEST, item(1, 120), item(2), item(3, 90), item(4, 0))
        )
    }

    @Test
    fun aShowIsAsLongAsAllItsEpisodes() {
        val long = item(1, minutes = 25, units = 100, type = MediaType.TV)
        val short = item(2, minutes = 60, units = 6, type = MediaType.TV)
        assertEquals(listOf(2L, 1L), order(WaitingSort.SHORTEST, long, short))
    }

    @Test
    fun newestIsWhatJustCameOutNotWhatIsFurthestAway() {
        val items = arrayOf(
            item(1, date = today.plusYears(1)),
            item(2, date = today.minusYears(3)),
            item(3),
            item(4, date = today),
            item(5, date = today.plusDays(3)),
            item(6, year = 2025)
        )
        assertEquals(listOf(4L, 6L, 2L, 5L, 1L, 3L), order(WaitingSort.NEWEST, *items))
    }
}
