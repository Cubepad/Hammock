package app.hammock.ui.history

import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private lateinit var media: MediaRepository
    private val clock = MutableClock()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, FakeTmdb(), FakeIgdb(), FakeOpenLibrary(), lists, clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun finishingSomethingPutsItInHistoryAndStepsBetweenYears() = runTest(dispatcher) {
        val vm = HistoryViewModel(SavedStateHandle(), media, clock)
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        runCurrent()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isEmpty)

        // One book finished last year, one movie this year, one movie only wanted.
        val anathem = media.addToLibrary(book("OL1W", "Anathem"))
        clock.now = clock.now.minus(Duration.ofDays(365))
        media.setStatus(anathem, Status.FINISHED)
        clock.now = clock.now.plus(Duration.ofDays(365))
        val heat = media.addToLibrary(movie("9", "Heat"))
        media.setStatus(heat, Status.FINISHED)
        media.addToLibrary(movie("1", "Zodiac"))
        advanceUntilIdle()

        val history = requireNotNull(vm.uiState.value.history)
        assertEquals(2026, history.year)
        assertEquals(listOf("Heat"), history.months.flatMap { month -> month.entries.map { it.item.title } })
        assertEquals(1, history.summary.byType[MediaType.MOVIE])

        vm.selectYear(2025)
        advanceUntilIdle()
        val earlier = requireNotNull(vm.uiState.value.history)
        assertEquals(2025, earlier.year)
        assertEquals(listOf("Anathem"), earlier.months.flatMap { month -> month.entries.map { it.item.title } })
    }
}
