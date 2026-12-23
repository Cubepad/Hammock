package app.hammock.data.repository

import app.cash.turbine.test
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.tmdb.TvShowDetails
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.SeasonInfo
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.TvEpisode
import app.hammock.domain.rules.EpisodeRef
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.episodes
import app.hammock.testutil.game
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import app.hammock.testutil.show
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RepositoriesTest {
    private lateinit var db: HammockDatabase
    private val clock = MutableClock()
    private val tmdb = FakeTmdb()
    private val igdb = FakeIgdb()
    private val openLibrary = FakeOpenLibrary()
    private lateinit var lists: ListRepository
    private lateinit var media: MediaRepository
    private lateinit var progress: ProgressRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, tmdb, igdb, openLibrary, lists, clock)
        progress = ProgressRepository(db, tmdb, media, clock)
    }

    @After
    fun tearDown() = db.close()

    // region Search

    @Test
    fun searchMergesSourcesAndReportsFailures() = runTest {
        tmdb.searchResult = NetworkResult.Success(listOf(movie("1"), show("2")))
        openLibrary.searchResult = NetworkResult.Success(listOf(book("OL1W")))
        igdb.searchResult = NetworkResult.RateLimited

        val results = media.search("  dune  ")

        assertEquals("sources take turns", listOf("1", "OL1W", "2"), results.items.map { it.externalId })
        assertEquals(mapOf(Source.IGDB to NetworkResult.RateLimited), results.failures)
    }

    @Test
    fun searchOnlyAsksSourcesForSelectedTypes() = runTest {
        tmdb.searchResult = NetworkResult.Success(listOf(movie("1"), show("2")))
        val results = media.search("x", setOf(MediaType.TV))
        assertEquals(listOf("2"), results.items.map { it.externalId })
        igdb.searchResult = NetworkResult.AuthError
        assertTrue("IGDB not asked for TV", media.search("y", setOf(MediaType.TV)).failures.isEmpty())
    }

    @Test
    fun searchResultsAreCachedForTheSession() = runTest {
        tmdb.searchResult = NetworkResult.Success(listOf(movie("1")))
        media.search("Dune")
        media.search("dune ")
        assertEquals(1, tmdb.searchCalls)
    }

    @Test
    fun popularKeepsOnlyTheAskedTypeAndCachesForSixHours() = runTest {
        tmdb.trendingResult = NetworkResult.Success(listOf(movie("1"), show("2"), movie("1")))
        val first = media.popular(MediaType.MOVIE)
        assertEquals(listOf("1"), (first as NetworkResult.Success).data.map { it.externalId })
        media.popular(MediaType.MOVIE)
        assertEquals(1, tmdb.trendingCalls)
        clock.advance(MediaRepository.POPULAR_TTL.plusMinutes(1))
        media.popular(MediaType.MOVIE)
        assertEquals(2, tmdb.trendingCalls)
    }

    @Test
    fun popularFailuresAreNotCached() = runTest {
        igdb.popularResult = NetworkResult.NetworkError
        assertEquals(NetworkResult.NetworkError, media.popular(MediaType.GAME))
        igdb.popularResult = NetworkResult.Success(listOf(game("7")))
        assertEquals(1, (media.popular(MediaType.GAME) as NetworkResult.Success).data.size)
    }

    @Test
    fun failedSearchesAreNotCached() = runTest {
        tmdb.searchResult = NetworkResult.NetworkError
        media.search("dune")
        tmdb.searchResult = NetworkResult.Success(listOf(movie("1")))
        assertEquals(1, media.search("dune").items.size)
        assertEquals(2, tmdb.searchCalls)
    }

    @Test
    fun blankQueryReturnsNothing() = runTest {
        assertEquals(SearchResults.Empty, media.search("   "))
        assertEquals(0, tmdb.searchCalls)
    }

    // endregion

    // region Library and lists

    @Test
    fun addCreatesDefaultListUsesDetailsAndMarksLibraryKey() = runTest {
        tmdb.details = mapOf("1" to movie("1").copy(runtimeMinutes = 155, genres = listOf("Science Fiction")))
        val id = media.addToLibrary(movie("1"))

        val item = requireNotNull(media.getItem(id))
        assertEquals(155, item.runtimeMinutes)
        assertEquals(Status.WANT, item.status)
        assertEquals(clock.instant(), item.lastRefreshedAt)

        val summaries = lists.observeSummaries().first()
        assertEquals("Want to", summaries.single().list.name)
        assertTrue(summaries.single().list.isDefault)
        assertEquals(1, summaries.single().itemCount)

        assertEquals(id, media.observeLibraryKeys().first()[MediaKey(MediaType.MOVIE, Source.TMDB, "1")])
    }

    @Test
    fun addingTwiceKeepsOneItem() = runTest {
        val a = media.addToLibrary(movie("1"))
        val b = media.addToLibrary(movie("1"))
        assertEquals(a, b)
        assertEquals(1, media.observeLibrary().first().size)
    }

    @Test
    fun aMovieAndAShowWithTheSameTmdbNumberAreTwoTitles() = runTest {
        val movieId = media.addToLibrary(movie("1399", "The Movie"))
        val showId = media.addToLibrary(show("1399", "The Show"))
        assertEquals(setOf("The Movie", "The Show"), media.observeLibrary().first().map { it.title }.toSet())
        val keys = media.observeLibraryKeys().first()
        assertEquals(movieId, keys[movie("1399").key])
        assertEquals(showId, keys[show("1399").key])
    }

    @Test
    fun addOfflineSavesSearchDataAndMarksItStale() = runTest {
        tmdb.failDetails = NetworkResult.NetworkError
        val id = media.addToLibrary(movie("1", "Offline Movie"))
        val item = requireNotNull(media.getItem(id))
        assertEquals("Offline Movie", item.title)
        assertEquals(Instant.EPOCH, item.lastRefreshedAt)
    }

    @Test
    fun bookDetailsKeepAuthorAndPagesFromSearch() = runTest {
        openLibrary.works = mapOf("OL1W" to book("OL1W", pages = null).copy(subtitle = null, overview = "About it"))
        val id = media.addToLibrary(book("OL1W", pages = 476))
        val item = requireNotNull(media.getItem(id))
        assertEquals("An Author", item.subtitle)
        assertEquals(476, item.totalUnits)
        assertEquals("About it", item.overview)
    }

    @Test
    fun addToChosenListsSkipsDefault() = runTest {
        val weekend = lists.createList("  Weekend ")
        val id = media.addToLibrary(game("7"), setOf(weekend))
        assertEquals(listOf("Weekend"), lists.observeListsForItem(id).first().map { it.name })
        assertEquals(1, lists.observeLists().first().size)
    }

    @Test
    fun setItemListsAddsAndRemoves() = runTest {
        val a = lists.createList("A")
        val b = lists.createList("B")
        val id = media.addToLibrary(movie("1"), setOf(a))
        lists.setItemLists(id, setOf(b))
        assertEquals(listOf("B"), lists.observeListsForItem(id).first().map { it.name })
    }

    @Test
    fun defaultListCannotBeDeleted() = runTest {
        val default = lists.ensureDefaultList()
        assertEquals(default, lists.ensureDefaultList())
        assertFalse(lists.deleteList(default))
        val other = lists.createList("Other")
        assertTrue(lists.deleteList(other))
    }

    @Test
    fun summaryShowsAtMostFourPosters() = runTest {
        repeat(6) { media.addToLibrary(movie("$it")) }
        val summary = lists.observeSummaries().first().single()
        assertEquals(6, summary.itemCount)
        assertEquals(4, summary.posters.size)
    }

    @Test
    fun statusChangesSetDatesAndRatingNeedsFinished() = runTest {
        val id = media.addToLibrary(movie("1"))
        assertFalse(media.setRating(id, 4))

        media.setStatus(id, Status.IN_PROGRESS)
        val started = requireNotNull(media.getItem(id)).startedAt
        assertEquals(clock.instant(), started)

        clock.advance(Duration.ofDays(2))
        media.setStatus(id, Status.FINISHED)
        assertTrue(media.setRating(id, 4))
        assertFalse(media.setRating(id, 9))
        val finished = requireNotNull(media.getItem(id))
        assertEquals(started, finished.startedAt)
        assertEquals(clock.instant(), finished.finishedAt)
        assertEquals(4, finished.rating)

        media.observeFinished().test {
            assertEquals(listOf(id), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun notesAreTrimmedAndBlankClears() = runTest {
        val id = media.addToLibrary(movie("1"))
        media.setNote(id, "  rewatch with Sam  ")
        assertEquals("rewatch with Sam", media.getItem(id)?.note)
        media.setNote(id, "   ")
        assertNull(media.getItem(id)?.note)
    }

    @Test
    fun removeAndUndoRestoresEverything() = runTest {
        val weekend = lists.createList("Weekend")
        val id = media.addToLibrary(book("OL1W"), setOf(weekend))
        progress.setPage(id, 120)

        val removed = requireNotNull(media.remove(id))
        assertNull(media.getItem(id))
        assertEquals(0, lists.observeSummaries().first().single().itemCount)

        media.restore(removed)
        assertEquals(id, media.getItem(id)?.id)
        assertEquals(120, progress.observeProgress(id).first()?.page)
        assertEquals(listOf("Weekend"), lists.observeListsForItem(id).first().map { it.name })
    }

    @Test
    fun refreshHonoursSevenDayLimitAndKeepsUserFields() = runTest {
        tmdb.details = mapOf("1" to movie("1", "Old Title"))
        val id = media.addToLibrary(movie("1"))
        media.setNote(id, "mine")
        tmdb.details = mapOf("1" to movie("1", "New Title"))

        media.refresh(id)
        assertEquals("fresh items are not refetched", "Old Title", media.getItem(id)?.title)

        clock.advance(Duration.ofDays(8))
        assertEquals(1, media.refreshStale())
        val item = requireNotNull(media.getItem(id))
        assertEquals("New Title", item.title)
        assertEquals("mine", item.note)
        assertEquals(clock.instant(), item.lastRefreshedAt)
    }

    @Test
    fun addingAsWatchedStampsItNowAndKeepsAnExistingItemAsItWas() = runTest {
        val id = media.addToLibrary(movie("1"), status = Status.FINISHED)
        val item = requireNotNull(media.getItem(id))
        assertEquals(Status.FINISHED, item.status)
        assertEquals(clock.now, item.finishedAt)
        assertEquals(clock.now, item.startedAt)

        // Adding it again (it's already saved) never changes its status.
        media.setStatus(id, Status.WANT)
        media.addToLibrary(movie("1"), status = Status.FINISHED)
        assertEquals(Status.WANT, media.getItem(id)?.status)
    }

    @Test
    fun finishDatesMoveButNeverIntoTheFutureAndStartFollowsThemBack() = runTest {
        val id = media.addToLibrary(book("OL1W"), status = Status.FINISHED)
        val earlier = clock.now.minus(Duration.ofDays(5))
        assertTrue(media.setFinishedAt(id, earlier))
        val moved = requireNotNull(media.getItem(id))
        assertEquals(earlier, moved.finishedAt)
        assertEquals(earlier, moved.startedAt)

        assertTrue(media.setFinishedAt(id, clock.now.plus(Duration.ofDays(3))))
        assertEquals(clock.now, media.getItem(id)?.finishedAt)

        media.setStatus(id, Status.IN_PROGRESS)
        assertFalse(media.setFinishedAt(id, earlier))
    }

    // endregion

    // region Progress

    private suspend fun addShow(): Long {
        tmdb.tvDetails = mapOf(
            "10" to TvShowDetails(
                metadata = show("10").copy(totalUnits = 5),
                seasons = listOf(SeasonInfo(1, 3, null), SeasonInfo(2, 2, null)),
                nextEpisodeAirDate = null,
                inProduction = false
            )
        )
        tmdb.seasons = mapOf(("10" to 1) to episodes(1, 3), ("10" to 2) to episodes(2, 2))
        return media.addToLibrary(show("10"))
    }

    @Test
    fun advancingEpisodesStartsTheShowAndCrossesSeasons() = runTest {
        val id = addShow()
        assertTrue(progress.syncShow(id) is NetworkResult.Success)
        assertEquals(5, progress.observeEpisodes(id).first().size)

        assertEquals(EpisodeRef(1, 1), progress.advanceEpisode(id))
        assertEquals(Status.IN_PROGRESS, media.getItem(id)?.status)
        progress.advanceEpisode(id)
        progress.advanceEpisode(id)
        assertEquals(EpisodeRef(2, 1), progress.advanceEpisode(id))
        val p = requireNotNull(progress.observeProgress(id).first())
        assertEquals(2 to 1, p.season to p.episode)
        assertEquals(4, progress.observeEpisodes(id).first().count { it.watched })
    }

    @Test
    fun upNextIsTheEpisodeTheStepWouldMark() = runTest {
        val id = addShow()
        // Nothing saved yet: the first episode, with no name.
        assertEquals(TvEpisode(id, 1, 1, null, null, false), progress.upNext(id))
        progress.syncShow(id)
        progress.markWatchedThrough(id, 1, 3)
        val next = requireNotNull(progress.upNext(id))
        assertEquals(EpisodeRef(2, 1), EpisodeRef(next.season, next.episode))
        assertEquals(progress.advanceEpisode(id), EpisodeRef(next.season, next.episode))
        progress.markWatchedThrough(id, 2, 2)
        assertNull(progress.upNext(id))
    }

    @Test
    fun advancingPastTheLastEpisodeReturnsNull() = runTest {
        val id = addShow()
        progress.syncShow(id)
        progress.markWatchedThrough(id, 2, 2)
        assertNull(progress.advanceEpisode(id))
    }

    @Test
    fun resyncKeepsWatchedFlags() = runTest {
        val id = addShow()
        progress.syncShow(id)
        progress.setEpisodeWatched(id, 1, 2, true)
        progress.syncSeason(id, 1)
        val watched = progress.observeEpisodes(id).first().filter { it.watched }.map { it.season to it.episode }
        assertEquals(listOf(1 to 2), watched)
        val p = progress.observeProgress(id).first()
        assertEquals(1 to 2, p?.season to p?.episode)
    }

    @Test
    fun firstSyncMarksEpisodesUpToSavedPositionWatched() = runTest {
        val id = addShow()
        // Offline: no episode list yet, so advancing guesses S1E1 then S1E2.
        progress.advanceEpisode(id)
        progress.advanceEpisode(id)
        progress.syncShow(id)
        val watched = progress.observeEpisodes(id).first().filter { it.watched }.map { it.season to it.episode }
        assertEquals(listOf(1 to 1, 1 to 2), watched)
    }

    @Test
    fun uncheckingMovesPositionBack() = runTest {
        val id = addShow()
        progress.syncShow(id)
        progress.markWatchedThrough(id, 1, 3)
        progress.setEpisodeWatched(id, 1, 3, false)
        val p = progress.observeProgress(id).first()
        assertEquals(1 to 2, p?.season to p?.episode)
    }

    @Test
    fun quickStepMovesBooksTenPagesAndGamesFivePercent() = runTest {
        val bookId = media.addToLibrary(book("OL1W", pages = 476))
        progress.setPage(bookId, 30)
        progress.quickStep(requireNotNull(media.getItem(bookId)))
        assertEquals(30 + ProgressRepository.BOOK_STEP, progress.observeProgress(bookId).first()?.page)

        val gameId = media.addToLibrary(game("7"))
        progress.quickStep(requireNotNull(media.getItem(gameId)))
        progress.quickStep(requireNotNull(media.getItem(gameId)))
        assertEquals(2 * ProgressRepository.GAME_STEP, progress.observeProgress(gameId).first()?.percent)
        assertEquals(Status.IN_PROGRESS, media.getItem(gameId)?.status)
    }

    @Test
    fun quickStepStampsABookOnItsLastPageOrAGameAtFull() = runTest {
        val bookId = media.addToLibrary(book("OL1W", pages = 476))
        progress.setPage(bookId, 476)
        assertEquals(QuickStep.Finished, progress.quickStep(requireNotNull(media.getItem(bookId))))
        assertEquals(Status.FINISHED, media.getItem(bookId)?.status)
        assertEquals(476, progress.observeProgress(bookId).first()?.page)

        val gameId = media.addToLibrary(game("7"))
        progress.setPercent(gameId, 95)
        assertEquals(QuickStep.Percent(100), progress.quickStep(requireNotNull(media.getItem(gameId))))
        assertEquals(QuickStep.Finished, progress.quickStep(requireNotNull(media.getItem(gameId))))
        assertEquals(Status.FINISHED, media.getItem(gameId)?.status)
    }

    @Test
    fun pageAndPercentAreClampedAndStartTheItem() = runTest {
        val bookId = media.addToLibrary(book("OL1W", pages = 476))
        assertEquals(476, progress.setPage(bookId, 900))
        assertEquals(Status.IN_PROGRESS, media.getItem(bookId)?.status)

        val gameId = media.addToLibrary(game("7"))
        assertEquals(100, progress.setPercent(gameId, 120))
        progress.setMilestoneNote(gameId, " Beat the second boss ")
        val p = requireNotNull(progress.observeProgress(gameId).first())
        assertEquals(100, p.percent)
        assertEquals("Beat the second boss", p.milestoneNote)
    }

    @Test
    fun zeroProgressDoesNotStartTheItem() = runTest {
        val id = media.addToLibrary(book("OL1W"))
        progress.setPage(id, 0)
        assertEquals(Status.WANT, media.getItem(id)?.status)
    }

    @Test
    fun movieWatchedToggle() = runTest {
        val id = media.addToLibrary(movie("1"))
        progress.setMovieWatched(id, true)
        assertNotNull(media.getItem(id)?.finishedAt)
        progress.setMovieWatched(id, false)
        assertEquals(Status.WANT, media.getItem(id)?.status)
        assertNull(media.getItem(id)?.finishedAt)
    }

    // endregion

    @Test
    fun turningAGamesProgressOffRemovesItsStepAndKeepsWhereItWas() = runTest {
        val id = media.addToLibrary(game("7"))
        progress.setPercent(id, 40)
        progress.setEndless(id, true)
        progress.setMilestoneNote(id, "Gold rank")
        val off = requireNotNull(progress.observeProgress(id).first())
        assertTrue(off.endless)
        assertNull(off.percent)
        assertEquals("Gold rank", off.milestoneNote)
        assertEquals(QuickStep.None, progress.quickStep(requireNotNull(media.getItem(id))))
        progress.setEndless(id, true)

        progress.setEndless(id, false)
        val on = requireNotNull(progress.observeProgress(id).first())
        assertFalse(on.endless)
        assertEquals(40, on.percent)
    }

    @Test
    fun turningProgressOffDoesNotStartAGameOrFinishAFullOne() = runTest {
        val id = media.addToLibrary(game("7"))
        progress.setEndless(id, true)
        assertEquals(Status.WANT, media.getItem(id)?.status)
        progress.setEndless(id, false)
        assertEquals(0, progress.observeProgress(id).first()?.percent)

        progress.setPercent(id, 100)
        progress.setEndless(id, true)
        assertEquals(QuickStep.None, progress.quickStep(requireNotNull(media.getItem(id))))
        assertEquals(Status.IN_PROGRESS, media.getItem(id)?.status)
    }
}
