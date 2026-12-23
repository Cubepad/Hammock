package app.hammock.data.repository

import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.tmdb.TvShowDetails
import app.hammock.domain.model.SeasonInfo
import app.hammock.domain.model.Status
import app.hammock.domain.rules.AiredEpisode
import app.hammock.domain.rules.EpisodeRef
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.episodes
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.show
import java.time.Duration
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A show finished on 1 December 2026 whose second season starts on the 10th. */
@RunWith(RobolectricTestRunner::class)
class ReturningShowsTest {
    private lateinit var db: HammockDatabase
    private lateinit var media: MediaRepository
    private lateinit var progress: ProgressRepository
    private val clock = MutableClock()
    private val tmdb = FakeTmdb()

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        media =
            MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), ListRepository(db, TestListNames, clock), clock)
        progress = ProgressRepository(db, tmdb, media, clock)
    }

    @After
    fun tearDown() = db.close()

    private fun aired(season: Int, from: LocalDate) =
        episodes(season, 3).mapIndexed { i, e -> e.copy(airDate = from.plusDays(7L * i)) }

    private fun details(seasons: Int, last: AiredEpisode) =
        TvShowDetails(show("5", "Lanterns"), (1..seasons).map { SeasonInfo(it, 3, null) }, null, true, last)

    private suspend fun finishedShow(): Long {
        val premiere = LocalDate.of(2026, 12, 10)
        tmdb.seasons = mapOf(
            ("5" to 1) to aired(1, LocalDate.of(2025, 1, 1)),
            ("5" to 2) to aired(2, premiere)
        )
        tmdb.tvDetails = mapOf("5" to details(1, AiredEpisode(1, 3, LocalDate.of(2025, 1, 15))))
        val id = media.addToLibrary(show("5", "Lanterns"), status = Status.FINISHED)
        tmdb.tvDetails = mapOf("5" to details(2, AiredEpisode(2, 1, premiere)))
        return id
    }

    private suspend fun returned(id: Long) = progress.observeReturned().first()[id]

    @Test
    fun comesBackWhenItsNewSeasonAirsAndUndoPutsItBack() = runTest {
        val id = finishedShow()
        progress.syncSeason(id, 1)
        progress.markWatchedThrough(id, 1, 3)
        clock.advance(Duration.ofDays(2))
        progress.checkForNewEpisodes()
        assertEquals("not out yet", null, returned(id))

        clock.advance(Duration.ofDays(8))
        val back = returned(id)!!
        assertEquals(2, back.first.season)
        assertEquals("the other episodes are still to come", 1, back.out)

        val before = requireNotNull(progress.snapshot(id))
        assertEquals(QuickStep.Episode(EpisodeRef(2, 1)), progress.quickStep(requireNotNull(media.getItem(id))))
        assertEquals(Status.IN_PROGRESS, media.getItem(id)?.status)
        assertEquals(null, returned(id))

        progress.restore(before)
        assertEquals(Status.FINISHED, media.getItem(id)?.status)
        assertEquals(back, returned(id))
    }

    @Test
    fun oneAddedAsWatchedComesBackWithItsOldEpisodesTicked() = runTest {
        val id = finishedShow()
        assertTrue(progress.observeEpisodes(id).first().isEmpty())
        clock.advance(Duration.ofDays(10))
        progress.checkForNewEpisodes()
        assertEquals(3 to 6, progress.observeEpisodeCounts().first()[id])
        assertEquals(1, returned(id)?.first?.episode)
        assertEquals("still finished until you start it", Status.FINISHED, media.getItem(id)?.status)
    }

    @Test
    fun episodesAreLookedForOnceADayAndLeftAloneOffline() = runTest {
        val id = finishedShow()
        progress.syncSeason(id, 1)
        clock.advance(Duration.ofDays(10))
        tmdb.failDetails = NetworkResult.NetworkError
        progress.checkForNewEpisodes()
        assertEquals(3, progress.observeEpisodes(id).first().size)

        tmdb.failDetails = null
        progress.checkForNewEpisodes()
        assertEquals(6, progress.observeEpisodes(id).first().size)
        val checked = media.getItem(id)?.lastRefreshedAt
        clock.advance(Duration.ofHours(2))
        progress.checkForNewEpisodes()
        assertEquals(checked, media.getItem(id)?.lastRefreshedAt)
    }
}
