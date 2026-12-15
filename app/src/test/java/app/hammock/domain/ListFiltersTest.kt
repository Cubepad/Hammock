package app.hammock.domain

import app.hammock.domain.model.ListEntry
import app.hammock.domain.model.ListSort
import app.hammock.domain.model.ListViewSettings
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.RuntimeLimit
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.ListFilters
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListFiltersTest {
    private fun entry(
        id: Long,
        title: String,
        type: MediaType = MediaType.MOVIE,
        status: Status = Status.WANT,
        runtime: Int? = null,
        genres: List<String> = emptyList(),
        year: Int? = null,
        rating: Int? = null,
        position: Int = id.toInt(),
        added: Long = id
    ) = ListEntry(
        MediaItem(
            id, type, Source.TMDB, "$id", title, null, year, null, null, genres, runtime, null, null,
            status, rating, null, Instant.EPOCH, null, null, Instant.EPOCH
        ),
        Instant.ofEpochSecond(added),
        position
    )

    private val entries = listOf(
        entry(1, "beta", runtime = 95, genres = listOf("Drama"), year = 2001, position = 2),
        entry(
            2,
            "Alpha",
            type = MediaType.TV,
            status = Status.IN_PROGRESS,
            runtime = 45,
            genres = listOf("drama", "Comedy"),
            year = 2020,
            position = 0
        ),
        entry(3, "Gamma", type = MediaType.BOOK, status = Status.FINISHED, year = null, rating = 5, position = 1),
        entry(4, "Delta", runtime = 170, year = 2010, status = Status.FINISHED, rating = 3, position = 3)
    )

    private fun ids(settings: ListViewSettings) = ListFilters.apply(entries, settings).map { it.item.id }

    @Test
    fun noFiltersKeepsManualOrder() = assertEquals(listOf(2L, 3L, 1L, 4L), ids(ListViewSettings()))

    @Test
    fun typeAndStatusFiltersCombine() {
        assertEquals(listOf(1L, 4L), ids(ListViewSettings(types = setOf(MediaType.MOVIE))))
        assertEquals(
            listOf(4L),
            ids(ListViewSettings(types = setOf(MediaType.MOVIE), statuses = setOf(Status.FINISHED)))
        )
    }

    @Test
    fun runtimeNeedsAKnownRuntimeUnderTheLimit() {
        assertEquals(listOf(2L), ids(ListViewSettings(runtime = RuntimeLimit.UNDER_1H)))
        assertEquals(listOf(2L, 1L), ids(ListViewSettings(runtime = RuntimeLimit.UNDER_2H)))
        assertEquals(listOf(2L, 1L, 4L), ids(ListViewSettings(runtime = RuntimeLimit.UNDER_3H)))
    }

    @Test
    fun genreMatchesIgnoringCase() = assertEquals(listOf(2L, 1L), ids(ListViewSettings(genre = "DRAMA")))

    @Test
    fun sorts() {
        assertEquals(listOf(4L, 3L, 2L, 1L), ids(ListViewSettings(sort = ListSort.DATE_ADDED)))
        assertEquals(listOf(2L, 1L, 4L, 3L), ids(ListViewSettings(sort = ListSort.TITLE)))
        assertEquals("unknown year last", listOf(2L, 4L, 1L, 3L), ids(ListViewSettings(sort = ListSort.YEAR)))
        assertEquals("unrated last", listOf(3L, 4L, 2L, 1L), ids(ListViewSettings(sort = ListSort.RATING)))
    }

    @Test
    fun reorderOnlyInManualOrderWithoutFilters() {
        assertTrue(ListViewSettings().canReorder)
        assertFalse(ListViewSettings(sort = ListSort.TITLE).canReorder)
        assertFalse(ListViewSettings(genre = "Drama").canReorder)
        assertEquals(2, ListViewSettings(types = setOf(MediaType.TV), genre = "x").filterCount)
    }

    @Test
    fun genresByFrequency() = assertEquals(listOf("Drama", "Comedy"), ListFilters.availableGenres(entries))
}
