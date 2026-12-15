package app.hammock.ui.detail

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.tmdb.TvShowDetails
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.SeasonInfo
import app.hammock.domain.model.Status
import app.hammock.domain.rules.EpisodeRef
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.episodes
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.show
import app.hammock.ui.common.AppMessage
import app.hammock.ui.common.AppMessenger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ItemDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private val tmdb = FakeTmdb()
    private lateinit var media: MediaRepository
    private lateinit var progress: ProgressRepository
    private lateinit var lists: ListRepository
    private val messenger = AppMessenger()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), lists, clock)
        progress = ProgressRepository(db, tmdb, media, clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(itemId: Long) =
        ItemDetailViewModel(
            SavedStateHandle(mapOf(ItemDetailViewModel.ITEM_ID_KEY to itemId)),
            media,
            progress,
            lists,
            messenger,
            SettingsRepository(InMemoryDataStore(emptyPreferences()))
        )

    private fun TestScope.collect(vm: ItemDetailViewModel): () -> ItemDetailUiState {
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        runCurrent()
        return { vm.uiState.value }
    }

    private fun setUpShow() {
        tmdb.tvDetails = mapOf(
            "10" to TvShowDetails(show("10"), listOf(SeasonInfo(1, 3, null), SeasonInfo(2, 2, null)), null, false)
        )
        tmdb.seasons = mapOf(("10" to 1) to episodes(1, 3), ("10" to 2) to episodes(2, 2))
    }

    @Test
    fun showWithoutEpisodesSyncsOnOpenThenAdvances() = runTest(dispatcher) {
        setUpShow()
        val id = media.addToLibrary(show("10"))
        val vm = viewModel(id)
        val state = collect(vm)
        advanceUntilIdle()
        assertEquals(listOf(1, 2), state().seasons.keys.toList())
        assertEquals(EpisodeRef(1, 1), state().nextEpisode)

        vm.advanceEpisode()
        advanceUntilIdle()
        assertEquals(1, state().watchedEpisodes)
        assertEquals(EpisodeRef(1, 2), state().nextEpisode)
        assertEquals(Status.IN_PROGRESS, state().item?.status)

        vm.markWatchedThrough(2, 1)
        advanceUntilIdle()
        assertEquals(EpisodeRef(2, 2), state().nextEpisode)
    }

    @Test
    fun episodeSyncFailureIsShown() = runTest(dispatcher) {
        val id = media.addToLibrary(show("99"))
        val vm = viewModel(id)
        val state = collect(vm)
        advanceUntilIdle()
        assertEquals(EpisodeSync.FAILED, state().episodeSync)
    }

    @Test
    fun noteSavesShortlyAfterTypingStops() = runTest(dispatcher) {
        val id = media.addToLibrary(book("OL1W"))
        val vm = viewModel(id)
        collect(vm)
        advanceUntilIdle()
        vm.note.setTextAndPlaceCursorAtEnd("Lent to Sam")
        Snapshot.sendApplyNotifications()
        runCurrent()
        advanceTimeBy(ItemDetailViewModel.NOTE_DEBOUNCE_MS - 1)
        runCurrent()
        assertNull(media.getItem(id)?.note)
        advanceTimeBy(2)
        advanceUntilIdle()
        assertEquals("Lent to Sam", media.getItem(id)?.note)
    }

    @Test
    fun bookPagesAndRatingToggle() = runTest(dispatcher) {
        val id = media.addToLibrary(book("OL1W", pages = 300))
        val vm = viewModel(id)
        val state = collect(vm)
        advanceUntilIdle()
        vm.setPage(120)
        advanceUntilIdle()
        assertEquals(120, state().progress?.page)

        vm.setStatus(Status.FINISHED)
        advanceUntilIdle()
        vm.rate(4)
        advanceUntilIdle()
        assertEquals(4, state().item?.rating)
        vm.rate(4)
        advanceUntilIdle()
        assertNull("tapping the same star clears it", state().item?.rating)
    }

    @Test
    fun removePostsUndoableMessageAndCloses() = runTest(dispatcher) {
        val id = media.addToLibrary(book("OL1W"))
        val vm = viewModel(id)
        collect(vm)
        val messages = mutableListOf<AppMessage>()
        val events = mutableListOf<DetailEvent>()
        backgroundScope.launch(dispatcher) { messenger.flow.collect { messages += it } }
        backgroundScope.launch(dispatcher) { vm.eventFlow.collect { events += it } }
        advanceUntilIdle()

        vm.remove()
        advanceUntilIdle()
        assertEquals(listOf<DetailEvent>(DetailEvent.Removed), events)
        val removed = messages.single() as AppMessage.Removed
        assertTrue(media.observeLibrary().first().isEmpty())

        media.restore(removed.removed)
        assertEquals(1, media.observeLibrary().first().size)
    }
}
