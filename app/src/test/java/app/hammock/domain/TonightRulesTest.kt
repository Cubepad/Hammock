package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.TimeBudget
import app.hammock.domain.rules.TonightRules
import java.time.Instant
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightRulesTest {
    private fun item(
        id: Long,
        type: MediaType = MediaType.MOVIE,
        runtime: Int? = null,
        status: Status = Status.WANT,
        added: Long = id
    ) = MediaItem(
        id, type, Source.TMDB, "$id", "Item $id", null, null, null, null, emptyList(), runtime, null, null,
        status, null, null, Instant.ofEpochSecond(added), null, null, Instant.EPOCH
    )

    @Test
    fun moviesFitByRuntimeAndUnknownRuntimeOnlyFitsAnyLength() {
        assertTrue(TonightRules.fits(item(1, runtime = 118), TimeBudget.TWO_HOURS))
        assertTrue(TonightRules.fits(item(1, runtime = 120), TimeBudget.TWO_HOURS))
        assertFalse(TonightRules.fits(item(1, runtime = 121), TimeBudget.TWO_HOURS))
        assertFalse(TonightRules.fits(item(1, runtime = null), TimeBudget.THREE_HOURS))
        assertTrue(TonightRules.fits(item(1, runtime = null), TimeBudget.ANY))
    }

    @Test
    fun showsFitByOneEpisodeAndBooksAndGamesFitAnyTime() {
        assertTrue(TonightRules.fits(item(1, MediaType.TV, runtime = 50), TimeBudget.ONE_HOUR))
        assertFalse(TonightRules.fits(item(1, MediaType.TV, runtime = 70), TimeBudget.ONE_HOUR))
        assertTrue("typical episode assumed", TonightRules.fits(item(1, MediaType.TV), TimeBudget.ONE_HOUR))
        assertTrue(TonightRules.fits(item(1, MediaType.BOOK), TimeBudget.ONE_HOUR))
        assertTrue(TonightRules.fits(item(1, MediaType.GAME), TimeBudget.ONE_HOUR))
    }

    @Test
    fun onlyWantToItemsAreCandidates() {
        val items = listOf(
            item(1, status = Status.IN_PROGRESS),
            item(2, status = Status.FINISHED),
            item(3, status = Status.DROPPED),
            item(4)
        )
        assertEquals(listOf(4L), TonightRules.candidates(items, TimeBudget.ANY).map { it.id })
    }

    @Test
    fun titlesNotOutYetAreLeftOutOfTonight() {
        val today = LocalDate.of(2026, 12, 13)
        val items = listOf(
            item(1).copy(releaseDate = today.plusDays(1)),
            item(2).copy(releaseDate = today),
            item(3)
        )
        assertEquals(listOf(2L, 3L), TonightRules.candidates(items, TimeBudget.ANY, today).map { it.id })
        assertEquals(listOf(2L, 3L), TonightRules.suggestions(items, TimeBudget.ANY, today = today).map { it.id })
    }

    @Test
    fun suggestionsMixTypesAndPreferOlderAdditions() {
        val items = listOf(
            item(1, MediaType.MOVIE, runtime = 90, added = 10),
            item(2, MediaType.MOVIE, runtime = 90, added = 5),
            item(3, MediaType.BOOK, added = 7),
            item(4, MediaType.BOOK, added = 8),
            item(5, MediaType.GAME, added = 9)
        )
        val picks = TonightRules.suggestions(items, TimeBudget.ANY)
        // Movies hold the oldest item, then books, then games: one of each before any repeats.
        assertEquals(listOf(2L, 3L, 5L), picks.map { it.id })
    }

    @Test
    fun suggestionsFillFromOneTypeWhenThatIsAllThereIs() {
        val items = (1L..5L).map { item(it, MediaType.BOOK, added = 10 - it) }
        assertEquals(listOf(5L, 4L, 3L), TonightRules.suggestions(items, TimeBudget.ANY).map { it.id })
    }

    @Test
    fun suggestionsRespectTheTimeBudget() {
        val items = listOf(
            item(1, runtime = 160, added = 1),
            item(2, MediaType.TV, runtime = 30, added = 2),
            item(3, runtime = 95, added = 3)
        )
        assertEquals(listOf(2L, 3L), TonightRules.suggestions(items, TimeBudget.TWO_HOURS).map { it.id }.sorted())
    }

    @Test
    fun pickForMeDrawsFromEverythingThatFitsAndAvoidsTheLastPick() {
        val items = listOf(item(1, runtime = 90), item(2, runtime = 200), item(3, MediaType.BOOK))
        repeat(20) { seed ->
            val pick = TonightRules.pick(items, TimeBudget.TWO_HOURS, Random(seed), avoidId = 1)
            assertEquals(3L, pick?.id)
        }
        val seen = (0 until 40).mapNotNull { TonightRules.pick(items, TimeBudget.ANY, Random(it))?.id }.toSet()
        assertEquals(setOf(1L, 2L, 3L), seen)
    }

    @Test
    fun pickForMeRepeatsWhenOnlyOneThingFitsAndIsNullWhenNothingDoes() {
        val only = listOf(item(1, runtime = 90))
        assertEquals(1L, TonightRules.pick(only, TimeBudget.ANY, Random(1), avoidId = 1)?.id)
        assertNull(TonightRules.pick(only, TimeBudget.ONE_HOUR, Random(1)))
        assertNull(TonightRules.pick(emptyList(), TimeBudget.ANY, Random(1)))
    }

    @Test
    fun pickForMeIsRandomNotAlwaysTheOldest() {
        val items = (1L..6L).map { item(it, MediaType.GAME) }
        val picks = (0 until 30).map { TonightRules.pick(items, TimeBudget.ANY, Random(it))?.id }
        assertNotEquals(1, picks.toSet().size)
    }

    @Test
    fun withATimeChosenTheShortestGameComesFirst() {
        val items = listOf(
            item(1, MediaType.GAME),
            item(2, MediaType.GAME, runtime = 4000),
            item(3, MediaType.GAME, runtime = 480)
        )
        assertEquals(listOf(3L, 2L, 1L), TonightRules.suggestions(items, TimeBudget.ONE_HOUR).map { it.id })
        assertEquals(listOf(1L, 2L, 3L), TonightRules.suggestions(items, TimeBudget.ANY).map { it.id })
    }
}
