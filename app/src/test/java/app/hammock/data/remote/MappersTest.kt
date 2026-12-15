package app.hammock.data.remote

import app.hammock.data.remote.igdb.IgdbGameDto
import app.hammock.data.remote.igdb.IgdbQueries
import app.hammock.data.remote.igdb.toMetadata
import app.hammock.data.remote.openlibrary.OpenLibrarySearchDto
import app.hammock.data.remote.openlibrary.OpenLibraryWorkDto
import app.hammock.data.remote.openlibrary.toMetadata
import app.hammock.data.remote.tmdb.TmdbMovieDto
import app.hammock.data.remote.tmdb.TmdbMultiResultDto
import app.hammock.data.remote.tmdb.TmdbPageDto
import app.hammock.data.remote.tmdb.TmdbSeasonDto
import app.hammock.data.remote.tmdb.TmdbTvDto
import app.hammock.data.remote.tmdb.toDetails
import app.hammock.data.remote.tmdb.toEpisodes
import app.hammock.data.remote.tmdb.toMetadata
import app.hammock.di.NetworkModule
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MappersTest {
    private val json = NetworkModule.networkJson

    @Test
    fun tmdbMultiSearchKeepsMoviesAndShowsOnly() {
        val page = json.decodeFromString<TmdbPageDto<TmdbMultiResultDto>>(Fixtures.TMDB_MULTI)
        val items = page.results.mapNotNull { it.toMetadata() }
        assertEquals(2, items.size)
        val movie = items[0]
        assertEquals(MediaType.MOVIE, movie.type)
        assertEquals(Source.TMDB, movie.source)
        assertEquals("603", movie.externalId)
        assertEquals("The Matrix", movie.title)
        assertEquals(1999, movie.year)
        assertEquals("/f89U3ADr1oiB1s9GkdPOEpXUk5H.jpg", movie.imageRef)
        val tv = items[1]
        assertEquals(MediaType.TV, tv.type)
        assertEquals("Severance", tv.title)
        assertNull("blank date becomes null", tv.year)
        assertNull(tv.imageRef)
    }

    @Test
    fun tmdbMovieDetails() {
        val movie = json.decodeFromString<TmdbMovieDto>(Fixtures.TMDB_MOVIE).toMetadata()
        assertEquals(136, movie.runtimeMinutes)
        assertEquals(listOf("Action", "Science Fiction"), movie.genres)
        assertEquals("Village Roadshow Pictures", movie.subtitle)
        assertEquals(LocalDate.of(1999, 3, 30), movie.releaseDate)
    }

    @Test
    fun tmdbTvDetailsAndSeason() {
        val details = json.decodeFromString<TmdbTvDto>(Fixtures.TMDB_TV).toDetails()
        assertEquals("Apple TV+", details.metadata.subtitle)
        assertEquals(19, details.metadata.totalUnits)
        assertEquals(50, details.metadata.runtimeMinutes)
        assertEquals("season 0 (specials) dropped", listOf(1, 2), details.seasons.map { it.season })
        assertEquals(LocalDate.of(2027, 1, 16), details.nextEpisodeAirDate)
        assertTrue(details.inProduction)

        val episodes = json.decodeFromString<TmdbSeasonDto>(Fixtures.TMDB_SEASON).toEpisodes()
        assertEquals(2, episodes.size)
        assertEquals("Good News About Hell", episodes[0].title)
        assertNull(episodes[1].airDate)
    }

    @Test
    fun igdbGame() {
        val games = json.decodeFromString<List<IgdbGameDto>>(Fixtures.IGDB_GAMES)
        val game = requireNotNull(games[0].toMetadata())
        assertEquals(MediaType.GAME, game.type)
        assertEquals("1026", game.externalId)
        assertEquals("co3p2d", game.imageRef)
        assertEquals("developer wins over publisher", "Nintendo EPD", game.subtitle)
        assertEquals(2017, game.year)
        assertEquals(LocalDate.of(2017, 3, 3), game.releaseDate)
        assertEquals(listOf("Adventure", "Role-playing (RPG)"), game.genres)
        assertNull("nameless entries dropped", games[1].toMetadata())
    }

    @Test
    fun igdbQueryEscapesUserText() {
        val q = IgdbQueries.search("zelda\"; fields *;")
        assertEquals(1, q.split("search").size - 1)
        assertFalse(q.contains("zelda\""))
        assertTrue(q.startsWith("search \"zelda"))
        assertTrue(q.endsWith("limit 20;"))
    }

    @Test
    fun openLibrarySearch() {
        val docs = json.decodeFromString<OpenLibrarySearchDto>(Fixtures.OL_SEARCH).docs
        val book = requireNotNull(docs[0].toMetadata())
        assertEquals(MediaType.BOOK, book.type)
        assertEquals("OL27448W", book.externalId)
        assertEquals("J.R.R. Tolkien", book.subtitle)
        assertEquals("9255566", book.imageRef)
        assertEquals(1193, book.totalUnits)
        val noCover = requireNotNull(docs[1].toMetadata())
        assertEquals("isbn:9780000000001", noCover.imageRef)
        assertNull(noCover.subtitle)
    }

    @Test
    fun openLibraryWorkDescriptionInBothShapes() {
        val obj = json.decodeFromString<OpenLibraryWorkDto>(Fixtures.OL_WORK_OBJECT_DESCRIPTION).toMetadata()
        assertEquals("A hobbit's long walk.", obj.overview)
        assertEquals(4, obj.genres.size)
        assertEquals(1954, obj.year)
        val str = json.decodeFromString<OpenLibraryWorkDto>(Fixtures.OL_WORK_STRING_DESCRIPTION).toMetadata()
        assertEquals("Plain description.", str.overview)
        assertNull(str.imageRef)
    }

    @Test
    fun imageUrlsAreBuiltAtDisplayTime() {
        assertEquals(
            "https://image.tmdb.org/t/p/w342/abc.jpg",
            ImageUrls.poster(Source.TMDB, "/abc.jpg", ImageUrls.Size.GRID)
        )
        assertEquals(
            "https://image.tmdb.org/t/p/w780/abc.jpg",
            ImageUrls.poster(Source.TMDB, "/abc.jpg", ImageUrls.Size.DETAIL)
        )
        assertEquals(
            "https://images.igdb.com/igdb/image/upload/t_cover_big/co3p2d.jpg",
            ImageUrls.poster(Source.IGDB, "co3p2d", ImageUrls.Size.GRID)
        )
        assertEquals(
            "https://covers.openlibrary.org/b/id/9255566-L.jpg?default=false",
            ImageUrls.poster(Source.OPEN_LIBRARY, "9255566", ImageUrls.Size.DETAIL)
        )
        assertEquals(
            "https://covers.openlibrary.org/b/isbn/9780000000001-M.jpg?default=false",
            ImageUrls.poster(Source.OPEN_LIBRARY, "isbn:9780000000001", ImageUrls.Size.GRID)
        )
        assertNull(ImageUrls.poster(Source.TMDB, null, ImageUrls.Size.GRID))
    }
}
