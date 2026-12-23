package app.hammock.ui.shelf

import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.common.UndoableActions
import app.hammock.ui.search.FakeRecentSearches
import app.hammock.ui.search.SearchTestTags
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.theme.HammockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Compose UI test of a shelf and its search, with real view models, Room in memory and fake APIs. */
@RunWith(RobolectricTestRunner::class)
class ShelfScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: HammockDatabase
    private lateinit var media: MediaRepository
    private val tmdb = FakeTmdb()
    private val openLibrary = FakeOpenLibrary()
    private lateinit var searchVm: SearchViewModel

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        val clock = MutableClock()
        val lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, FakeIgdb(), openLibrary, lists, clock)
        val progress = ProgressRepository(db, tmdb, media, clock)
        tmdb.searchResult = NetworkResult.Success(listOf(movie("1", "Dune: Part Two")))
        openLibrary.searchResult = NetworkResult.Success(listOf(book("OL1W", "Dune")))
        val handle = SavedStateHandle(mapOf(SearchViewModel.TYPE_KEY to MediaType.MOVIE.name))
        val shelfVm =
            ShelfViewModel(
                handle,
                media,
                progress,
                UndoableActions(progress, AppMessenger()),
                SettingsRepository(InMemoryDataStore(emptyPreferences())),
                Dispatchers.Main
            )
        searchVm = SearchViewModel(handle, media, lists, FakeRecentSearches(), AppMessenger(), Dispatchers.Main)
        val snackbar = SnackbarHostState()
        compose.setContent {
            HammockTheme {
                Scaffold(snackbarHost = { SnackbarHost(snackbar) }) {
                    ShelfRoute(
                        snackbarHostState = snackbar,
                        scrollToTopSignal = 0,
                        onOpenItem = {},
                        onOpenLists = {},
                        shelfViewModel = shelfVm,
                        searchViewModel = searchVm
                    )
                }
            }
        }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun emptyShelfInvitesASearch() {
        // The shelf loads first; under a busy test run that can take a moment.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("No movies yet")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("No movies yet").assertIsDisplayed()
    }

    @Test
    fun typingAndTappingAddSavesTheMovieOnly() {
        compose.onNodeWithTag(SearchTestTags.FIELD).performTextInput("dune")
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(
                hasContentDescription("Add Dune: Part Two to Want to")
            ).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(
            "books are not searched from the movie shelf",
            0,
            compose.onAllNodes(hasText("Dune")).fetchSemanticsNodes().size
        )

        compose.onNodeWithContentDescription("Add Dune: Part Two to Want to").performClick()

        // The "Added" snackbar is the app shell's; the row saying so is enough here.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(
                hasContentDescription("In your library", substring = true) or
                    hasText("In your library", substring = true),
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()
        }
        // Let the add finish (it announces itself after saving) before the database closes.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.waitForIdle()
            searchVm.addingKeys.value.isEmpty()
        }
        val saved = runBlocking { media.observeLibrary().first() }
        assertEquals(listOf("Dune: Part Two"), saved.map { it.title })
        assertEquals(Source.TMDB, saved.single().source)
    }
}
