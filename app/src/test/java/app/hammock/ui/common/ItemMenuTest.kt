package app.hammock.ui.common

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.model.ListEntry
import app.hammock.domain.model.ListSort
import app.hammock.domain.model.ListViewSettings
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.inMemoryDatabase
import app.hammock.ui.components.ItemActions
import app.hammock.ui.components.KeepsakeTile
import app.hammock.ui.components.LocalItemActions
import app.hammock.ui.components.statusMoves
import app.hammock.ui.lists.ListDetailScreen
import app.hammock.ui.lists.ListDetailUiState
import app.hammock.ui.theme.HammockTheme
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a held poster's menu does to the library, and that each change can be taken back. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ItemMenuViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private lateinit var lists: ListRepository
    private lateinit var media: MediaRepository
    private lateinit var vm: ItemMenuViewModel
    private val messenger = AppMessenger()
    private val messages = mutableListOf<AppMessage>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, FakeTmdb(), FakeIgdb(), FakeOpenLibrary(), lists, clock)
        val progress = ProgressRepository(db, FakeTmdb(), media, clock)
        vm = ItemMenuViewModel(media, UndoableActions(progress, messenger), ItemListPicker(lists, messenger), messenger)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun finishingCanBeUndone() = runTest(dispatcher) {
        backgroundScope.launch(dispatcher) { messenger.flow.collect { messages += it } }
        val id = media.addToLibrary(book("OL1W", "Anathem"))
        vm.setStatus(media.getItem(id)!!, Status.FINISHED)
        advanceUntilIdle()
        runCurrent()
        assertEquals(Status.FINISHED, media.getItem(id)?.status)
        assertNotNull(media.getItem(id)?.finishedAt)

        (messages.single() as AppMessage.Done).undo()
        assertEquals(Status.WANT, media.getItem(id)?.status)
        assertNull(media.getItem(id)?.finishedAt)
    }

    @Test
    fun removingCanBeUndone() = runTest(dispatcher) {
        backgroundScope.launch(dispatcher) { messenger.flow.collect { messages += it } }
        val id = media.addToLibrary(book("OL1W", "Anathem"))
        vm.remove(media.getItem(id)!!)
        advanceUntilIdle()
        runCurrent()
        assertNull(media.getItem(id))
        media.restore((messages.single() as AppMessage.Removed).removed)
        assertEquals("Anathem", media.getItem(id)?.title)
    }

    @Test
    fun listsCanBeChanged() = runTest(dispatcher) {
        val id = media.addToLibrary(book("OL1W", "Anathem"))
        val cosy = lists.createList("Cosy")
        vm.openLists(media.getItem(id)!!)
        advanceUntilIdle()
        assertEquals("Anathem", vm.listPicker.value?.title)
        vm.toggleList(cosy)
        vm.saveLists()
        advanceUntilIdle()
        assertNull(vm.listPicker.value)
        assertEquals(setOf(lists.getDefaultList().id, cosy), lists.listIdsForItem(id))
    }

    @Test
    fun movesFitTheTitle() {
        assertEquals(listOf(Status.FINISHED), statusMoves(MediaType.MOVIE, Status.WANT))
        assertEquals(listOf(Status.IN_PROGRESS, Status.FINISHED), statusMoves(MediaType.BOOK, Status.WANT))
        MediaType.entries.forEach { type ->
            Status.entries.forEach { assertFalse(it in statusMoves(type, it)) }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
class ItemMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private val item = MediaItem(
        id = 1, type = MediaType.GAME, source = app.hammock.domain.model.Source.IGDB, externalId = "1",
        title = "Hades", subtitle = null, year = 2020, imageRef = null, overview = null, genres = emptyList(),
        runtimeMinutes = null, totalUnits = null, releaseDate = null, status = Status.WANT, rating = null, note = null,
        addedAt = java.time.Instant.EPOCH, startedAt = null, finishedAt = null,
        lastRefreshedAt = java.time.Instant.EPOCH
    )

    @Test
    fun holdingAPosterOpensItsMenu() {
        var changed: Status? = null
        var opened = false
        compose.setContent {
            HammockTheme {
                CompositionLocalProvider(LocalItemActions provides ItemActions({ _, s -> changed = s }, {}, {})) {
                    KeepsakeTile(item, onClick = { opened = true })
                }
            }
        }
        compose.onNodeWithContentDescription("Hades, Game").performTouchInput { longClick() }
        compose.onNodeWithText("Save to lists").assertIsDisplayed()
        compose.onNodeWithText("Start playing").performClick()
        compose.runOnIdle {
            assertEquals(Status.IN_PROGRESS, changed)
            assertFalse("holding isn't a tap", opened)
        }
        compose.onNodeWithText("Save to lists").assertDoesNotExist()
    }

    @Test
    fun holdingInAListsOwnOrderOpensTheMenuNotTheTitle() {
        var opened = false
        compose.setContent {
            HammockTheme {
                CompositionLocalProvider(LocalItemActions provides ItemActions({ _, _ -> }, {}, {})) {
                    ListDetailScreen(
                        state = ListDetailUiState(
                            loading = false,
                            list = MediaList(1, "Cosy", "list", 0, false, java.time.Instant.EPOCH),
                            entries = listOf(ListEntry(item, java.time.Instant.EPOCH, 0)),
                            totalCount = 1,
                            settings = ListViewSettings(grid = true, sort = ListSort.MANUAL)
                        ),
                        onBack = {},
                        onOpenItem = { opened = true },
                        onToggleGrid = {},
                        onSort = {},
                        onChangeSettings = {},
                        onClearFilters = {},
                        onSaveOrder = {},
                        onRename = {},
                        onDelete = {}
                    )
                }
            }
        }
        compose.onNodeWithText("Hades").performTouchInput { longClick() }
        compose.onNodeWithText("Save to lists").assertIsDisplayed()
        compose.runOnIdle { assertFalse(opened) }
    }
}
