package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.AiredEpisode
import app.hammock.domain.rules.Countdown
import app.hammock.domain.rules.ReleaseAlert
import app.hammock.domain.rules.ReleaseRules
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseRulesTest {
    private val today = LocalDate.of(2026, 12, 8)
    private val since = LocalDate.of(2026, 12, 1)

    private fun item(type: MediaType, status: Status = Status.WANT, released: LocalDate? = null) = MediaItem(
        1, type, Source.TMDB, "1", "Thing", null, null, null, null, emptyList(), null, null, released,
        status, null, null, Instant.EPOCH, null, null, Instant.EPOCH
    )

    @Test
    fun theFirstCheckLooksBackAWeekAndLaterOnesStartAtTheLastCheck() {
        assertEquals(today.minusDays(7), ReleaseRules.since(null, today))
        assertEquals(since, ReleaseRules.since(since, today))
        assertEquals("a clock that went back", today.minusDays(7), ReleaseRules.since(today.plusDays(3), today))
    }

    @Test
    fun wantedMoviesAndGamesAndAnyLiveShowAreTracked() {
        assertTrue(ReleaseRules.isTracked(item(MediaType.MOVIE)))
        assertTrue(ReleaseRules.isTracked(item(MediaType.GAME, Status.IN_PROGRESS)))
        assertFalse(ReleaseRules.isTracked(item(MediaType.MOVIE, Status.FINISHED)))
        assertTrue("a finished show can come back", ReleaseRules.isTracked(item(MediaType.TV, Status.FINISHED)))
        assertFalse(ReleaseRules.isTracked(item(MediaType.TV, Status.DROPPED)))
        assertFalse(ReleaseRules.isTracked(item(MediaType.BOOK)))
    }

    @Test
    fun releaseDatesCountOnlyInsideTheWindow() {
        val out = ReleaseRules.dated(item(MediaType.MOVIE, released = today), since, today)
        assertEquals(ReleaseAlert.Kind.OutNow, out?.kind)
        assertNull("already reported", ReleaseRules.dated(item(MediaType.MOVIE, released = since), since, today))
        assertNull("not out yet", ReleaseRules.dated(item(MediaType.GAME, released = today.plusDays(1)), since, today))
        assertNull("no date", ReleaseRules.dated(item(MediaType.GAME), since, today))
    }

    @Test
    fun showsReportPremieresNewSeasonsAndNewEpisodes() {
        val show = item(MediaType.TV)
        val day = today.minusDays(2)
        assertEquals(ReleaseAlert.Kind.OutNow, ReleaseRules.aired(show, AiredEpisode(1, 1, day), since, today)?.kind)
        assertEquals(
            ReleaseAlert.Kind.NewSeason(3),
            ReleaseRules.aired(show, AiredEpisode(3, 1, day), since, today)?.kind
        )
        assertEquals(
            ReleaseAlert.Kind.NewEpisode(3, 4),
            ReleaseRules.aired(show, AiredEpisode(3, 4, day), since, today)?.kind
        )
        assertNull(ReleaseRules.aired(show, AiredEpisode(3, 4, since), since, today))
        assertNull(ReleaseRules.aired(show, null, since, today))
    }

    @Test
    fun onlyUnknownOrNearDatesAreFetchedAgain() {
        assertTrue(ReleaseRules.needsDateRefresh(item(MediaType.MOVIE), today))
        assertTrue(ReleaseRules.needsDateRefresh(item(MediaType.MOVIE, released = today.plusDays(10)), today))
        assertFalse(ReleaseRules.needsDateRefresh(item(MediaType.MOVIE, released = today.plusDays(60)), today))
        assertFalse(ReleaseRules.needsDateRefresh(item(MediaType.MOVIE, released = today.minusYears(3)), today))
    }

    @Test
    fun countdownGoesFromDaysToADateAndStopsOnceOut() {
        val today = LocalDate.of(2026, 12, 13)
        assertNull(ReleaseRules.countdown(null, today))
        assertTrue(ReleaseRules.justReleased(today, today))
        assertTrue(ReleaseRules.justReleased(today.minusDays(30), today))
        assertFalse(ReleaseRules.justReleased(today.minusDays(31), today))
        assertFalse(ReleaseRules.justReleased(today.plusDays(1), today))
        assertFalse(ReleaseRules.justReleased(null, today))
        assertNull(ReleaseRules.countdown(today, today))
        assertNull(ReleaseRules.countdown(today.minusDays(3), today))
        assertEquals(Countdown.Tomorrow, ReleaseRules.countdown(today.plusDays(1), today))
        assertEquals(Countdown.Days(13), ReleaseRules.countdown(today.plusDays(13), today))
        assertEquals(Countdown.On(today.plusDays(14), soon = true), ReleaseRules.countdown(today.plusDays(14), today))
        assertEquals(
            Countdown.On(today.plusDays(400), soon = false),
            ReleaseRules.countdown(today.plusDays(400), today)
        )
        assertTrue(ReleaseRules.isOut(null, today))
        assertFalse(ReleaseRules.isOut(today.plusDays(1), today))
    }
}
