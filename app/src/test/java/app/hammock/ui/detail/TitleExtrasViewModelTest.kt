package app.hammock.ui.detail

import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.TitleExtras
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.game
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import java.time.Duration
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TitleExtrasViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private val tmdb = FakeTmdb()
    private val igdb = FakeIgdb()
    private val clock = MutableClock()
    private lateinit var media: MediaRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        media = MediaRepository(db, tmdb, igdb, FakeOpenLibrary(), ListRepository(db, TestListNames, clock), clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun forTitle(meta: MediaMetadata) = TitleExtrasViewModel(
        SavedStateHandle(
            mapOf(
                TitleViewModel.TYPE_KEY to meta.type.name,
                TitleViewModel.SOURCE_KEY to meta.source.name,
                TitleViewModel.EXTERNAL_ID_KEY to meta.externalId
            )
        ),
        media
    )

    private fun TestScope.state(vm: TitleExtrasViewModel): TitleExtrasUiState {
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        advanceUntilIdle()
        return vm.uiState.value
    }

    @Test
    fun anUnsavedTitleGetsItsScoreAndSimilarTitlesWithoutItself() = runTest(dispatcher) {
        tmdb.extrasResult = NetworkResult.Success(TitleExtras(8.3, listOf(movie("1"), movie("9"), movie("2"))))
        val state = state(forTitle(movie("9", "Heat")))
        assertEquals(8.3, requireNotNull(state.score), 0.0)
        assertEquals(listOf("1", "2"), state.similar.map { it.key.externalId })
    }

    @Test
    fun aSavedItemGetsThemTooAndOwnedTitlesAreMarked() = runTest(dispatcher) {
        tmdb.extrasResult = NetworkResult.Success(TitleExtras(7.0, listOf(movie("1"), movie("2"))))
        val id = media.addToLibrary(movie("9"))
        val vm = TitleExtrasViewModel(SavedStateHandle(mapOf(ItemDetailViewModel.ITEM_ID_KEY to id)), media)
        assertTrue(state(vm).similar.none { it.inLibrary })

        media.addToLibrary(movie("2"))
        advanceUntilIdle()
        assertNull(vm.uiState.value.similar.first().libraryId)
        assertNotNull(vm.uiState.value.similar.last().libraryId)
    }

    @Test
    fun gamesAskIgdbAndHaveNoScore() = runTest(dispatcher) {
        igdb.similarResult = NetworkResult.Success(listOf(game("4")))
        val state = state(forTitle(game("3")))
        assertNull(state.score)
        assertEquals(listOf("4"), state.similar.map { it.key.externalId })
        assertEquals(0, tmdb.extrasCalls)
    }

    @Test
    fun booksAndFailuresLeaveThePageAsItWas() = runTest(dispatcher) {
        assertEquals(TitleExtrasUiState(), state(forTitle(book("OL1W"))))
        tmdb.extrasResult = NetworkResult.NetworkError
        assertEquals(TitleExtrasUiState(), state(forTitle(movie("9"))))
    }

    @Test
    fun extrasAreFetchedOncePerTitleUntilTheyAgeAndFailuresAreRetried() = runTest(dispatcher) {
        val key = MediaKey(MediaType.MOVIE, Source.TMDB, "9")
        tmdb.extrasResult = NetworkResult.NetworkError
        media.extras(key)
        tmdb.extrasResult = NetworkResult.Success(TitleExtras(8.0))
        repeat(3) { media.extras(key) }
        assertEquals("one failure, one success", 2, tmdb.extrasCalls)
        // TMDB numbers shows separately: the same id as a show is another title.
        media.extras(key.copy(type = MediaType.TV))
        assertEquals(3, tmdb.extrasCalls)
        clock.advance(MediaRepository.POPULAR_TTL.plus(Duration.ofMinutes(1)))
        media.extras(key)
        assertEquals(4, tmdb.extrasCalls)
    }

    @Test
    fun theNextInTheSeriesMovesOnOnceItIsFinished() = runTest(dispatcher) {
        tmdb.extrasResult = NetworkResult.Success(TitleExtras(series = listOf(movie("1"), movie("2"), movie("3"))))
        val id = media.addToLibrary(movie("1"))
        val vm = TitleExtrasViewModel(SavedStateHandle(mapOf(ItemDetailViewModel.ITEM_ID_KEY to id)), media)
        assertEquals("2", state(vm).next?.key?.externalId)

        val second = media.addToLibrary(movie("2"))
        advanceUntilIdle()
        assertEquals(second, vm.uiState.value.next?.libraryId)
        media.setStatus(second, Status.FINISHED)
        advanceUntilIdle()
        assertEquals("3", vm.uiState.value.next?.key?.externalId)
    }
}
