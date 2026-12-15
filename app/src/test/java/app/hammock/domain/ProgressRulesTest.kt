package app.hammock.domain

import app.hammock.domain.model.Status
import app.hammock.domain.rules.EpisodeRef
import app.hammock.domain.rules.ProgressRules
import app.hammock.domain.rules.StatusDates
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressRulesTest {
    private val s1 = (1..3).map { EpisodeRef(1, it) }
    private val s2 = (1..2).map { EpisodeRef(2, it) }
    private val now = Instant.parse("2026-12-01T10:00:00Z")
    private val earlier = Instant.parse("2026-11-01T10:00:00Z")

    @Test
    fun nextEpisodeStartsAtFirstRegularEpisode() {
        val withSpecials = listOf(EpisodeRef(0, 1)) + s2 + s1
        assertEquals(EpisodeRef(1, 1), ProgressRules.nextEpisode(withSpecials, null))
    }

    @Test
    fun nextEpisodeCrossesSeasonBoundary() {
        assertEquals(EpisodeRef(2, 1), ProgressRules.nextEpisode(s1 + s2, EpisodeRef(1, 3)))
    }

    @Test
    fun nextEpisodeIsNullAfterLastKnownEpisode() {
        assertNull(ProgressRules.nextEpisode(s1 + s2, EpisodeRef(2, 2)))
    }

    @Test
    fun nextEpisodeGuessesWithoutEpisodeList() {
        assertEquals(EpisodeRef(1, 1), ProgressRules.nextEpisode(emptyList(), null))
        assertEquals(EpisodeRef(3, 5), ProgressRules.nextEpisode(emptyList(), EpisodeRef(3, 4)))
    }

    @Test
    fun lastWatchedIgnoresSpecials() {
        assertEquals(
            EpisodeRef(1, 2),
            ProgressRules.lastWatched(listOf(EpisodeRef(0, 9), EpisodeRef(1, 2), EpisodeRef(1, 1)))
        )
        assertNull(ProgressRules.lastWatched(listOf(EpisodeRef(0, 1))))
    }

    @Test
    fun pagesAndPercentAreClamped() {
        assertEquals(476, ProgressRules.clampPage(500, 476))
        assertEquals(0, ProgressRules.clampPage(-3, 476))
        assertEquals(900, ProgressRules.clampPage(900, null))
        assertEquals(100, ProgressRules.clampPercent(140))
        assertEquals(0, ProgressRules.clampPercent(-1))
    }

    @Test
    fun fractionNeedsATotal() {
        assertEquals(0.5f, ProgressRules.fraction(238, 476))
        assertNull(ProgressRules.fraction(10, null))
        assertEquals(1f, ProgressRules.fraction(600, 476))
    }

    @Test
    fun startingSetsStartDateOnce() {
        val started = ProgressRules.transition(Status.WANT, Status.IN_PROGRESS, StatusDates(null, null), now)
        assertEquals(StatusDates(now, null), started)
        val again = ProgressRules.transition(Status.DROPPED, Status.IN_PROGRESS, StatusDates(earlier, null), now)
        assertEquals(earlier, again.startedAt)
    }

    @Test
    fun finishingSetsBothDatesAndLeavingClearsFinish() {
        val finished = ProgressRules.transition(Status.WANT, Status.FINISHED, StatusDates(null, null), now)
        assertEquals(StatusDates(now, now), finished)
        val reopened = ProgressRules.transition(Status.FINISHED, Status.IN_PROGRESS, StatusDates(earlier, now), now)
        assertEquals(StatusDates(earlier, null), reopened)
        val reset = ProgressRules.transition(Status.FINISHED, Status.WANT, StatusDates(earlier, now), now)
        assertEquals(StatusDates(null, null), reset)
    }

    @Test
    fun sameStatusChangesNothing() {
        val dates = StatusDates(earlier, earlier)
        assertEquals(dates, ProgressRules.transition(Status.FINISHED, Status.FINISHED, dates, now))
    }

    @Test
    fun ratingRange() {
        assertTrue(ProgressRules.isValidRating(null))
        assertTrue(ProgressRules.isValidRating(5))
        assertFalse(ProgressRules.isValidRating(0))
        assertFalse(ProgressRules.isValidRating(6))
    }
}
