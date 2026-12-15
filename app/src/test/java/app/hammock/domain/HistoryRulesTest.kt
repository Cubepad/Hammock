package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.HistoryRules
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryRulesTest {
    private val today = LocalDate.of(2026, 12, 7)

    private fun finished(id: Long, type: MediaType, at: String?, title: String = "Item $id") = MediaItem(
        id = id, type = type, source = Source.TMDB, externalId = "$id", title = title, subtitle = null, year = null,
        imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = null, totalUnits = null,
        releaseDate = null, status = Status.FINISHED, rating = null, note = null, addedAt = Instant.EPOCH,
        startedAt = null, finishedAt = at?.let(Instant::parse), lastRefreshedAt = Instant.EPOCH
    )

    private val items = listOf(
        finished(1, MediaType.MOVIE, "2026-12-04T20:00:00Z"),
        finished(2, MediaType.BOOK, "2026-11-30T09:00:00Z"),
        finished(3, MediaType.MOVIE, "2026-11-02T21:00:00Z"),
        finished(4, MediaType.GAME, "2025-03-15T18:00:00Z"),
        finished(5, MediaType.TV, null)
    )

    @Test
    fun showsTheLatestYearNewestFirstGroupedByMonth() {
        val history = HistoryRules.build(items, ZoneOffset.UTC, null, today)
        assertEquals(listOf(2026, 2025), history.years)
        assertEquals(2026, history.year)
        assertEquals(listOf(YearMonth.of(2026, 12), YearMonth.of(2026, 11)), history.months.map { it.month })
        assertEquals(
            listOf(listOf(1L), listOf(2L, 3L)),
            history.months.map { month ->
                month.entries.map { it.item.id }
            }
        )
        assertEquals(LocalDate.of(2026, 12, 4), history.months.first().entries.single().finishedOn)
    }

    @Test
    fun theYearSummaryCountsEveryTypeAndLeavesOutUndatedItems() {
        val summary = HistoryRules.build(items, ZoneOffset.UTC, null, today).summary
        assertEquals(3, summary.total)
        assertEquals(
            mapOf(MediaType.MOVIE to 2, MediaType.TV to 0, MediaType.BOOK to 1, MediaType.GAME to 0),
            summary.byType
        )
    }

    @Test
    fun choosingAYearShowsOnlyThatYearAndTheArrowsStepBetweenYears() {
        val latest = HistoryRules.build(items, ZoneOffset.UTC, null, today)
        assertEquals(2025, latest.previousYear)
        assertNull(latest.nextYear)

        val earlier = HistoryRules.build(items, ZoneOffset.UTC, 2025, today)
        assertEquals(listOf(4L), earlier.months.flatMap { month -> month.entries.map { it.item.id } })
        assertEquals(1, earlier.summary.byType[MediaType.GAME])
        assertNull(earlier.previousYear)
        assertEquals(2026, earlier.nextYear)

        // A year with nothing in it falls back to the latest.
        assertEquals(2026, HistoryRules.build(items, ZoneOffset.UTC, 1999, today).year)
    }

    @Test
    fun finishDatesUseTheUsersTimeZone() {
        // 23:30 UTC on 31 Dec is already New Year's Day in Tokyo.
        val late = listOf(finished(1, MediaType.MOVIE, "2025-12-31T23:30:00Z"))
        val tokyo = HistoryRules.build(late, ZoneId.of("Asia/Tokyo"), null, today)
        assertEquals(2026, tokyo.year)
        assertEquals(LocalDate.of(2026, 1, 1), tokyo.months.single().entries.single().finishedOn)
    }

    @Test
    fun withNothingFinishedTheHistoryIsThisYearsAndEmpty() {
        val history = HistoryRules.build(emptyList(), ZoneOffset.UTC, null, today)
        assertEquals(listOf(2026), history.years)
        assertEquals(0, history.summary.total)
        assertEquals(emptyList<Any>(), history.months)
    }
}
