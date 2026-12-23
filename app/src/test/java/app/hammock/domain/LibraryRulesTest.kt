package app.hammock.domain

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.LibraryRules
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRulesTest {
    private fun item(title: String, maker: String? = null, note: String? = null, status: Status = Status.WANT) =
        MediaItem(
            id = title.hashCode().toLong(), type = MediaType.MOVIE, source = Source.TMDB, externalId = title,
            title = title, subtitle = maker, year = null, imageRef = null, overview = null, genres = emptyList(),
            runtimeMinutes = null, totalUnits = null, releaseDate = null, status = status, rating = null, note = note,
            addedAt = Instant.EPOCH, startedAt = null, finishedAt = null, lastRefreshedAt = Instant.EPOCH
        )

    private val library = listOf(
        item("The Lord of the Rings", "J. R. R. Tolkien"),
        item("Dune: Part Two", "Denis Villeneuve"),
        item("Dune", "Frank Herbert"),
        item("Arrival", "Denis Villeneuve"),
        item("Amélie", note = "Recommended by Sam, watch with subtitles"),
        item("Batman Begins")
    )

    private fun titles(query: String) = LibraryRules.search(library, query).map { it.item.title }

    @Test
    fun theExactTitleComesFirst() = assertEquals(listOf("Dune", "Dune: Part Two"), titles("dune"))

    @Test
    fun everyWordMatchesTheStartOfAWord() {
        assertEquals(listOf("The Lord of the Rings"), titles("lord ri"))
        assertEquals(listOf("The Lord of the Rings"), titles("rings lord"))
    }

    @Test
    fun whoMadeItCountsAloneOrWithTheTitle() {
        assertEquals(listOf("Arrival", "Dune: Part Two"), titles("villeneuve"))
        assertEquals(listOf("Dune: Part Two"), titles("dune villeneuve"))
    }

    @Test
    fun accentsAndCaseDontMatter() = assertEquals(listOf("Amélie"), titles("AMELIE"))

    @Test
    fun insideAWordOnlyForLongerSearches() {
        assertEquals(listOf("Batman Begins"), titles("man"))
        assertTrue(titles("an").none { it == "Batman Begins" })
    }

    @Test
    fun aNoteIsFoundAndQuoted() {
        val match = LibraryRules.search(library, "subtitles").single()
        assertEquals("Amélie", match.item.title)
        assertEquals("…by Sam, watch with subtitles", match.note)
        assertNull("the title matched, so no note", LibraryRules.search(library, "amelie").single().note)
    }

    @Test
    fun whatYoureInTheMiddleOfWinsATie() {
        val both = listOf(item("Alien Covenant"), item("Alien Romulus", status = Status.IN_PROGRESS))
        assertEquals("Alien Romulus", LibraryRules.search(both, "alien").first().item.title)
    }

    @Test
    fun onlyPunctuationFindsNothing() = assertTrue(titles("!!").isEmpty())
}
