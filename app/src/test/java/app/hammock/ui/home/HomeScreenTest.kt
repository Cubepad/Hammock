package app.hammock.ui.home

import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.model.Source
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.common.UndoableActions
import app.hammock.ui.search.FakeRecentSearches
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.theme.HammockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Compose UI test of Home with real view models, Room in memory and fake APIs. */
@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: HammockDatabase
    private lateinit var media: MediaRepository
    private lateinit var lists: ListRepository
    private lateinit var progress: ProgressRepository
    private val tmdb = FakeTmdb()

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        val clock = MutableClock()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), lists, clock)
        progress = ProgressRepository(db, tmdb, media, clock)
        tmdb.trendingResult = NetworkResult.Success(listOf(movie("9", "Heat")))
    }

    @After
    fun tearDown() = db.close()

    private val openedItems = mutableListOf<Long>()
    private val openedTitles = mutableListOf<String>()
    private val openedLists = mutableListOf<Long>()

    private fun show() {
        val handle = SavedStateHandle()
        val homeVm =
            HomeViewModel(
                handle,
                media,
                progress,
                UndoableActions(progress, AppMessenger()),
                lists,
                Dispatchers.Main
            )
        val searchVm = SearchViewModel(handle, media, lists, FakeRecentSearches(), AppMessenger(), Dispatchers.Main)
        val snackbar = SnackbarHostState()
        compose.setContent {
            HammockTheme {
                Scaffold(snackbarHost = { SnackbarHost(snackbar) }) {
                    HomeRoute(
                        snackbarHostState = snackbar,
                        scrollToTopSignal = 0,
                        onOpenItem = { openedItems += it },
                        onOpenTitle = { openedTitles += it.externalId },
                        onOpenLists = {},
                        onOpenList = { openedLists += it },
                        homeViewModel = homeVm,
                        searchViewModel = searchVm
                    )
                }
            }
        }
        // Let the sections that load on their own (lists, popular) arrive before scrolling through them.
        compose.waitForIdle()
    }

    @Test
    fun emptyHomeWelcomesAndStillShowsPopular() {
        show()
        compose.onNodeWithText("Your hammock is empty").assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.CONTENT).performScrollToNode(hasTestTag(HomeTestTags.POPULAR))
        compose.onNodeWithTag(HomeTestTags.popular(Source.TMDB, "9")).assertIsDisplayed()
    }

    @Test
    fun pickForMeLandsOnSomethingYouCanOpen() {
        runBlocking {
            media.addToLibrary(movie("1", "Zodiac"))
            media.addToLibrary(book("OL1W", "Anathem"))
        }
        show()
        compose.onNodeWithTag(HomeTestTags.CONTENT).performScrollToNode(hasTestTag(HomeTestTags.PICK))
        compose.onNodeWithTag(HomeTestTags.PICK).performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Your pick")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Open").performClick()
        val library = runBlocking { media.observeLibrary().first() }
        assertEquals(1, openedItems.size)
        assertTrue(openedItems.single() in library.map { it.id })
        // Opening a pick never changes it: it's still waiting to be started.
        assertTrue(library.none { it.status.name == "IN_PROGRESS" })
    }

    @Test
    fun aNewListStartsFromHomeAndOpens() {
        runBlocking { media.addToLibrary(movie("1", "Zodiac")) }
        show()
        compose.onNodeWithTag(HomeTestTags.CONTENT).performScrollToNode(hasContentDescription("New list"))
        compose.onNodeWithContentDescription("New list").performClick()
        compose.onNode(hasSetTextAction() and isFocused()).performTextInput("Cosy evenings")
        compose.onNodeWithText("Create").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            // Lets the save finish and hand back the new list.
            compose.waitForIdle()
            openedLists.isNotEmpty()
        }
        val made = runBlocking { lists.observeSummaries().first() }.single { it.list.name == "Cosy evenings" }
        assertEquals(listOf(made.list.id), openedLists)
    }

    @Test
    fun tappingAPopularTitleOpensItsPage() {
        show()
        compose.onNodeWithTag(HomeTestTags.CONTENT).performScrollToNode(hasTestTag(HomeTestTags.POPULAR))
        compose.onNodeWithTag(HomeTestTags.popular(Source.TMDB, "9")).performClick()
        assertEquals(listOf("9"), openedTitles)
        assertTrue(runBlocking { media.observeLibrary().first() }.isEmpty())
    }

    @Test
    fun thePopularAddButtonAddsIt() {
        show()
        compose.onNodeWithTag(HomeTestTags.CONTENT).performScrollToNode(hasTestTag(HomeTestTags.POPULAR))
        compose.onNodeWithTag(HomeTestTags.popularAdd(Source.TMDB, "9")).performClick()
        // The "Added" snackbar is the app shell's; the row saying so is enough here.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(
                hasContentDescription("In your library", substring = true) or
                    hasText("In your library", substring = true),
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(listOf("Heat"), runBlocking { media.observeLibrary().first() }.map { it.title })
    }
}
