package app.hammock.domain

import app.hammock.domain.rules.SeriesRules
import app.hammock.testutil.movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesRulesTest {
    private val series = listOf(movie("1"), movie("2"), movie("3"))

    @Test
    fun theNextOneFollowsTheOneJustFinished() {
        assertEquals("2", SeriesRules.next(series, movie("1").key, emptySet())?.externalId)
        assertNull("the last has nothing after it", SeriesRules.next(series, movie("3").key, emptySet()))
    }

    @Test
    fun finishedOnesAreSkipped() {
        assertEquals("3", SeriesRules.next(series, movie("1").key, setOf(movie("2").key))?.externalId)
    }

    @Test
    fun aMovieOutsideTheSeriesHasNoNext() {
        assertNull(SeriesRules.next(series, movie("9").key, emptySet()))
        assertNull(SeriesRules.next(emptyList(), movie("1").key, emptySet()))
    }
}
