package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.HistoryRules
import app.hammock.domain.rules.Streak
import app.hammock.domain.rules.Tally
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YearStatsTest {
    private val today = LocalDate.of(2026, 12, 14)

    @Suppress("LongParameterList")
    private fun finished(
        id: Long,
        type: MediaType,
        on: String,
        units: Int? = null,
        rating: Int? = null,
        started: String? = null,
        subtitle: String? = null,
        genres: List<String> = emptyList()
    ) = MediaItem(
        id = id, type = type, source = Source.TMDB, externalId = "$id", title = "Item $id", subtitle = subtitle,
        year = null, imageRef = null, overview = null, genres = genres, runtimeMinutes = null, totalUnits = units,
        releaseDate = null, status = Status.FINISHED, rating = rating, note = null, addedAt = Instant.EPOCH,
        startedAt = started?.let { Instant.parse("${it}T10:00:00Z") },
        finishedAt = Instant.parse("${on}T20:00:00Z"),
        lastRefreshedAt = Instant.EPOCH
    )

    private val items = listOf(
        finished(
            1,
            MediaType.BOOK,
            "2026-03-02",
            units = 300,
            rating = 4,
            started = "2026-02-20",
            subtitle = "Ann Lee"
        ),
        finished(
            2,
            MediaType.BOOK,
            "2026-03-09",
            units = 820,
            rating = 5,
            started = "2026-03-01",
            subtitle = "Ann Lee"
        ),
        finished(
            3,
            MediaType.TV,
            "2026-03-20",
            units = 10,
            rating = 3,
            started = "2026-03-18",
            genres = listOf("Drama")
        ),
        finished(4, MediaType.MOVIE, "2026-07-04", rating = 5, genres = listOf("Drama", "Crime")),
        finished(5, MediaType.GAME, "2026-07-05", started = "2026-07-05"),
        finished(6, MediaType.BOOK, "2025-06-01", units = 200)
    )

    private val stats = HistoryRules.build(items, ZoneOffset.UTC, 2026, today).stats

    @Test
    fun addsUpPagesAndEpisodesFromWhatWasFinishedThatYear() {
        assertEquals(1120, stats.pagesRead)
        assertEquals(10, stats.episodesWatched)
    }

    @Test
    fun countsEachMonthAndFindsTheBusiest() {
        assertEquals(listOf(0, 0, 3, 0, 0, 0, 2, 0, 0, 0, 0, 0), stats.perMonth)
        assertEquals(Month.MARCH, stats.busiestMonth)
    }

    @Test
    fun picksTheHighlights() {
        assertEquals(4.25, stats.averageRating!!, 0.001)
        assertEquals(4, stats.ratedCount)
        // Two five-star finishes: the later one wins.
        assertEquals(4L, stats.topRated?.id)
        // The game was started and finished the same day; movies don't count.
        assertEquals(5L, stats.quickest?.item?.id)
        assertEquals(0, stats.quickest?.days)
        assertEquals(2L, stats.longestBook?.id)
        assertEquals(Tally("Ann Lee", 2), stats.topCreator)
        assertEquals(Tally("Drama", 2), stats.topGenre)
    }

    @Test
    fun comparesWithTheYearBeforeOnlyWhenThereIsHistoryForIt() {
        assertEquals(1, stats.previousTotal)
        assertNull(HistoryRules.build(items, ZoneOffset.UTC, 2025, today).stats.previousTotal)
    }

    @Test
    fun countsTheYearSoFarForTheCurrentYearAndTheWholeYearOtherwise() {
        assertEquals(348, stats.daysCounted)
        assertEquals(365, HistoryRules.build(items, ZoneOffset.UTC, 2025, today).stats.daysCounted)
    }

    @Test
    fun theStreakIsTheLongestRunOfWeeksWithAFinish() {
        val streak = HistoryRules.longestStreak(
            listOf("2026-03-02", "2026-03-04", "2026-03-09", "2026-03-20", "2026-07-04", "2026-07-05")
                .map(LocalDate::parse)
        )
        // Mondays 2, 9 and 16 March: three weeks in a row. Early July is two separate weeks of one.
        assertEquals(Streak(LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 22), 3), streak)
        assertNull(HistoryRules.longestStreak(emptyList()))
    }
}
