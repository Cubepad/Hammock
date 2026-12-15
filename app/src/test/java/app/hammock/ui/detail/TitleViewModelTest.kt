package app.hammock.ui.detail

import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaMetadata
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import app.hammock.ui.search.NoticeKind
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TitleViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private val tmdb = FakeTmdb()
    private lateinit var media: MediaRepository
    private lateinit var lists: ListRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), lists, clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(meta: MediaMetadata) = TitleViewModel(
        SavedStateHandle(
            mapOf(
                TitleViewModel.TYPE_KEY to meta.type.name,
                TitleViewModel.SOURCE_KEY to meta.source.name,
                TitleViewModel.EXTERNAL_ID_KEY to meta.externalId,
                TitleViewModel.TITLE_KEY to meta.title,
                TitleViewModel.YEAR_KEY to meta.year?.toString()
            )
        ),
        media,
        lists
    )

    private fun TestScope.collect(vm: TitleViewModel): () -> TitleUiState {
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        runCurrent()
        return { vm.uiState.value }
    }

    @Test
    fun opensWithWhatItKnowsThenFillsInTheDetails() = runTest(dispatcher) {
        tmdb.details = mapOf("9" to movie("9", "Heat").copy(overview = "A heist.", runtimeMinutes = 170))
        val vm = viewModel(movie("9", "Heat"))
        val state = collect(vm)
        assertEquals("Heat", state().metadata.title)
        advanceUntilIdle()
        assertFalse(state().loadingDetails)
        assertEquals("A heist.", state().metadata.overview)
        assertEquals(170, state().metadata.runtimeMinutes)
        assertNull(state().libraryId)
    }

    @Test
    fun savingItGivesTheLibraryIdSoThePageCanBecomeTheItemsPage() = runTest(dispatcher) {
        tmdb.details = mapOf("9" to movie("9", "Heat"))
        val vm = viewModel(movie("9", "Heat"))
        val state = collect(vm)
        advanceUntilIdle()

        vm.add()
        advanceUntilIdle()
        val id = requireNotNull(state().libraryId) { "saving should give a library id" }
        assertEquals("Heat", media.getItem(id)?.title)
        assertEquals(listOf("Heat"), lists.observeItems(lists.ensureDefaultList()).first().map { it.title })
    }

    @Test
    fun whenDetailsFailThePageSaysWhyAndKeepsWhatItKnows() = runTest(dispatcher) {
        tmdb.failDetails = NetworkResult.NetworkError
        val vm = viewModel(movie("9", "Heat"))
        val state = collect(vm)
        advanceUntilIdle()
        assertFalse(state().loadingDetails)
        assertEquals(NoticeKind.OFFLINE, state().failure)
        assertEquals("Heat", state().metadata.title)
    }
}
