package app.hammock.domain

import app.hammock.domain.model.TvEpisode
import app.hammock.domain.rules.AiredEpisode
import app.hammock.domain.rules.ReturningRules
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReturningRulesTest {
    private val finished = LocalDate.of(2026, 3, 1)
    private val today = LocalDate.of(2026, 12, 22)

    private fun ep(season: Int, episode: Int, airs: LocalDate?) = TvEpisode(1, season, episode, "E", airs, false)

    @Test
    fun aNewSeasonBringsAShowBack() {
        val episodes = listOf(
            ep(2, 2, today),
            ep(2, 1, today.minusDays(7)),
            ep(2, 3, today.plusDays(7)),
            ep(1, 8, finished.minusYears(1)),
            ep(0, 1, today)
        )
        val back = ReturningRules.returned(episodes, finished, today)!!
        assertEquals(2 to 1, back.first.season to back.first.episode)
        assertEquals("only what is out", 2, back.out)
        assertTrue(back.newSeason)
    }

    @Test
    fun moreOfTheSameSeasonIsNotANewSeason() {
        assertFalse(ReturningRules.returned(listOf(ep(1, 9, today)), finished, today)!!.newSeason)
    }

    @Test
    fun oldOrUpcomingEpisodesDoNot() {
        val episodes = listOf(ep(1, 1, finished), ep(2, 1, today.plusDays(1)), ep(3, 1, null))
        assertNull(ReturningRules.returned(episodes, finished, today))
    }

    @Test
    fun onlySeasonsThatGrewAreFetched() {
        val saved = mapOf(1 to 10, 2 to 6)
        assertEquals(emptyList<Int>(), ReturningRules.seasonsToFetch(saved, saved, AiredEpisode(2, 6, today)))
        assertEquals(listOf(2, 3), ReturningRules.seasonsToFetch(saved, mapOf(1 to 10, 2 to 8, 3 to 1), null))
        assertEquals(listOf(2), ReturningRules.seasonsToFetch(saved, saved, AiredEpisode(2, 7, today)))
        assertEquals(listOf(1, 2), ReturningRules.seasonsToFetch(emptyMap(), mapOf(2 to 5, 1 to 5), null))
    }
}
