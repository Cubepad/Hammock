package app.hammock.ui.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.TvEpisode
import app.hammock.domain.rules.ReturnedShow
import app.hammock.ui.components.ProgressSummary
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetWordsTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val today = LocalDate.of(2026, 12, 23)

    private fun item(type: MediaType, minutes: Int? = null, total: Int? = null) = MediaItem(
        id = 1, type = type, source = Source.TMDB, externalId = "1", title = "Title", subtitle = null,
        year = null, imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = minutes,
        totalUnits = total, releaseDate = null, status = Status.IN_PROGRESS, rating = null, note = null,
        addedAt = Instant.EPOCH, startedAt = null, finishedAt = null, lastRefreshedAt = Instant.EPOCH
    )

    private fun summary(
        season: Int? = null,
        episode: Int? = null,
        page: Int? = null,
        percent: Int? = null,
        left: Int? = null,
        note: String? = null,
        returned: ReturnedShow? = null
    ) = ProgressSummary(null, season, episode, page, percent, left, note, returned)

    private fun episode(season: Int, episode: Int, title: String? = null, airs: LocalDate? = null) =
        TvEpisode(1, season, episode, title, airs, watched = false)

    private fun words(item: MediaItem, summary: ProgressSummary?, upNext: TvEpisode? = null) =
        widgetWords(resources, item, summary, upNext, today)

    @Test
    fun aShowNamesTheEpisodeToWatchNext() {
        val words =
            words(item(MediaType.TV), summary(1, 23, left = 161), episode(2, 1, "The Man Who Saved Central City"))
        assertEquals("Season 2", words.unit)
        assertEquals("E1", words.number)
        assertEquals("S2 · E1", words.line)
        assertEquals("The Man Who Saved Central City", words.detail)
        assertEquals("Next episode", words.step)
        assertTrue(words.isNext)
    }

    @Test
    fun anEpisodeStillToAirSaysWhen() {
        val show = item(MediaType.TV)
        assertEquals(
            "Airs Jan 3",
            words(show, summary(1, 2, left = 1), episode(1, 3, "Three", LocalDate.of(2027, 1, 3))).detail
        )
        assertEquals("Three", words(show, summary(1, 2, left = 1), episode(1, 3, "Three", today)).detail)
    }

    @Test
    fun aCaughtUpShowKeepsItsLastEpisodeAndOffersToFinish() {
        val words = words(item(MediaType.TV), summary(1, 8, left = 0))
        assertEquals("S1 · E8", words.line)
        assertEquals("All caught up", words.detail)
        assertEquals("Finish", words.step)
        assertFalse(words.isNext)
    }

    @Test
    fun aReturningShowNamesItsFirstNewEpisode() {
        val show = item(MediaType.TV)
        fun back(title: String?) =
            words(show, summary(left = 6, returned = ReturnedShow(episode(2, 1, title), 6)), episode(1, 4))
        assertEquals("S2 · E1", back("Ouroboros").line)
        assertEquals("New: Ouroboros", back("Ouroboros").detail)
        assertEquals("New season · S2", back(null).detail)
    }

    @Test
    fun anEpisodeWithNoNameSaysHowManyAreLeft() {
        assertEquals("3 episodes left", words(item(MediaType.TV), summary(1, 2, left = 3), episode(1, 3)).detail)
        assertNull(words(item(MediaType.TV), summary(), episode(1, 1)).detail)
    }

    @Test
    fun booksSayThePageAndGamesThePercent() {
        val book = words(item(MediaType.BOOK, total = 476), summary(page = 214, left = 262))
        assertEquals(listOf("Page", "214", "Page 214", "262 pages to go", "10 pages"), book.all())
        val game = words(item(MediaType.GAME, minutes = 25 * 60), summary(percent = 40))
        assertEquals(listOf("Played", "40%", "40%", "About 15 h left", "5%"), game.all())
        assertNull(words(item(MediaType.GAME), summary(percent = 40)).detail)
    }

    @Test
    fun gamesThatNeverEndAndMoviesHaveNothingToCount() {
        val game = words(item(MediaType.GAME), summary(note = "Gold rank"))
        assertEquals(listOf(null, null, "Playing", "Gold rank", null), game.all())
        assertEquals(listOf(null, null, "Watching", null, null), words(item(MediaType.MOVIE), null).all())
    }

    private fun WidgetWords.all() = listOf(unit, number, line, detail, step)
}
