package app.hammock.domain

import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.rules.SearchRules
import app.hammock.testutil.book
import app.hammock.testutil.game
import app.hammock.testutil.movie
import app.hammock.testutil.show
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchRulesTest {
    private fun ids(query: String, vararg sources: List<MediaMetadata>) =
        SearchRules.rank(sources.toList(), query).map { it.externalId }

    @Test
    fun theOneEverybodyKnowsBeatsItsNamesakes() {
        val film = movie("film", "Elden Ring").copy(fame = 0.4)
        val guide = book("guide", "Elden Ring").copy(fame = 0.2)
        val game = game("game", "Elden Ring").copy(fame = 1.0)
        assertEquals(listOf("game", "film", "guide"), ids("elden ring", listOf(film), listOf(guide), listOf(game)))
    }

    @Test
    fun aFamousSequelBeatsAnObscureNamesakeButNotTheTitleItself() {
        val movies = listOf(movie("two", "Dune: Part Two").copy(fame = 1.0), movie("one", "Dune").copy(fame = 1.0))
        val obscure = book("obscure", "Dune").copy(fame = 0.05)
        assertEquals(listOf("one", "two", "obscure"), ids("Dune", movies, listOf(obscure)))
    }

    @Test
    fun articlesCaseAndAccentsMakeNoDifference() {
        val series = show("series", "The Witcher").copy(fame = 0.5)
        val other = game("other", "Witcher Tales").copy(fame = 0.5)
        assertEquals("series", ids("witcher", listOf(other), listOf(series)).first())
        val pokemon = game("p", "Pokémon").copy(fame = 0.5)
        assertEquals("p", ids("pokemon", listOf(show("s", "Pokemon Tales").copy(fame = 0.5)), listOf(pokemon)).first())
    }

    @Test
    fun searchingForAnAuthorFindsTheirBooks() {
        val theirs = book("theirs", "Project Hail Mary").copy(subtitle = "Andy Weir", fame = 0.6)
        val unrelated = movie("unrelated", "Andy").copy(fame = 0.6)
        assertEquals("theirs", ids("andy weir", listOf(unrelated), listOf(theirs)).first())
    }

    @Test
    fun fameAloneIsNotAMatch() {
        val asked = book("asked", "A Study of Project Hail Mary")
        val padding = book("padding", "Romeo and Juliet").copy(fame = 1.0)
        assertEquals(listOf("asked", "padding"), ids("project hail mary", listOf(padding, asked)))
    }

    @Test
    fun tiesKeepEachSourcesOwnOrder() {
        assertEquals(listOf("1", "2", "3"), ids("x", listOf(movie("1", "A1"), movie("2", "B2"), movie("3", "C3"))))
    }

    @Test
    fun fameRunsFromNothingToOne() {
        assertEquals(0.0, SearchRules.fame(0.0, 1_000.0), 0.0)
        assertEquals(1.0, SearchRules.fame(50_000.0, 1_000.0), 0.0)
    }
}
