package app.hammock.data.local

import app.cash.turbine.test
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.testutil.inMemoryDatabase
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DaoTest {
    private lateinit var db: HammockDatabase
    private val t0 = Instant.parse("2026-12-01T00:00:00Z")

    @Before
    fun setUp() {
        db = inMemoryDatabase()
    }

    @After
    fun tearDown() = db.close()

    private fun item(
        externalId: String,
        type: MediaType = MediaType.MOVIE,
        status: Status = Status.WANT
    ) = MediaItemEntity(
        type = type,
        source = Source.TMDB,
        externalId = externalId,
        title = "Item $externalId",
        subtitle = null,
        year = 2020,
        imageRef = "/p$externalId.jpg",
        overview = null,
        genres = listOf("Drama", "Comedy"),
        runtimeMinutes = 100,
        totalUnits = null,
        releaseDate = LocalDate.of(2020, 5, 1),
        status = status,
        addedAt = t0,
        lastRefreshedAt = t0
    )

    @Test
    fun insertRoundTripsConvertedFields() = runTest {
        val dao = db.mediaItemDao()
        val id = dao.insert(item("1"))
        val loaded = requireNotNull(dao.getById(id))
        assertEquals(listOf("Drama", "Comedy"), loaded.genres)
        assertEquals(LocalDate.of(2020, 5, 1), loaded.releaseDate)
        assertEquals(t0, loaded.addedAt)
        assertNull(loaded.finishedAt)
    }

    @Test
    fun sourceAndExternalIdAreUnique() = runTest {
        val dao = db.mediaItemDao()
        dao.insert(item("1"))
        assertEquals(-1L, dao.insert(item("1")))
        assertEquals(1, dao.getAll().size)
    }

    @Test
    fun statusQueriesEmitUpdates() = runTest {
        val dao = db.mediaItemDao()
        dao.observeByStatus(Status.IN_PROGRESS).test {
            assertEquals(0, awaitItem().size)
            val id = dao.insert(item("1"))
            dao.update(requireNotNull(dao.getById(id)).copy(status = Status.IN_PROGRESS))
            var latest = awaitItem()
            while (latest.isEmpty()) latest = awaitItem()
            assertEquals(listOf(id), latest.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun staleQueryFindsOldRows() = runTest {
        val dao = db.mediaItemDao()
        dao.insert(item("old").copy(lastRefreshedAt = t0.minusSeconds(10)))
        dao.insert(item("new").copy(lastRefreshedAt = t0.plusSeconds(10)))
        assertEquals(listOf("old"), dao.getStale(t0, 10).map { it.externalId })
    }

    @Test
    fun listsCountItemsAndKeepPosition() = runTest {
        val lists = db.listDao()
        val items = db.mediaItemDao()
        val listId = lists.insert(ListEntity(name = "Weekend", iconKey = "list", sortOrder = 0, createdAt = t0))
        val a = items.insert(item("a"))
        val b = items.insert(item("b"))
        lists.addItem(ListItemCrossRef(listId, a, 0, t0))
        lists.addItem(ListItemCrossRef(listId, b, 1, t0.plusSeconds(1)))
        assertEquals("duplicate add is ignored", -1L, lists.addItem(ListItemCrossRef(listId, a, 5, t0)))

        lists.observeWithCounts().test {
            assertEquals(2, awaitItem().single().itemCount)
            cancelAndIgnoreRemainingEvents()
        }
        lists.observePosters().test {
            assertEquals("newest first", listOf("Item b", "Item a"), awaitItem().map { it.title })
            cancelAndIgnoreRemainingEvents()
        }
        lists.reorder(listId, listOf(b, a))
        lists.observeItems(listId).test {
            assertEquals(listOf(b, a), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingAnItemCascades() = runTest {
        val lists = db.listDao()
        val items = db.mediaItemDao()
        val listId = lists.insert(ListEntity(name = "L", iconKey = "list", sortOrder = 0, createdAt = t0))
        val id = items.insert(item("1", type = MediaType.TV))
        lists.addItem(ListItemCrossRef(listId, id, 0, t0))
        db.progressDao().upsert(ProgressEntity(itemId = id, season = 1, episode = 2, updatedAt = t0))
        db.tvEpisodeDao().upsertAll(listOf(TvEpisodeEntity(id, 1, 1, "Pilot", null)))

        items.delete(id)

        assertTrue(lists.listIdsForItem(id).isEmpty())
        assertNull(db.progressDao().get(id))
        assertTrue(db.tvEpisodeDao().get(id).isEmpty())
        assertEquals("the list itself remains", "L", lists.getById(listId)?.name)
    }

    @Test
    fun markWatchedThroughSkipsSpecialsAndLaterEpisodes() = runTest {
        val id = db.mediaItemDao().insert(item("1", type = MediaType.TV))
        val dao = db.tvEpisodeDao()
        dao.upsertAll(
            listOf(
                TvEpisodeEntity(id, 0, 1, "Special", null),
                TvEpisodeEntity(id, 1, 1, null, null),
                TvEpisodeEntity(id, 1, 2, null, null),
                TvEpisodeEntity(id, 2, 1, null, null),
                TvEpisodeEntity(id, 2, 2, null, null)
            )
        )
        dao.markWatchedThrough(id, 2, 1)
        assertEquals(
            listOf(false, true, true, true, false),
            dao.get(id).map { it.watched }
        )
    }

    @Test
    fun listRowsCarryAddedDateAndPosition() = runTest {
        val lists = db.listDao()
        val items = db.mediaItemDao()
        val listId = lists.insert(ListEntity(name = "L", iconKey = "list", sortOrder = 0, createdAt = t0))
        val a = items.insert(item("a"))
        val b = items.insert(item("b", type = MediaType.TV))
        lists.addItem(ListItemCrossRef(listId, a, 1, t0))
        lists.addItem(ListItemCrossRef(listId, b, 0, t0.plusSeconds(60)))
        lists.observeItemRows(listId).test {
            val rows = awaitItem()
            assertEquals(listOf(b, a), rows.map { it.item.id })
            assertEquals(listOf(0, 1), rows.map { it.position })
            assertEquals(t0.plusSeconds(60), rows.first().addedToListAt)
            cancelAndIgnoreRemainingEvents()
        }
        items.observeByType(MediaType.TV).test {
            assertEquals(listOf(b), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun watchedCountsIgnoreSpecials() = runTest {
        val id = db.mediaItemDao().insert(item("1", type = MediaType.TV))
        val dao = db.tvEpisodeDao()
        dao.upsertAll(
            listOf(
                TvEpisodeEntity(id, 0, 1, "Special", null),
                TvEpisodeEntity(id, 1, 1, null, null),
                TvEpisodeEntity(id, 1, 2, null, null),
                TvEpisodeEntity(id, 1, 3, null, null)
            )
        )
        dao.markWatchedThrough(id, 1, 2)
        dao.observeWatchedCounts().test {
            val row = awaitItem().single()
            assertEquals(id, row.itemId)
            assertEquals(2, row.watched)
            assertEquals(3, row.total)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
