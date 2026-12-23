package app.hammock.ui.search

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.game
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private val tmdb = FakeTmdb()
    private val igdb = FakeIgdb()
    private val openLibrary = FakeOpenLibrary()
    private lateinit var lists: ListRepository
    private lateinit var media: MediaRepository
    private lateinit var vm: SearchViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, igdb, openLibrary, lists, clock)
        vm = newVm(MediaType.MOVIE)
        tmdb.searchResult = NetworkResult.Success(listOf(movie("1", "Dune"), show("2", "Dune: Prophecy")))
        openLibrary.searchResult = NetworkResult.Success(listOf(book("OL1W", "Dune")))
        igdb.searchResult = NetworkResult.Success(listOf(game("9", "Dune: Awakening")))
    }

    private val messenger = AppMessenger()

    private fun newVm(type: MediaType) = SearchViewModel(
        SavedStateHandle(mapOf(SearchViewModel.TYPE_KEY to type.name)),
        media,
        lists,
        FakeRecentSearches(),
        messenger,
        dispatcher
    )

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun type(text: String) {
        vm.query.setTextAndPlaceCursorAtEnd(text)
        Snapshot.sendApplyNotifications()
    }

    /** Collects uiState so it stays hot, and returns a reader for the latest value. */
    private fun TestScope.collect(): () -> SearchUiState {
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        runCurrent()
        return { vm.uiState.value }
    }

    @Test
    fun shortQueriesStayIdle() = runTest(dispatcher) {
        val state = collect()
        type("d")
        advanceUntilIdle()
        assertEquals(SearchPhase.Idle, state().phase)
        assertEquals(0, tmdb.searchCalls)
    }

    @Test
    fun yourOwnTitlesShowBeforeTheSearchRuns() = runTest(dispatcher) {
        val id = media.addToLibrary(movie("1", "Dune"))
        val state = collect()
        type("dun")
        advanceTimeBy(50)
        runCurrent()
        assertEquals(listOf(id), state().mine.map { it.item.id })
        assertEquals(SearchPhase.Loading, state().phase)
        assertEquals("nothing asked of TMDB yet", 0, tmdb.searchCalls)
        advanceUntilIdle()
        assertTrue("not listed twice", state().rows.none { it.metadata.externalId == "1" })
    }

    @Test
    fun yourOwnTitlesShowOffline() = runTest(dispatcher) {
        media.addToLibrary(movie("1", "Dune"))
        tmdb.searchResult = NetworkResult.NetworkError
        val state = collect()
        type("dune")
        advanceUntilIdle()
        assertEquals(SearchPhase.Offline, state().phase)
        assertEquals("Dune", state().mine.single().item.title)
        type("")
        advanceUntilIdle()
        assertEquals(SearchPhase.Idle, state().phase)
        assertTrue(state().mine.isEmpty())
    }

    @Test
    fun aResultYouAddStaysWhereItIs() = runTest(dispatcher) {
        val state = collect()
        type("dune")
        advanceUntilIdle()
        vm.add(state().rows.first())
        advanceUntilIdle()
        assertTrue(state().rows.first().inLibrary)
        assertTrue(state().mine.isEmpty())
    }

    @Test
    fun typingIsDebouncedTo300ms() = runTest(dispatcher) {
        val state = collect()
        type("du")
        runCurrent()
        advanceTimeBy(100)
        type("dun")
        runCurrent()
        advanceTimeBy(100)
        type("dune")
        runCurrent()
        advanceTimeBy(SearchViewModel.DEBOUNCE_MS - 1)
        runCurrent()
        assertEquals("still waiting", 0, tmdb.searchCalls)
        advanceTimeBy(2)
        advanceUntilIdle()
        assertEquals(1, tmdb.searchCalls)
        assertEquals(SearchPhase.Results, state().phase)
    }

    @Test
    fun movieShelfShowsOnlyMovies() = runTest(dispatcher) {
        val state = collect()
        type("dune")
        advanceUntilIdle()
        assertEquals(listOf("Dune"), state().rows.map { it.metadata.title })
        assertTrue(state().rows.all { it.metadata.type == MediaType.MOVIE })
    }

    @Test
    fun gameShelfOnlyAsksIgdb() = runTest(dispatcher) {
        vm = newVm(MediaType.GAME)
        val state = collect()
        type("dune")
        advanceUntilIdle()
        assertEquals(listOf(MediaType.GAME), state().rows.map { it.metadata.type })
        assertEquals("TMDB is not called for games", 0, tmdb.searchCalls)
    }

    @Test
    fun pickingAConsoleNarrowsGames() = runTest(dispatcher) {
        vm = newVm(MediaType.GAME)
        igdb.searchResult = NetworkResult.Success(
            listOf(
                game("1", "Both").copy(platforms = setOf(GamePlatform.PC, GamePlatform.PS5)),
                game("2", "Switch only").copy(platforms = setOf(GamePlatform.SWITCH))
            )
        )
        val state = collect()
        type("dune")
        advanceUntilIdle()
        assertEquals(2, state().rows.size)

        vm.togglePlatform(GamePlatform.PS5)
        advanceUntilIdle()
        assertEquals("asks IGDB again, for PS5 alone", listOf(emptySet(), setOf(GamePlatform.PS5)), igdb.searchedOn)
        assertEquals(listOf("Both"), state().rows.map { it.metadata.title })

        vm.togglePlatform(GamePlatform.SWITCH)
        advanceUntilIdle()
        assertEquals("either will do", 2, state().rows.size)

        vm.togglePlatform(GamePlatform.PS5)
        vm.togglePlatform(GamePlatform.SWITCH)
        advanceUntilIdle()
        assertEquals(2, state().rows.size)
        assertEquals("the first answer is remembered", 3, igdb.searchedOn.size)
    }

    @Test
    fun addMarksRowInLibraryAndAnnounces() = runTest(dispatcher) {
        val state = collect()
        type("dune")
        advanceUntilIdle()
        val events = mutableListOf<AppMessage>()
        backgroundScope.launch(dispatcher) { messenger.flow.collect { events += it } }

        vm.add(state().rows.first())
        advanceUntilIdle()

        val updated = state().rows.first()
        assertTrue(updated.inLibrary)
        assertFalse(updated.adding)
        assertEquals(1, media.observeLibrary().first().size)
        // The snackbar's Undo takes the add back.
        (events.single() as AppMessage.Done).undo()
        assertEquals(0, media.observeLibrary().first().size)
    }

    @Test
    fun failureShowsANotice() = runTest(dispatcher) {
        igdb.searchResult = NetworkResult.AuthError
        vm = newVm(MediaType.GAME)
        val state = collect()
        type("dune")
        advanceUntilIdle()
        assertEquals(listOf(SourceNotice(Source.IGDB, NoticeKind.NOT_SET_UP)), state().notices)
    }

    @Test
    fun offlineShowsOfflineStateAndRetryRecovers() = runTest(dispatcher) {
        tmdb.searchResult = NetworkResult.NetworkError
        val state = collect()
        type("dune")
        advanceUntilIdle()
        assertEquals(SearchPhase.Offline, state().phase)

        tmdb.searchResult = NetworkResult.Success(listOf(movie("1")))
        vm.retry()
        advanceUntilIdle()
        assertEquals(SearchPhase.Results, state().phase)
    }

    @Test
    fun noMatches() = runTest(dispatcher) {
        tmdb.searchResult = NetworkResult.Success(listOf(show("2", "Only a show")))
        val state = collect()
        type("qwxz")
        advanceUntilIdle()
        assertEquals(SearchPhase.NoMatches, state().phase)
    }

    @Test
    fun listPickerAddsToChosenListsOnly() = runTest(dispatcher) {
        val state = collect()
        type("dune")
        advanceUntilIdle()
        val row = state().rows.first()

        vm.openListPicker(row)
        advanceUntilIdle()
        val picker = requireNotNull(state().listPicker)
        assertEquals(listOf("Want to"), picker.choices.filter { it.checked }.map { it.name })

        vm.toggleList(picker.choices.single().id)
        advanceUntilIdle()
        assertFalse("nothing chosen yet", requireNotNull(state().listPicker).canSave)
        vm.createList("Cosy evenings")
        advanceUntilIdle()
        vm.saveListPicker()
        advanceUntilIdle()

        assertNull(state().listPicker)
        val itemId = requireNotNull(state().rows.first().libraryId)
        assertEquals(listOf("Cosy evenings"), lists.observeListsForItem(itemId).first().map { it.name })
    }
}
