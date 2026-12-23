package app.hammock.ui.share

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ShareViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private lateinit var media: MediaRepository
    private val answers = mutableMapOf<String, List<MediaMetadata>>()
    private val asked = mutableListOf<String>()
    private var offline = false
    private val fake = FakeTmdb()
    private val tmdb = object : app.hammock.data.remote.tmdb.TmdbDataSource by fake {
        override suspend fun search(query: String): NetworkResult<List<MediaMetadata>> {
            asked += query
            return if (offline) NetworkResult.NetworkError else NetworkResult.Success(answers[query].orEmpty())
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        val lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, FakeIgdb(), FakeOpenLibrary(), lists, clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun TestScope.share(text: String?, subject: String? = null): ShareUiState {
        val vm = ShareViewModel(
            SavedStateHandle(mapOf(ShareViewModel.TEXT_KEY to text, ShareViewModel.SUBJECT_KEY to subject)),
            media
        )
        advanceUntilIdle()
        return vm.uiState.value
    }

    @Test
    fun triesTheNextTitleUntilOneMatchesByName() = runTest(dispatcher) {
        answers["Avengers: Doomsday"] = listOf(movie("1", "Avengers: Doomsday"))
        val state = share("Marvel Studios' Avengers: Doomsday | Official Trailer")
        assertEquals("Avengers: Doomsday", state.title)
        assertTrue("a sure match needs no other guesses", state.alternatives.isEmpty())
        assertEquals(listOf("Marvel Studios' Avengers: Doomsday", "Avengers: Doomsday"), asked)
    }

    @Test
    fun offersTheOtherGuessesWhenNoneIsSure() = runTest(dispatcher) {
        answers["Hades II"] = listOf(movie("1", "Something Else"))
        val state = share("Hades II - Some Unknown Blog")
        assertEquals("Hades II", state.title)
        assertTrue(state.alternatives.isNotEmpty())
        assertFalse(state.looking)
    }

    @Test
    fun anExactLinkOpensItsTitleAndASavedOneOpensTheLibrary() = runTest(dispatcher) {
        fake.details = mapOf("438631" to movie("438631", "Dune"))
        val link = "https://www.themoviedb.org/movie/438631-dune"
        val fresh = share(link).target!!
        assertEquals("Dune", fresh.metadata.title)
        assertNull(fresh.libraryId)
        val id = media.addToLibrary(movie("438631", "Dune"))
        assertEquals(id, share(link).target!!.libraryId)
        assertTrue("no search needed", asked.isEmpty())
    }

    @Test
    fun anExactLinkThatFailsFallsBackToItsWords() = runTest(dispatcher) {
        val state = share("https://www.themoviedb.org/movie/693134-dune-part-two")
        assertNull(state.target)
        assertEquals("dune part two", state.title)
    }

    @Test
    fun offlineStopsAtTheFirstTitleSoTryAgainCanFindIt() = runTest(dispatcher) {
        offline = true
        val state = share("Marvel Studios' Avengers: Doomsday")
        assertEquals("Marvel Studios' Avengers: Doomsday", state.title)
        assertEquals(1, asked.size)
    }

    @Test
    fun aShareWithNoTitleSaysSo() = runTest(dispatcher) {
        val state = share("https://youtu.be/dQw4w9WgXcQ")
        assertFalse(state.looking)
        assertNull(state.title)
        assertTrue(asked.isEmpty())
    }
}
