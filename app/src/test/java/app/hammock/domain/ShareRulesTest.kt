package app.hammock.domain

import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.rules.ShareRules
import app.hammock.testutil.book
import app.hammock.testutil.game
import app.hammock.testutil.movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shapes real apps share in. */
class ShareRulesTest {
    private fun first(text: String?, subject: String? = null) = ShareRules.read(text, subject).candidates.firstOrNull()

    private fun assertReads(vararg cases: Pair<String, String>) {
        val wrong = cases.mapNotNull { (shared, title) ->
            val got = ShareRules.read(shared).candidates
            if (got.firstOrNull() == title) null else "$shared\n    wanted $title, got $got"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun youtubeWrapsTheVideoTitleAroundTheLink() {
        val shared = ShareRules.read(
            "https://youtu.be/abc123?si=XyZ",
            "Watch \"Marvel Studios' Avengers: Doomsday | Official Trailer | In Theaters December 18\" on YouTube"
        )
        assertEquals(listOf("Marvel Studios' Avengers: Doomsday", "Avengers: Doomsday"), shared.candidates.take(2))
        assertEquals(MediaType.MOVIE, shared.type)
    }

    @Test
    fun trailerTitlesLoseTheTrailerPart() = assertReads(
        "Dune: Part Three | Official Teaser Trailer" to "Dune: Part Three",
        "Dune Part Three Official Trailer (2026)" to "Dune Part Three",
        "Avatar Legends: The Fighting Game - Official Launch Trailer" to "Avatar Legends: The Fighting Game",
        "Marvel's Wolverine - Gameplay Trailer | PS5 Games" to "Marvel's Wolverine",
        "Official Trailer: Hades II" to "Hades II",
        "Severance — Season 2 Official Trailer | Apple TV+" to "Severance",
        "Lanterns Season 2 Trailer" to "Lanterns",
        "THE ODYSSEY | New Trailer #odyssey #nolan" to "THE ODYSSEY"
    )

    @Test
    fun browserPageTitlesLoseTheSite() = assertReads(
        "Dune: Part Two (2024) - IMDb" to "Dune: Part Two",
        "Dune: Part Two - Wikipedia" to "Dune: Part Two",
        "The Bear (TV Series 2022– ) - IMDb" to "The Bear",
        "Hades II on Steam" to "Hades II",
        "Save 20% on Hades II on Steam" to "Hades II",
        "\u200EDune: Part Two (2024) directed by Denis Villeneuve • Reviews, film + cast • Letterboxd" to
            "Dune: Part Two",
        "Project Hail Mary by Andy Weir | Goodreads" to "Project Hail Mary",
        "Check out \"Stranger Things\" on Netflix" to "Stranger Things"
    )

    @Test
    fun headlinesGiveTheQuotedTitle() = assertReads(
        "First trailer for “Project Hail Mary” lands ahead of its March release" to "Project Hail Mary",
        "Why ‘The Pitt’ is the best show on TV" to "The Pitt"
    )

    @Test
    fun plainHeadlinesGiveTheirNames() {
        val shared = ShareRules.read("Why the internet can't stop talking about Severance - The Daily Something")
        assertEquals("Severance", shared.candidates.first())
        assertTrue("a name can be a person, so the other guesses stay on offer", shared.guessed)
        assertEquals("The Witcher", first("Netflix renews The Witcher for another season"))
        assertEquals("Dune: Part Three", first("Everything we know about Dune: Part Three's story so far"))
        assertFalse(ShareRules.read("Dune: Part Three | Official Trailer").guessed)
    }

    @Test
    fun titlesThatLookLikeNoiseSurvive() = assertReads(
        "Watch Dogs" to "Watch Dogs",
        "Stand by Me" to "Stand by Me",
        "Spider-Man: Brand New Day" to "Spider-Man: Brand New Day",
        "1917" to "1917",
        "Trailer Park Boys" to "Trailer Park Boys",
        "Final Fantasy VII Rebirth" to "Final Fantasy VII Rebirth",
        "The Official Story" to "The Official Story",
        "Everything Everywhere All at Once" to "Everything Everywhere All at Once",
        "It" to "It"
    )

    @Test
    fun aBareLinkIsReadFromItsAddress() {
        assertEquals("Hades II", first("https://store.steampowered.com/app/1145350/Hades_II/"))
        assertEquals(MediaType.GAME, ShareRules.read("https://store.steampowered.com/app/1145350/Hades_II/").type)
        assertEquals("dune part two", first("https://letterboxd.com/film/dune-part-two/"))
        assertEquals("sinners", first("https://letterboxd.com/film/sinners/"))
        assertEquals("project hail mary", first("https://www.goodreads.com/book/show/54493401-project-hail-mary?ref=x"))
        assertEquals("Dune", first("https://en.wikipedia.org/wiki/Dune_(novel)"))
        assertEquals("the legend of zelda", first("https://www.igdb.com/games/the-legend-of-zelda"))
    }

    @Test
    fun linksToTheSourcesNameTheExactTitle() {
        val tmdb = ShareRules.read("https://www.themoviedb.org/movie/693134-dune-part-two?language=en-US")
        assertEquals(MediaKey(MediaType.MOVIE, Source.TMDB, "693134"), tmdb.link)
        assertEquals(
            MediaKey(MediaType.TV, Source.TMDB, "95396"),
            ShareRules.read("https://www.themoviedb.org/tv/95396").link
        )
        assertEquals(
            MediaKey(MediaType.BOOK, Source.OPEN_LIBRARY, "OL27448W"),
            ShareRules.read("Look: https://openlibrary.org/works/OL27448W/The_Lord_of_the_Rings").link
        )
        assertNull(ShareRules.read("https://www.themoviedb.org/person/123-someone").link)
        assertNull(ShareRules.read("https://themoviedb.org.example.com/movie/1").link)
    }

    @Test
    fun aLinkThatSaysNothingGivesNothing() {
        assertTrue(ShareRules.read("https://youtu.be/dQw4w9WgXcQ?si=abc").candidates.isEmpty())
        assertTrue(ShareRules.read("https://www.youtube.com/watch?v=dQw4w9WgXcQ").candidates.isEmpty())
        assertTrue(ShareRules.read("https://www.imdb.com/title/tt15239678/").candidates.isEmpty())
        assertTrue(ShareRules.read("https://www.netflix.com/title/80057281").candidates.isEmpty())
        assertTrue(ShareRules.read(null, null).candidates.isEmpty())
        assertTrue(ShareRules.read("   ", "").candidates.isEmpty())
        assertTrue("broken links don't crash", ShareRules.read("http://[bad").candidates.isEmpty())
    }

    @Test
    fun aDashInsideATitleIsTriedWholeFirst() {
        val shared = ShareRules.read("Mission: Impossible – The Final Reckoning | Official Trailer")
        assertEquals("Mission: Impossible - The Final Reckoning", shared.candidates.first())
        assertEquals(3, ShareRules.score("Mission: Impossible - The Final Reckoning", shared.candidates.first()))
        val article = ShareRules.read("Hades II - Some Unknown Blog").candidates
        assertTrue("the parts are tried too: $article", "Hades II" in article)
    }

    @Test
    fun trailerWordsAloneAreNotATitle() {
        assertTrue(ShareRules.read("Official Trailer https://youtu.be/ab-cd_efgh").candidates.isEmpty())
        assertTrue(ShareRules.read("Season 2").candidates.isEmpty())
    }

    @Test
    fun articleLinksGiveTheTitleBeforeTheNews() {
        assertEquals("dune part three", first("https://example.com/2026/12/dune-part-three-trailer-breakdown/"))
    }

    @Test
    fun hugeSharesAreCutShort() {
        assertTrue(ShareRules.read("word ".repeat(100_000)).candidates.size <= ShareRules.MAX_CANDIDATES)
    }

    @Test
    fun resultsPutTheSameNameFirstThenTheKindThenTheYear() {
        val rows = listOf(
            movie("1", "Dune: Prophecy"),
            movie("2", "Dune").copy(year = 1984),
            movie("3", "Dune").copy(year = 2021),
            book("OL1W", "Dune"),
            game("9", "Dune: Awakening")
        )
        val byYear = ShareRules.rank(rows, "dune", ShareRules.read("Dune (2021) - IMDb")) { it }
        assertEquals("3", byYear.first().externalId)
        val byKind = ShareRules.rank(rows, "Dune", ShareRules.read("Dune by Frank Herbert | Goodreads")) { it }
        assertEquals(MediaType.BOOK, byKind.first().type)
    }

    @Test
    fun namesMatchDespiteAccentsAndPunctuation() {
        assertEquals(3, ShareRules.score("Pokémon Legends: Z-A", "pokemon legends z a"))
        assertEquals(3, ShareRules.score("Marvel's Cloak & Dagger", "Marvels Cloak and Dagger"))
        assertEquals(2, ShareRules.score("Dune: Part Two", "Dune"))
        assertEquals(1, ShareRules.score("Arrival", "Dune"))
    }
}
