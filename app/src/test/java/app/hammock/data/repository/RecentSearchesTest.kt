package app.hammock.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchesTest {
    @Test
    fun newestComesFirst() {
        assertEquals(listOf("dune", "loki"), RecentSearches.add(listOf("loki"), "dune"))
    }

    @Test
    fun repeatsMoveToTheFrontIgnoringCaseAndSpaces() {
        assertEquals(listOf("Loki", "dune"), RecentSearches.add(listOf("dune", "loki"), "  Loki "))
        assertEquals(listOf("the last of us"), RecentSearches.add(emptyList(), "the  last   of us"))
        assertEquals(listOf("Avatar"), RecentSearches.add(listOf("avatar"), "Avatar."))
    }

    @Test
    fun keepsAtMostEight() {
        val full = (1..8).map { "q$it" }
        val after = RecentSearches.add(full, "new")
        assertEquals(RecentSearches.MAX, after.size)
        assertEquals("new", after.first())
        assertEquals("q7", after.last())
    }

    @Test
    fun blankQueriesAreIgnored() {
        assertEquals(listOf("loki"), RecentSearches.add(listOf("loki"), "   "))
    }

    @Test
    fun encodesAndDecodes() {
        val list = listOf("dune", "the last of us")
        assertEquals(list, RecentSearches.decode(RecentSearches.encode(list)))
        assertEquals(emptyList<String>(), RecentSearches.decode(null))
        assertEquals(emptyList<String>(), RecentSearches.decode(""))
    }
}
