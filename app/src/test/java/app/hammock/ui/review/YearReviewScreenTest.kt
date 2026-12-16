package app.hammock.ui.review

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.HistoryRules
import app.hammock.domain.rules.YearReviewRules
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "w411dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class YearReviewScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun movie(id: Long, on: String, rating: Int?) = MediaItem(
        id = id, type = MediaType.MOVIE, source = Source.TMDB, externalId = "$id", title = "Film $id", subtitle = null,
        year = null, imageRef = null, overview = null, genres = listOf("Drama"), runtimeMinutes = 120,
        totalUnits = null, releaseDate = null, status = Status.FINISHED, rating = rating, note = null,
        addedAt = Instant.EPOCH, startedAt = null, finishedAt = Instant.parse("${on}T20:00:00Z"),
        lastRefreshedAt = Instant.EPOCH
    )

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun nextWalksThroughTheYearAndEndsOnSharing() {
        val today = LocalDate.of(2026, 12, 15)
        val items = listOf(movie(1, "2026-01-05", 5), movie(2, "2026-03-05", 4), movie(3, "2026-03-20", null))
        val review = YearReviewRules.build(HistoryRules.build(items, ZoneOffset.UTC, 2026, today), today)
        val shared = mutableListOf<Int>()
        compose.setContent {
            HammockTheme {
                YearReviewScreen(
                    YearReviewUiState(loading = false, review = review),
                    onBack = {},
                    onShare = { year, _, _ -> shared += year.year }
                )
            }
        }
        val next = compose.onNodeWithTag(YearReviewTestTags.NEXT)
        waitForText("Your 2026")
        listOf("titles finished", "March was your busiest month", "hours of movies and shows", "You loved these most")
            .forEach {
                next.performClick()
                waitForText(it)
            }
        next.performClick()
        waitForText("Your top genre, with 3 titles")
        next.performClick()
        waitForText("Share your card")
        compose.onNodeWithContentDescription("Card to share: My 2026, 3 titles finished").assertExists()
        assertEquals(emptyList<Int>(), shared)
        compose.onNodeWithText("Share your card").performClick()
        compose.waitForIdle()
        assertEquals(listOf(2026), shared)
    }

    @Test
    fun aYearWithTooLittleSaysSo() {
        compose.setContent {
            HammockTheme { YearReviewScreen(YearReviewUiState(loading = false), onBack = {}, onShare = { _, _, _ -> }) }
        }
        compose.onNodeWithText("Not much to look back on yet").assertExists()
    }
}
