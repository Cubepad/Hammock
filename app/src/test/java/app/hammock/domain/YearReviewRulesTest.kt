package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.HistoryRules
import app.hammock.domain.rules.ReviewPage
import app.hammock.domain.rules.YearReview
import app.hammock.domain.rules.YearReviewRules
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YearReviewRulesTest {
    private val december = LocalDate.of(2026, 12, 15)

    @Suppress("LongParameterList")
    private fun finished(
        id: Long,
        on: String,
        type: MediaType = MediaType.MOVIE,
        rating: Int? = null,
        runtime: Int? = null,
        units: Int? = null,
        poster: Boolean = true,
        genres: List<String> = emptyList()
    ) = MediaItem(
        id = id, type = type, source = Source.TMDB, externalId = "$id", title = "Item $id", subtitle = null,
        year = null, imageRef = if (poster) "/$id.jpg" else null, overview = null, genres = genres,
        runtimeMinutes = runtime, totalUnits = units, releaseDate = null, status = Status.FINISHED, rating = rating,
        note = null, addedAt = Instant.EPOCH, startedAt = null, finishedAt = Instant.parse("${on}T20:00:00Z"),
        lastRefreshedAt = Instant.EPOCH
    )

    private fun review(items: List<MediaItem>, today: LocalDate = december): YearReview? =
        YearReviewRules.build(HistoryRules.build(items, ZoneOffset.UTC, 2026, today), today)

    @Test
    fun tooFewFinishesMakeNoReview() {
        assertNull(review(listOf(finished(1, "2026-01-02"), finished(2, "2026-02-02"))))
    }

    @Test
    fun onlyPagesWithSomethingToSayAreThere() {
        // Three games in one month: no months to compare, no hours, pages, ratings, genre or streak.
        val games = (1L..3L).map { finished(it, "2026-05-0$it", MediaType.GAME) }
        assertEquals(
            // 1 to 3 May fall in a single week, so there is no streak either.
            listOf(ReviewPage.OPENING, ReviewPage.TOTALS, ReviewPage.CARD),
            review(games)?.pages
        )
    }

    @Test
    fun aFullYearHasEveryPage() {
        val items = listOf(
            finished(1, "2026-01-02", rating = 5, runtime = 120, genres = listOf("Drama")),
            finished(2, "2026-03-02", runtime = 100, genres = listOf("Drama")),
            finished(3, "2026-03-09", MediaType.BOOK, units = 300)
        )
        assertEquals(ReviewPage.entries, review(items)?.pages)
    }

    @Test
    fun hoursCountMoviesOnceAndShowsByEpisode() {
        val items = listOf(
            finished(1, "2026-01-02", runtime = 120),
            finished(2, "2026-02-02", MediaType.TV, runtime = 50, units = 10),
            // A book's page count is not minutes, and a show of unknown length adds nothing.
            finished(3, "2026-03-02", MediaType.BOOK, units = 400),
            finished(4, "2026-04-02", MediaType.TV, units = 8)
        )
        assertEquals(620, review(items)?.minutesWatched)
    }

    @Test
    fun favouritesAreTheHighestRatedWithTheLatestFirst() {
        val items = listOf(
            finished(1, "2026-01-02", rating = 4),
            finished(2, "2026-02-02", rating = 5),
            finished(3, "2026-03-02", rating = 3),
            finished(4, "2026-04-02", rating = 5),
            finished(5, "2026-05-02", rating = 4)
        )
        assertEquals(listOf(4L, 2L, 5L), review(items)?.favourites?.map { it.id })
    }

    @Test
    fun postersIncludeFavouritesAndRunInTheOrderTheyWereFinished() {
        val items = (1L..9L).map { finished(it, "2026-0$it-02", rating = if (it == 8L) 5 else null) } +
            finished(10, "2026-10-02", poster = false)
        val posters = requireNotNull(review(items)).posters
        assertEquals(YearReviewRules.MAX_POSTERS, posters.size)
        assertTrue(posters.any { it.id == 8L })
        assertFalse("no poster, so not shown", posters.any { it.id == 10L })
        assertEquals(posters.sortedBy { it.finishedAt }, posters)
        assertTrue("spread over the year", posters.first().id < 4 && posters.last().id > 6)
    }

    @Test
    fun theYearIsSoFarUntilDecember() {
        val items = (1L..3L).map { finished(it, "2026-01-0$it") }
        assertEquals(true, review(items, LocalDate.of(2026, 11, 30))?.soFar)
        assertEquals(false, review(items, december)?.soFar)
        assertEquals(false, review(items, LocalDate.of(2027, 2, 1))?.soFar)
    }
}
