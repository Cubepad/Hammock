package app.hammock.ui.studio

import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MakerKind
import app.hammock.domain.model.MakerWorks
import app.hammock.domain.model.MediaType
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import app.hammock.testutil.show
import app.hammock.ui.search.NoticeKind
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StudioViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private val tmdb = FakeTmdb()
    private lateinit var media: MediaRepository
    private val marvel = Maker(420, "Marvel Studios", MakerKind.STUDIO)
    private val disney = Maker(2739, "Disney+", MakerKind.NETWORK)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        media =
            MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), ListRepository(db, TestListNames, clock), clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(maker: Maker, from: MediaType): StudioViewModel {
        val vm = StudioViewModel(
            SavedStateHandle(
                mapOf(
                    StudioViewModel.ID_KEY to maker.id,
                    StudioViewModel.NAME_KEY to maker.name,
                    StudioViewModel.KIND_KEY to maker.kind.name,
                    StudioViewModel.TYPE_KEY to from.name
                )
            ),
            media
        )
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        advanceUntilIdle()
        return vm
    }

    @Test
    fun aStudioOpensOnTheKindItCameFromAndMarksWhatYouHave() = runTest(dispatcher) {
        tmdb.works = mapOf(
            Triple(marvel, false, 1) to MakerWorks(listOf(movie("1")), 1, 1, false),
            Triple(marvel, true, 1) to MakerWorks(listOf(show("1"), show("2")), 2, 1, false)
        )
        media.addToLibrary(show("1"))
        val state = open(marvel, MediaType.TV).uiState.value
        assertFalse(state.opening)
        assertEquals(MediaType.TV, state.selected)
        assertEquals(listOf(MediaType.MOVIE, MediaType.TV), state.types)
        assertEquals(listOf(true, false), state.shown.rows.map { it.inLibrary })
        // The movie with the saved show's number isn't marked.
        assertFalse(state.works.getValue(MediaType.MOVIE).rows.single().inLibrary)
    }

    @Test
    fun aNetworkOnlyAsksForShows() = runTest(dispatcher) {
        tmdb.works = mapOf(Triple(disney, true, 1) to MakerWorks(listOf(show("2")), 1, 1, false))
        val state = open(disney, MediaType.TV).uiState.value
        assertEquals(listOf(MediaType.TV), state.types)
        assertEquals(1, tmdb.worksCalls)
    }

    @Test
    fun laterPagesJoinOnceEachAndStopAtTheEnd() = runTest(dispatcher) {
        tmdb.works = mapOf(
            Triple(disney, true, 1) to MakerWorks(listOf(show("1"), show("2")), 3, 1, true),
            Triple(disney, true, 2) to MakerWorks(listOf(show("2"), show("3")), 3, 2, false)
        )
        val vm = open(disney, MediaType.TV)
        repeat(2) { vm.loadMore(MediaType.TV) }
        advanceUntilIdle()
        assertEquals(listOf("1", "2", "3"), vm.uiState.value.shown.rows.map { it.key.externalId })
        vm.loadMore(MediaType.TV)
        advanceUntilIdle()
        assertEquals(2, tmdb.worksCalls)
    }

    @Test
    fun aFailureKeepsWhatLoadedAndCanBeTriedAgain() = runTest(dispatcher) {
        tmdb.works = mapOf(
            Triple(disney, true, 1) to MakerWorks(listOf(show("1")), 2, 1, true),
            Triple(disney, true, 2) to MakerWorks(listOf(show("2")), 2, 2, false)
        )
        val vm = open(disney, MediaType.TV)
        tmdb.worksFailure = NetworkResult.NetworkError
        vm.loadMore(MediaType.TV)
        advanceUntilIdle()
        assertEquals(NoticeKind.OFFLINE, vm.uiState.value.shown.failure)
        assertEquals(1, vm.uiState.value.shown.rows.size)
        tmdb.worksFailure = null
        vm.loadMore(MediaType.TV)
        advanceUntilIdle()
        assertNull(vm.uiState.value.shown.failure)
        assertEquals(2, vm.uiState.value.shown.rows.size)
    }

    @Test
    fun openingOfflineLeavesTheLoadingStateWithAReason() = runTest(dispatcher) {
        tmdb.worksFailure = NetworkResult.NetworkError
        val state = open(marvel, MediaType.MOVIE).uiState.value
        assertFalse(state.opening)
        assertTrue(state.shown.rows.isEmpty())
        assertEquals(NoticeKind.OFFLINE, state.shown.failure)
    }
}
