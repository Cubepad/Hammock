package app.hammock.data.alerts

import androidx.datastore.preferences.core.emptyPreferences
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.tmdb.TvShowDetails
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.Status
import app.hammock.domain.rules.AiredEpisode
import app.hammock.domain.rules.ReleaseAlert
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import app.hammock.testutil.show
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReleaseCheckerTest {
    private lateinit var db: HammockDatabase
    private val clock = MutableClock() // 2026-12-01
    private val today = LocalDate.of(2026, 12, 1)
    private val tmdb = FakeTmdb()
    private lateinit var media: MediaRepository
    private val settings = SettingsRepository(InMemoryDataStore(emptyPreferences()))
    private lateinit var checker: ReleaseChecker

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        media =
            MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), ListRepository(db, TestListNames, clock), clock)
        checker = ReleaseChecker(media, ProgressRepository(db, tmdb, media, clock), settings, clock)
    }

    @After
    fun tearDown() = db.close()

    private fun showDetails(id: String, aired: AiredEpisode?) =
        TvShowDetails(show(id).copy(totalUnits = 20), emptyList(), null, true, aired)

    @Test
    fun nothingIsCheckedWhileAlertsAreOff() = runTest {
        tmdb.details = mapOf("1" to movie("1").copy(releaseDate = today))
        media.addToLibrary(movie("1"))
        assertEquals(emptyList<ReleaseAlert>(), checker.check().alerts)
        assertNull(settings.lastReleaseCheck())
    }

    @Test
    fun reportsReleasesAndNewEpisodesOnceThenMovesTheWindow() = runTest {
        settings.setReleaseAlerts(true)
        tmdb.details = mapOf(
            "1" to movie("1", "Out today").copy(releaseDate = today),
            "2" to movie("2", "Next year").copy(releaseDate = today.plusYears(1))
        )
        tmdb.tvDetails = mapOf("10" to showDetails("10", AiredEpisode(2, 1, today.minusDays(1))))
        media.addToLibrary(movie("1"))
        media.addToLibrary(movie("2"))
        val showId = media.addToLibrary(show("10"))

        val first = checker.check()
        assertTrue(first.complete)
        assertEquals(
            listOf("Out today" to ReleaseAlert.Kind.OutNow, "Show 10" to ReleaseAlert.Kind.NewSeason(2)),
            first.alerts.map { it.title to it.kind }.sortedBy { it.first }
        )
        assertEquals(today, settings.lastReleaseCheck())
        assertEquals("show metadata refreshed on the way", 20, media.getItem(showId)?.totalUnits)

        clock.advance(java.time.Duration.ofDays(7))
        assertEquals("nothing new since", emptyList<ReleaseAlert>(), checker.check().alerts)
    }

    @Test
    fun finishedMoviesAndDroppedShowsAreLeftAlone() = runTest {
        settings.setReleaseAlerts(true)
        tmdb.details = mapOf("1" to movie("1").copy(releaseDate = today))
        tmdb.tvDetails = mapOf("10" to showDetails("10", AiredEpisode(1, 5, today)))
        media.setStatus(media.addToLibrary(movie("1")), Status.FINISHED)
        media.setStatus(media.addToLibrary(show("10")), Status.DROPPED)
        assertEquals(emptyList<ReleaseAlert>(), checker.check().alerts)
    }

    @Test
    fun anUnreachableShowKeepsTheWindowOpenUntilTheLastTry() = runTest {
        settings.setReleaseAlerts(true)
        tmdb.tvDetails = mapOf("10" to showDetails("10", null))
        media.addToLibrary(show("10"))
        tmdb.failDetails = NetworkResult.NetworkError

        val result = checker.check()
        assertFalse(result.complete)
        assertNull(settings.lastReleaseCheck())

        checker.check(lastTry = true)
        assertEquals(today, settings.lastReleaseCheck())
    }
}
