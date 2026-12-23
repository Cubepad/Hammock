package app.hammock.ui.home

import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.domain.rules.TimeBudget
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.game
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.common.UndoableActions
import app.hammock.ui.search.NoticeKind
import java.time.Duration
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = MutableClock()
    private val tmdb = FakeTmdb()
    private val igdb = FakeIgdb()
    private lateinit var db: HammockDatabase
    private lateinit var lists: ListRepository
    private lateinit var media: MediaRepository
    private lateinit var progress: ProgressRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, igdb, FakeOpenLibrary(), lists, clock)
        progress = ProgressRepository(db, tmdb, media, clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(): Pair<HomeViewModel, () -> HomeUiState> {
        val vm =
            HomeViewModel(
                SavedStateHandle(),
                media,
                progress,
                UndoableActions(progress, AppMessenger()),
                lists,
                dispatcher
            )
        vm.useRandom(Random(7))
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        advanceUntilIdle()
        return vm to { vm.uiState.value }
    }

    /** Adds with a known runtime, one minute apart, so "older additions first" is predictable. */
    private suspend fun add(meta: app.hammock.domain.model.MediaMetadata): Long {
        clock.advance(Duration.ofMinutes(1))
        return media.addToLibrary(meta)
    }

    @Test
    fun nowHoldsEverythingInProgressAcrossTypes() = runTest(dispatcher) {
        val bookId = add(book("OL1W", "Anathem"))
        val gameId = add(game("7", "Hades"))
        add(movie("1", "Zodiac"))
        progress.setPage(bookId, 40)
        clock.advance(Duration.ofMinutes(1))
        progress.setPercent(gameId, 20)
        val (_, state) = open()
        assertEquals("latest progress first", listOf(gameId, bookId), state().now.map { it.item.id })
        assertEquals(1, state().waitingCount)
        assertEquals(3, state().libraryCount)
    }

    @Test
    fun tonightFollowsTheTimeYouHave() = runTest(dispatcher) {
        tmdb.details = mapOf(
            "1" to movie("1", "Long").copy(runtimeMinutes = 170),
            "2" to movie("2", "Short").copy(runtimeMinutes = 95)
        )
        add(movie("1", "Long"))
        add(movie("2", "Short"))
        add(book("OL1W", "Anathem"))
        val (vm, state) = open()
        assertEquals(listOf("Long", "Anathem", "Short"), state().tonight.map { it.title })

        vm.setBudget(TimeBudget.TWO_HOURS)
        advanceUntilIdle()
        assertEquals(listOf("Short", "Anathem"), state().tonight.map { it.title })
        assertEquals(TimeBudget.TWO_HOURS, state().budget)
    }

    @Test
    fun pickForMeChoosesSomethingThatFitsAndNeverRepeats() = runTest(dispatcher) {
        add(movie("1", "Zodiac"))
        add(book("OL1W", "Anathem"))
        add(game("7", "Hades"))
        val (vm, state) = open()
        assertNull(state().pick)

        vm.pickForMe()
        advanceUntilIdle()
        val first = requireNotNull(state().pick)
        assertEquals(1, first.round)
        assertTrue(first.item.id in state().pickPool.map { it.id })

        vm.pickForMe()
        advanceUntilIdle()
        val second = requireNotNull(state().pick)
        assertEquals(2, second.round)
        assertNotEquals("never the same pick twice in a row", first.item.id, second.item.id)
        // Picking only suggests: nothing changes status until the user opens it and starts it.
        assertTrue(state().now.isEmpty())
    }

    @Test
    fun aPickIsRevealedOnceUntilTheNextPress() = runTest(dispatcher) {
        add(movie("1", "Zodiac"))
        add(book("OL1W", "Anathem"))
        val (vm, state) = open()
        vm.pickForMe()
        advanceUntilIdle()
        assertEquals(false, requireNotNull(state().pick).revealed)

        vm.pickRevealed(1)
        advanceUntilIdle()
        assertEquals("coming back to Home doesn't replay it", true, requireNotNull(state().pick).revealed)

        vm.pickForMe()
        advanceUntilIdle()
        assertEquals("a new press does", false, requireNotNull(state().pick).revealed)
        vm.pickRevealed(1)
        advanceUntilIdle()
        assertEquals("an old reveal doesn't count for it", false, requireNotNull(state().pick).revealed)
    }

    @Test
    fun nothingToPickWithoutWantToItems() = runTest(dispatcher) {
        val (vm, state) = open()
        assertTrue(state().isEmpty)
        vm.pickForMe()
        advanceUntilIdle()
        assertNull(state().pick)
        assertEquals(false, state().canPick)
    }

    @Test
    fun popularMarksWhatYouHaveAndSwitchesType() = runTest(dispatcher) {
        tmdb.trendingResult = NetworkResult.Success(listOf(movie("1", "Zodiac"), movie("2", "Heat")))
        igdb.popularResult = NetworkResult.Success(listOf(game("7", "Hades")))
        val id = add(movie("1", "Zodiac"))
        val (vm, state) = open()
        val rows = (state().popular as PopularState.Loaded).rows
        assertEquals(listOf("Zodiac", "Heat"), rows.map { it.metadata.title })
        assertEquals(listOf(id, null), rows.map { it.libraryId })

        vm.showPopular(MediaType.GAME)
        advanceUntilIdle()
        assertEquals(MediaType.GAME, state().popularType)
        assertEquals(listOf("Hades"), (state().popular as PopularState.Loaded).rows.map { it.metadata.title })
    }

    @Test
    fun popularOfflineIsACalmNoticeAndRetryFetchesAgain() = runTest(dispatcher) {
        tmdb.trendingResult = NetworkResult.NetworkError
        val (vm, state) = open()
        assertEquals(PopularState.Failed(NoticeKind.OFFLINE), state().popular)

        tmdb.trendingResult = NetworkResult.Success(listOf(movie("2", "Heat")))
        vm.retryPopular()
        advanceUntilIdle()
        assertEquals(1, (state().popular as PopularState.Loaded).rows.size)
        assertEquals(2, tmdb.trendingCalls)
    }

    @Test
    fun quickStepAdvancesProgressFromHome() = runTest(dispatcher) {
        val bookId = add(book("OL1W", "Anathem"))
        progress.setPage(bookId, 30)
        val (vm, state) = open()
        vm.quickStep(state().now.single().item)
        advanceUntilIdle()
        assertEquals(30 + ProgressRepository.BOOK_STEP, state().now.single().summary?.page)
    }
}
