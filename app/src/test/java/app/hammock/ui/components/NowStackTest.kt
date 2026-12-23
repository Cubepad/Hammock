package app.hammock.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Progress
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What's on the go: its order, and the big card's button. */
@RunWith(RobolectricTestRunner::class)
class NowStackTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-20T20:00:00Z")

    private fun show(id: Long, title: String) = MediaItem(
        id = id, type = MediaType.TV, source = Source.TMDB, externalId = "$id", title = title, subtitle = null,
        year = 2026, imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = 57, totalUnits = 8,
        releaseDate = null, status = Status.IN_PROGRESS, rating = null, note = null, addedAt = now, startedAt = now,
        finishedAt = null, lastRefreshedAt = now
    )

    private fun watchedAt(id: Long, minutesAgo: Long) =
        id to Progress(id, season = 1, episode = 1, updatedAt = now.minusSeconds(minutesAgo * 60))

    @Test
    fun showsWithNothingLeftComeAfterTheRest() {
        val items = listOf(show(1, "Caught up"), show(2, "Older"), show(3, "Newer"))
        val order = onTheGo(
            items,
            mapOf(watchedAt(1, 0), watchedAt(2, 60), watchedAt(3, 5)),
            mapOf(1L to (8 to 8), 2L to (1 to 8), 3L to (3 to 8))
        ).map { (item, _) -> item.title }
        assertEquals(listOf("Newer", "Older", "Caught up"), order)
    }

    @Test
    fun aLongTitleDoesNotSquashTheButton() {
        val item = show(1, "The Extraordinarily Long Adventures of a Show With a Title That Wraps")
        val summary = progressSummary(item, watchedAt(1, 0).second, 3 to 8)
        compose.setContent {
            HammockTheme { NowStack(listOf(InProgressEntry(item, summary)), {}, {}, Modifier.width(360.dp)) }
        }
        compose.onNodeWithContentDescription("Mark the next episode of ${item.title} watched")
            .assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun aShowWithNothingLeftOffersToFinishIt() {
        val item = show(1, "Lanterns")
        val summary = progressSummary(item, watchedAt(1, 0).second, 8 to 8)
        compose.setContent { HammockTheme { NowStack(listOf(InProgressEntry(item, summary)), {}, {}) } }
        compose.onNodeWithText("Finish").assertExists()
        compose.onNodeWithContentDescription("Finish Lanterns").assertExists()
    }

    @Test
    fun aGameWithProgressTurnedOffShowsItsNoteAndNoStep() {
        val item = show(1, "Avatar Legends").copy(type = MediaType.GAME, runtimeMinutes = 851)
        val summary =
            progressSummary(item, Progress(1, milestoneNote = "Gold rank", updatedAt = now, endless = true), null)
        compose.setContent { HammockTheme { NowStack(listOf(InProgressEntry(item, summary)), {}, {}) } }
        compose.onNodeWithContentDescription("Avatar Legends, Gold rank", substring = true).assertExists()
        compose.onNodeWithText("%", substring = true).assertDoesNotExist()
        compose.onNodeWithText("left", substring = true).assertDoesNotExist()
    }

    @Test
    fun aGameSaysAboutHowMuchIsLeft() {
        val item = show(1, "Rift Apart").copy(type = MediaType.GAME, runtimeMinutes = 851)
        val summary = progressSummary(item, Progress(1, percent = 40, updatedAt = now), null)
        compose.setContent { HammockTheme { NowStack(listOf(InProgressEntry(item, summary)), {}, {}) } }
        compose.onNodeWithContentDescription("40%, About 8 h 30 min left", substring = true).assertExists()
    }
}
