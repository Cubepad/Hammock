package app.hammock.ui.detail

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.SavedStateHandle
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.Status
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.inMemoryDatabase
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.theme.HammockTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The detail screen with its real view model: changing status and moving progress on. */
// A tall screen so every card of the lazy column is composed.
@Config(qualifiers = "w411dp-h2000dp")
@RunWith(RobolectricTestRunner::class)
class ItemDetailScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: HammockDatabase
    private lateinit var media: MediaRepository
    private lateinit var progress: ProgressRepository
    private var itemId = 0L

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        val clock = MutableClock()
        val tmdb = FakeTmdb()
        val lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), lists, clock)
        progress = ProgressRepository(db, tmdb, media, clock)
        itemId = runBlocking { media.addToLibrary(book("OL1W", "The Dispossessed", pages = 387)) }
        val vm =
            ItemDetailViewModel(
                SavedStateHandle(mapOf(ItemDetailViewModel.ITEM_ID_KEY to itemId)),
                media,
                progress,
                lists,
                AppMessenger(),
                SettingsRepository(InMemoryDataStore(emptyPreferences()))
            )
        compose.setContent { HammockTheme { ItemDetailRoute(onBack = {}, viewModel = vm) } }
    }

    @After
    fun tearDown() = db.close()

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun changingStatusSavesIt() {
        waitForText("The Dispossessed")
        // The big button takes the next step: start it, then finish it.
        compose.onNodeWithText("Start reading").performClick()
        waitForText("Mark as read")
        compose.onNodeWithText("Mark as read").performClick()
        waitForText("Your rating")
        // The status button opens all four statuses.
        compose.onNodeWithContentDescription("Change status, now Read").performClick()
        compose.onNodeWithText("Want").performClick()
        waitForText("Start reading")
        assertEquals(Status.WANT, runBlocking { media.getItem(itemId)?.status })
    }

    @Test
    fun pageForwardAdvancesProgress() {
        waitForText("of 387")
        compose.onNodeWithContentDescription("One page forward").performClick()
        compose.onNodeWithContentDescription("One page forward").performClick()
        compose.waitUntil(5_000) { runBlocking { progress.observeProgressOnce(itemId) } == 2 }
        waitForText("2")
        assertEquals(2, runBlocking { progress.observeProgressOnce(itemId) })
    }

    private suspend fun ProgressRepository.observeProgressOnce(id: Long): Int? =
        observeProgress(id).first()?.page
}
