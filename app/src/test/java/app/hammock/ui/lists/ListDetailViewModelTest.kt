package app.hammock.ui.lists

import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.ListSort
import app.hammock.domain.model.MediaType
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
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
import kotlinx.coroutines.test.runCurrent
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
class ListDetailViewModelTest {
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

    private fun TestScope.open(
        listId: Long,
        settings: ListSettingsRepository
    ): Pair<ListDetailViewModel, () -> ListDetailUiState> {
        val vm =
            ListDetailViewModel(SavedStateHandle(mapOf(ListDetailViewModel.LIST_ID_KEY to listId)), lists, settings)
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        runCurrent()
        return vm to { vm.uiState.value }
    }

    @Test
    fun filtersSortAndOrderAreSavedPerList() = runTest(dispatcher) {
        val settings = settings()
        val listId = lists.createList("Weekend")
        val a = media.addToLibrary(movie("1", "Zodiac"), setOf(listId))
        val b = media.addToLibrary(book("OL1W", "Anathem"), setOf(listId))
        val (vm, state) = open(listId, settings)
        advanceUntilIdle()
        assertEquals(2, state().totalCount)

        vm.updateSettings { it.copy(types = setOf(MediaType.BOOK)) }
        advanceUntilIdle()
        assertEquals(listOf(b), state().entries.map { it.item.id })
        assertFalse(state().settings.canReorder)

        vm.clearFilters()
        vm.setSort(ListSort.TITLE)
        advanceUntilIdle()
        assertEquals(listOf(b, a), state().entries.map { it.item.id })
        assertEquals(ListSort.TITLE, settings.observe(listId).first().sort)

        vm.setSort(ListSort.MANUAL)
        vm.saveOrder(listOf(b, a))
        advanceUntilIdle()
        assertEquals(listOf(b, a), state().entries.map { it.item.id })
        assertTrue(state().settings.canReorder)
    }

    @Test
    fun deletingTheListClosesTheScreen() = runTest(dispatcher) {
        val settings = settings()
        val listId = lists.createList("Temporary")
        val (vm, state) = open(listId, settings)
        advanceUntilIdle()
        vm.rename("Renamed")
        advanceUntilIdle()
        assertEquals("Renamed", state().list?.name)
        vm.delete()
        advanceUntilIdle()
        assertTrue(state().gone)
    }
}
