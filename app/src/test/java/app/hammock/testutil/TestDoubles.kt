package app.hammock.testutil

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.hammock.data.local.HammockDatabase
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.igdb.IgdbDataSource
import app.hammock.data.remote.igdb.IgdbTokenStore
import app.hammock.data.remote.igdb.StoredToken
import app.hammock.data.remote.openlibrary.OpenLibraryDataSource
import app.hammock.data.remote.tmdb.TmdbDataSource
import app.hammock.data.remote.tmdb.TvShowDetails
import app.hammock.data.repository.DefaultListNames
import app.hammock.domain.model.EpisodeMetadata
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MakerWorks
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.TitleExtras
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.sync.withLock

class MutableClock(var now: Instant = Instant.parse("2026-12-01T12:00:00Z")) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = now
    fun advance(duration: Duration) {
        now = now.plus(duration)
    }
}

class InMemoryTokenStore(var token: StoredToken? = null) : IgdbTokenStore {
    var writes = 0
    override suspend fun read() = token
    override suspend fun write(token: StoredToken?) {
        writes++
        this.token = token
    }
}

object TestListNames : DefaultListNames {
    override val wantTo = "Want to"
}

/** In-memory Room. Pass a test dispatcher to run Room's queries in the test's virtual time. */
fun inMemoryDatabase(queryContext: CoroutineContext? = null): HammockDatabase = Room.inMemoryDatabaseBuilder(
    ApplicationProvider.getApplicationContext<Context>(),
    HammockDatabase::class.java
).allowMainThreadQueries()
    .apply { if (queryContext != null) setQueryCoroutineContext(queryContext) }
    .build()

fun movie(id: String, title: String = "Movie $id") = MediaMetadata(MediaType.MOVIE, Source.TMDB, id, title, year = 2020)
fun show(id: String, title: String = "Show $id") = MediaMetadata(MediaType.TV, Source.TMDB, id, title)
fun book(id: String, title: String = "Book $id", pages: Int? = 300) =
    MediaMetadata(MediaType.BOOK, Source.OPEN_LIBRARY, id, title, subtitle = "An Author", totalUnits = pages)
fun game(id: String, title: String = "Game $id") = MediaMetadata(MediaType.GAME, Source.IGDB, id, title)

class FakeTmdb : TmdbDataSource {
    var searchResult: NetworkResult<List<MediaMetadata>> = NetworkResult.Success(emptyList())
    var details: Map<String, MediaMetadata> = emptyMap()
    var tvDetails: Map<String, TvShowDetails> = emptyMap()
    var seasons: Map<Pair<String, Int>, List<EpisodeMetadata>> = emptyMap()
    var failDetails: NetworkResult.Failure? = null
    var searchCalls = 0
    var trendingResult: NetworkResult<List<MediaMetadata>> = NetworkResult.Success(emptyList())
    var trendingCalls = 0

    override suspend fun search(query: String): NetworkResult<List<MediaMetadata>> {
        searchCalls++
        return searchResult
    }
    override suspend fun trending(tv: Boolean): NetworkResult<List<MediaMetadata>> {
        trendingCalls++
        return trendingResult
    }
    override suspend fun movie(id: String) =
        failDetails ?: details[id]?.let { NetworkResult.Success(it) } ?: NetworkResult.NotFound
    override suspend fun tv(id: String) =
        failDetails ?: tvDetails[id]?.let { NetworkResult.Success(it) } ?: NetworkResult.NotFound
    var extrasResult: NetworkResult<TitleExtras> = NetworkResult.Success(TitleExtras())
    var extrasCalls = 0
    override suspend fun extras(id: String, tv: Boolean): NetworkResult<TitleExtras> {
        extrasCalls++
        return extrasResult
    }
    var works: Map<Triple<Maker, Boolean, Int>, MakerWorks> = emptyMap()
    var worksFailure: NetworkResult.Failure? = null
    var worksCalls = 0
    override suspend fun works(maker: Maker, tv: Boolean, page: Int): NetworkResult<MakerWorks> {
        worksCalls++
        return worksFailure
            ?: NetworkResult.Success(works[Triple(maker, tv, page)] ?: MakerWorks(emptyList(), 0, page, false))
    }
    override suspend fun season(id: String, season: Int) =
        seasons[id to season]?.let { NetworkResult.Success(it) } ?: NetworkResult.NotFound
}

class FakeIgdb : IgdbDataSource {
    var searchResult: NetworkResult<List<MediaMetadata>> = NetworkResult.Success(emptyList())

    /** The platforms each search asked for. */
    val searchedOn = mutableListOf<Set<GamePlatform>>()
    override suspend fun search(query: String, platforms: Set<GamePlatform>): NetworkResult<List<MediaMetadata>> {
        searchedOn += platforms
        return searchResult
    }
    var popularResult: NetworkResult<List<MediaMetadata>> = NetworkResult.Success(emptyList())
    override suspend fun game(id: String): NetworkResult<MediaMetadata> = NetworkResult.NotFound
    override suspend fun popular() = popularResult
    var similarResult: NetworkResult<List<MediaMetadata>> = NetworkResult.Success(emptyList())
    override suspend fun similar(id: String) = similarResult
}

class FakeOpenLibrary : OpenLibraryDataSource {
    var searchResult: NetworkResult<List<MediaMetadata>> = NetworkResult.Success(emptyList())
    var works: Map<String, MediaMetadata> = emptyMap()
    override suspend fun search(query: String) = searchResult
    var trendingResult: NetworkResult<List<MediaMetadata>> = NetworkResult.Success(emptyList())
    override suspend fun trending() = trendingResult
    override suspend fun work(id: String) = works[id]?.let { NetworkResult.Success(it) } ?: NetworkResult.NotFound
}

fun episodes(season: Int, count: Int) = (1..count).map { EpisodeMetadata(season, it, "Episode $it", null) }

/** A DataStore kept in memory, so tests never wait on file I/O. */
class InMemoryDataStore<T>(initial: T) : androidx.datastore.core.DataStore<T> {
    private val state = kotlinx.coroutines.flow.MutableStateFlow(initial)
    private val lock = kotlinx.coroutines.sync.Mutex()
    override val data: kotlinx.coroutines.flow.Flow<T> = state
    override suspend fun updateData(transform: suspend (t: T) -> T): T = lock.withLock {
        transform(state.value).also { state.value = it }
    }
}
