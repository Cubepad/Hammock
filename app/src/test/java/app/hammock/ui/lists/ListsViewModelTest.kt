package app.hammock.ui.lists

import androidx.datastore.preferences.core.emptyPreferences
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.ListSort
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ListsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private lateinit var lists: ListRepository
    private lateinit var media: MediaRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, FakeTmdb(), FakeIgdb(), FakeOpenLibrary(), lists, clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun settings() = ListSettingsRepository(InMemoryDataStore(emptyPreferences()))

    private fun TestScope.open(settings: ListSettingsRepository): Pair<ListsViewModel, () -> List<String>> {
        val vm = ListsViewModel(lists, settings)
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        advanceUntilIdle()
        return vm to { vm.uiState.value.lists.map { it.list.name } }
    }

    @Test
    fun listsMoveOnePlaceAndStopAtTheEnds() = runTest(dispatcher) {
        val wantTo = lists.ensureDefaultList()
        val a = lists.createList("A")
        val b = lists.createList("B")
        val (vm, names) = open(settings())
        val default = names().first()
        assertEquals(listOf(default, "A", "B"), names())

        vm.move(b, -1)
        advanceUntilIdle()
        assertEquals(listOf(default, "B", "A"), names())
        vm.move(wantTo, 1)
        advanceUntilIdle()
        assertEquals(listOf("B", default, "A"), names())

        vm.move(b, -1)
        vm.move(a, 1)
        advanceUntilIdle()
        assertEquals("nothing moves past either end", listOf("B", default, "A"), names())
    }

    @Test
    fun deletingKeepsItsItemsAndForgetsItsSettings() = runTest(dispatcher) {
        val settings = settings()
        val listId = lists.createList("Temporary")
        media.addToLibrary(movie("1", "Zodiac"), setOf(listId))
        settings.update(listId) { it.copy(sort = ListSort.TITLE) }
        val (vm, names) = open(settings)
        vm.rename(listId, "Renamed")
        advanceUntilIdle()
        assertTrue("Renamed" in names())

        vm.delete(listId)
        advanceUntilIdle()
        assertFalse("Renamed" in names())
        assertEquals(1, media.observeLibrary().first().size)
        assertTrue(settings.observe(listId).first().sort != ListSort.TITLE)
    }

    @Test
    fun theDefaultListStays() = runTest(dispatcher) {
        val (vm, names) = open(settings())
        vm.delete(lists.ensureDefaultList())
        advanceUntilIdle()
        assertEquals(1, names().size)
    }
}
