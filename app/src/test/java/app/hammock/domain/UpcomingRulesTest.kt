package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.TvEpisode
import app.hammock.domain.rules.UpcomingRules
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpcomingRulesTest {
    private val today = LocalDate.of(2026, 12, 14)

    private fun item(id: Long, type: MediaType, release: String?, status: Status = Status.WANT) =
        MediaItem(
            id = id, type = type, source = Source.TMDB, externalId = "$id", title = "T$id", subtitle = null,
            year = null, imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = null,
            totalUnits = null, releaseDate = release?.let(LocalDate::parse), status = status, rating = null,
            note = null, addedAt = Instant.EPOCH, startedAt = null, finishedAt = null, lastRefreshedAt = Instant.EPOCH
        )

    private fun episode(itemId: Long, season: Int, number: Int, airs: String) =
        TvEpisode(itemId, season, number, title = null, airDate = LocalDate.parse(airs), watched = false)

    @Test
    fun putsTitlesAndEpisodesOnTheirDaysFromTodayOn() {
        val items = listOf(
            item(1, MediaType.MOVIE, "2026-12-19"),
            item(2, MediaType.GAME, "2026-12-01"),
            item(3, MediaType.TV, "2024-01-01", Status.IN_PROGRESS),
            item(4, MediaType.BOOK, "2027-02-10"),
            item(5, MediaType.MOVIE, "2026-12-19", Status.DROPPED)
        )
        val episodes = listOf(episode(3, 2, 5, "2026-12-19"), episode(3, 2, 4, "2026-12-10"))
        val upcoming = UpcomingRules.build(items, episodes, today)

        assertEquals(listOf(LocalDate.of(2026, 12, 19), LocalDate.of(2027, 2, 10)), upcoming.days.map { it.date })
        // Titles before episodes on the same day; released and dropped titles are left out.
        assertEquals(
            listOf(1L to null, 3L to 5),
            upcoming.days.first().releases.map {
                it.item.id to it.episode?.episode
            }
        )
        assertEquals(
            listOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1), YearMonth.of(2027, 2)),
            upcoming.months
        )
        assertTrue(upcoming.daysIn(YearMonth.of(2027, 1)).isEmpty())
    }

    @Test
    fun aPremiereShowsOnceNotAlsoAsItsFirstEpisode() {
        val items = listOf(item(1, MediaType.TV, "2027-01-05"))
        val episodes = listOf(episode(1, 1, 1, "2027-01-05"), episode(1, 1, 2, "2027-01-12"))
        val upcoming = UpcomingRules.build(items, episodes, today)
        assertEquals(
            listOf(null, 2),
            upcoming.days.flatMap { day -> day.releases.map { it.episode?.episode } }
        )
    }

    @Test
    fun withNothingComingTheCalendarIsJustThisMonth() {
        val upcoming = UpcomingRules.build(emptyList(), emptyList(), today)
        assertTrue(upcoming.isEmpty)
        assertEquals(listOf(YearMonth.of(2026, 12)), upcoming.months)
    }
}
