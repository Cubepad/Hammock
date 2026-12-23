package app.hammock.data.repository

import androidx.room.withTransaction
import app.hammock.data.local.HammockDatabase
import app.hammock.data.local.ListItemCrossRef
import app.hammock.data.local.MediaItemEntity
import app.hammock.data.local.ProgressEntity
import app.hammock.data.local.TvEpisodeEntity
import app.hammock.data.local.toDomain
import app.hammock.data.local.toNewEntity
import app.hammock.data.local.withMetadata
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.igdb.IgdbDataSource
import app.hammock.data.remote.map
import app.hammock.data.remote.openlibrary.OpenLibraryDataSource
import app.hammock.data.remote.tmdb.TmdbDataSource
import app.hammock.data.remote.tmdb.TvShowDetails
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MakerWorks
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.TitleExtras
import app.hammock.domain.rules.ProgressRules
import app.hammock.domain.rules.SearchRules
import app.hammock.domain.rules.StatusDates
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Results from every source that answered, plus which sources failed and how. */
data class SearchResults(val items: List<MediaMetadata>, val failures: Map<Source, NetworkResult.Failure>) {
    companion object {
        val Empty = SearchResults(emptyList(), emptyMap())
    }
}

/** Everything removed with an item, so a snackbar can undo the removal exactly. */
data class RemovedItem(
    val item: MediaItemEntity,
    val listRefs: List<ListItemCrossRef>,
    val progress: ProgressEntity?,
    val episodes: List<TvEpisodeEntity>
)

@Singleton
class MediaRepository @Inject constructor(
    private val db: HammockDatabase,
    private val tmdb: TmdbDataSource,
    private val igdb: IgdbDataSource,
    private val openLibrary: OpenLibraryDataSource,
    private val lists: ListRepository,
    private val clock: Clock
) {
    private val itemDao = db.mediaItemDao()
    private val listDao = db.listDao()
    private val progressDao = db.progressDao()
    private val episodeDao = db.tvEpisodeDao()

    /** Session cache of successful searches, per source and normalised query. */
    private val searchCache = object : LinkedHashMap<Pair<Source, String>, List<MediaMetadata>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Source, String>, List<MediaMetadata>>) =
            size > SEARCH_CACHE_SIZE
    }

    // region Search

    /**
     * Searches the sources that serve [types] in parallel. A failing source does not hide the
     * others' results. Cancelling the caller cancels the requests.
     * [platforms] narrows the games to those on any of them; nothing else is affected.
     */
    suspend fun search(
        query: String,
        types: Set<MediaType> = MediaType.entries.toSet(),
        platforms: Set<GamePlatform> = emptySet()
    ): SearchResults {
        val normalized = query.trim().replace(Regex("\\s+"), " ")
        if (normalized.isEmpty() || types.isEmpty()) return SearchResults.Empty
        val sources = buildList {
            if (MediaType.MOVIE in types || MediaType.TV in types) add(Source.TMDB)
            if (MediaType.BOOK in types) add(Source.OPEN_LIBRARY)
            if (MediaType.GAME in types) add(Source.IGDB)
        }
        val results = coroutineScope {
            sources.map { source -> source to async { searchSource(source, normalized, platforms) } }
                .map { (source, deferred) -> source to deferred.await() }
        }
        val found = results.map { (_, r) -> (r as? NetworkResult.Success)?.data.orEmpty().filter { it.type in types } }
        // One source keeps its own order; several are mixed so the likeliest title comes first.
        val items = (found.singleOrNull() ?: SearchRules.rank(found, normalized))
            .distinctBy { it.key }
        val failures = results.mapNotNull { (source, r) -> (r as? NetworkResult.Failure)?.let { source to it } }.toMap()
        return SearchResults(items, failures)
    }

    private suspend fun searchSource(
        source: Source,
        query: String,
        platforms: Set<GamePlatform>
    ): NetworkResult<List<MediaMetadata>> {
        val filter = if (source == Source.IGDB) platforms.sorted().joinToString("") { "\n$it" } else ""
        val cacheKey = source to query.lowercase() + filter
        synchronized(searchCache) { searchCache[cacheKey] }?.let { return NetworkResult.Success(it) }
        val result = when (source) {
            Source.TMDB -> tmdb.search(query)
            Source.IGDB -> igdb.search(query, platforms)
            Source.OPEN_LIBRARY -> openLibrary.search(query)
        }
        if (result is NetworkResult.Success) synchronized(searchCache) { searchCache[cacheKey] = result.data }
        return result
    }

    fun clearSearchCache() = synchronized(searchCache) { searchCache.clear() }

    // endregion

    // region Popular

    private data class PopularEntry(val items: List<MediaMetadata>, val fetchedAt: Instant)

    private val popularCache = mutableMapOf<MediaType, PopularEntry>()

    /**
     * What's popular this week for one type: TMDB trending movies or shows, IGDB's most awaited
     * recent games, or Open Library's trending books. One call per type, kept for the session and
     * fetched again after [POPULAR_TTL].
     */
    suspend fun popular(type: MediaType): NetworkResult<List<MediaMetadata>> {
        val now = clock.instant()
        synchronized(popularCache) { popularCache[type] }
            ?.takeIf { it.fetchedAt.plus(POPULAR_TTL).isAfter(now) }
            ?.let { return NetworkResult.Success(it.items) }
        val result = when (type) {
            MediaType.MOVIE -> tmdb.trending(tv = false)
            MediaType.TV -> tmdb.trending(tv = true)
            MediaType.GAME -> igdb.popular()
            MediaType.BOOK -> openLibrary.trending()
        }.map { items -> items.filter { it.type == type }.distinctBy { it.key } }
        if (result is NetworkResult.Success) {
            synchronized(popularCache) { popularCache[type] = PopularEntry(result.data, now) }
        }
        return result
    }

    private data class ExtrasEntry(val extras: TitleExtras, val fetchedAt: Instant)

    private val extrasCache = object : LinkedHashMap<MediaKey, ExtrasEntry>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MediaKey, ExtrasEntry>) =
            size > EXTRAS_CACHE_SIZE
    }

    /**
     * The audience score, similar titles and makers for an item page: TMDB for movies and shows, IGDB for
     * games (similar titles only). Open Library has neither, so books get nothing and no call is
     * made. One call per title, kept for the session like [popular]; never saved.
     */
    suspend fun extras(key: MediaKey): NetworkResult<TitleExtras> {
        if (key.type == MediaType.BOOK) return NetworkResult.Success(TitleExtras())
        val now = clock.instant()
        synchronized(extrasCache) { extrasCache[key] }
            ?.takeIf { it.fetchedAt.plus(POPULAR_TTL).isAfter(now) }
            ?.let { return NetworkResult.Success(it.extras) }
        val result = when (key.type) {
            MediaType.GAME -> igdb.similar(key.externalId).map { TitleExtras(similar = it) }
            else -> tmdb.extras(key.externalId, tv = key.type == MediaType.TV)
        }.map { extras -> extras.copy(similar = extras.similar.filter { it.key != key }.distinctBy { it.key }) }
        if (result is NetworkResult.Success) {
            synchronized(extrasCache) { extrasCache[key] = ExtrasEntry(result.data, now) }
        }
        return result
    }

    /** One page of what a studio or network has made, of one [type] (movies or shows). */
    suspend fun works(maker: Maker, type: MediaType, page: Int): NetworkResult<MakerWorks> =
        tmdb.works(maker, tv = type == MediaType.TV, page = page)

    /** Library ids by source key, so search results can show a checkmark. */
    fun observeLibraryKeys(): Flow<Map<MediaKey, Long>> =
        itemDao.observeLibraryKeys().map { rows ->
            rows.associate { MediaKey(it.type, it.source, it.externalId) to it.id }
        }

    // endregion

    // region Library

    fun observeLibrary(): Flow<List<MediaItem>> = itemDao.observeAll().map { it.map(MediaItemEntity::toDomain) }

    fun observeByType(type: MediaType): Flow<List<MediaItem>> =
        itemDao.observeByType(type).map { it.map(MediaItemEntity::toDomain) }

    fun observeItem(id: Long): Flow<MediaItem?> = itemDao.observeById(id).map { it?.toDomain() }

    fun observeByStatus(status: Status): Flow<List<MediaItem>> =
        itemDao.observeByStatus(status).map { it.map(MediaItemEntity::toDomain) }

    fun observeFinished(): Flow<List<MediaItem>> = itemDao.observeFinished().map { it.map(MediaItemEntity::toDomain) }

    suspend fun getItem(id: Long): MediaItem? = itemDao.getById(id)?.toDomain()

    /**
     * Adds [metadata] to the library (or finds it if already there) and puts it in [listIds], or in
     * the default "Want to" list when null. Full details are fetched when the network allows; if
     * not, the search data is saved and refreshed later. A new item starts at [status]; one that's
     * already saved keeps its own. Returns the item id.
     */
    suspend fun addToLibrary(metadata: MediaMetadata, listIds: Set<Long>? = null, status: Status = Status.WANT): Long {
        val existing = itemDao.getByKey(metadata.type, metadata.source, metadata.externalId)
        val itemId = existing?.id ?: run {
            val details = fetchDetails(metadata)
            val now = clock.instant()
            val merged = (details as? NetworkResult.Success)?.data?.let { metadata.mergedWith(it) } ?: metadata
            // Without details, mark it stale so the next refresh fills it in.
            val refreshedAt = if (details is NetworkResult.Success) now else Instant.EPOCH
            val id = itemDao.insert(merged.toNewEntity(now, refreshedAt))
            if (id ==
                -1L
            ) {
                requireNotNull(itemDao.getByKey(metadata.type, metadata.source, metadata.externalId)).id
            } else {
                id
            }
        }
        val targets = listIds ?: setOf(lists.ensureDefaultList())
        targets.forEach { lists.addItemToList(it, itemId) }
        if (existing == null && status != Status.WANT) setStatus(itemId, status)
        return itemId
    }

    suspend fun setStatus(id: Long, status: Status) {
        db.withTransaction {
            val item = itemDao.getById(id) ?: return@withTransaction
            val dates = ProgressRules.transition(
                from = item.status,
                to = status,
                dates = StatusDates(item.startedAt, item.finishedAt),
                now = clock.instant()
            )
            itemDao.update(item.copy(status = status, startedAt = dates.startedAt, finishedAt = dates.finishedAt))
        }
    }

    /**
     * Moves a finished item's finish date (never into the future). The start date follows it back
     * if it would otherwise come after the finish. Returns false if the item isn't finished.
     */
    suspend fun setFinishedAt(id: Long, finishedAt: Instant): Boolean = db.withTransaction {
        val item = itemDao.getById(id) ?: return@withTransaction false
        if (item.status != Status.FINISHED) return@withTransaction false
        val at = minOf(finishedAt, clock.instant())
        val started = item.startedAt?.let { minOf(it, at) } ?: at
        itemDao.update(item.copy(finishedAt = at, startedAt = started))
        true
    }

    /** Ratings are 1-5 and only for finished items; returns false if refused. */
    suspend fun setRating(id: Long, rating: Int?): Boolean = db.withTransaction {
        val item = itemDao.getById(id) ?: return@withTransaction false
        if (!ProgressRules.isValidRating(rating)) return@withTransaction false
        if (rating != null && item.status != Status.FINISHED) return@withTransaction false
        itemDao.update(item.copy(rating = rating))
        true
    }

    suspend fun setNote(id: Long, note: String?) {
        db.withTransaction {
            val item = itemDao.getById(id) ?: return@withTransaction
            itemDao.update(item.copy(note = note?.trim()?.takeIf { it.isNotEmpty() }))
        }
    }

    /** Removes an item with its list memberships, progress and episodes; returns what undo needs. */
    suspend fun remove(id: Long): RemovedItem? = db.withTransaction {
        val item = itemDao.getById(id) ?: return@withTransaction null
        val removed = RemovedItem(item, listDao.refsForItem(id), progressDao.get(id), episodeDao.get(id))
        itemDao.delete(id)
        removed
    }

    suspend fun restore(removed: RemovedItem) {
        db.withTransaction {
            if (itemDao.insert(removed.item) == -1L) return@withTransaction
            removed.listRefs.forEach { ref -> if (listDao.getById(ref.listId) != null) listDao.addItem(ref) }
            removed.progress?.let { progressDao.upsert(it) }
            if (removed.episodes.isNotEmpty()) episodeDao.upsertAll(removed.episodes)
        }
    }

    /**
     * Full details for a title that may not be in the library yet (the page a search result or a
     * popular title opens), merged over what the caller already knows. Nothing is saved.
     */
    suspend fun details(metadata: MediaMetadata): NetworkResult<MediaMetadata> =
        fetchDetails(metadata).map { metadata.mergedWith(it) }

    // endregion

    // region Refresh

    /** Refreshes one item's metadata if it is older than seven days (or always, with [force]). */
    suspend fun refresh(id: Long, force: Boolean = false): NetworkResult<Unit> {
        val item = itemDao.getById(id) ?: return NetworkResult.NotFound
        if (!force && !isStale(item.lastRefreshedAt)) return NetworkResult.Success(Unit)
        return fetchDetails(MediaMetadata(item.type, item.source, item.externalId, item.title)).map { details ->
            db.withTransaction {
                val current = itemDao.getById(id) ?: return@withTransaction
                itemDao.update(current.withMetadata(details, clock.instant()))
            }
        }
    }

    /**
     * Fetches a show's details, saves the fresh metadata (episode counts move as seasons air) and
     * returns them, with the latest aired episode, for release alerts.
     */
    suspend fun refreshShow(id: Long): NetworkResult<TvShowDetails> {
        val item = itemDao.getById(id) ?: return NetworkResult.NotFound
        if (item.type != MediaType.TV || item.source != Source.TMDB) return NetworkResult.NotFound
        val result = tmdb.tv(item.externalId)
        if (result is NetworkResult.Success) {
            db.withTransaction {
                val current = itemDao.getById(id) ?: return@withTransaction
                itemDao.update(current.withMetadata(result.data.metadata, clock.instant()))
            }
        }
        return result
    }

    /**
     * Fetches [games] saved before their lengths were, so they can be sorted by them. One that was
     * looked up in the last day has no length to find.
     */
    suspend fun fillInLengths(games: List<MediaItem>) {
        val before = clock.instant().minus(Duration.ofDays(1))
        games.filter { it.type == MediaType.GAME && it.runtimeMinutes == null && it.lastRefreshedAt.isBefore(before) }
            .take(MAX_LENGTHS)
            .forEach { refresh(it.id, force = true) }
    }

    /** Refreshes up to [limit] stale items, oldest first. Returns how many were refreshed. */
    suspend fun refreshStale(limit: Int = 20): Int {
        val stale = itemDao.getStale(clock.instant().minus(REFRESH_INTERVAL), limit)
        return stale.count { refresh(it.id, force = true) is NetworkResult.Success }
    }

    private fun isStale(lastRefreshedAt: Instant) = lastRefreshedAt.isBefore(clock.instant().minus(REFRESH_INTERVAL))

    private suspend fun fetchDetails(metadata: MediaMetadata): NetworkResult<MediaMetadata> = when (metadata.source) {
        Source.TMDB -> when (metadata.type) {
            MediaType.TV -> tmdb.tv(metadata.externalId).map { it.metadata }
            else -> tmdb.movie(metadata.externalId)
        }

        Source.IGDB -> igdb.game(metadata.externalId)

        Source.OPEN_LIBRARY -> openLibrary.work(metadata.externalId)
    }

    // endregion

    companion object {
        /** Stored metadata is refreshed at most this often. */
        val REFRESH_INTERVAL: Duration = Duration.ofDays(7)

        /** Lengths looked up in one go. */
        const val MAX_LENGTHS = 20

        /** Popular lists are fetched again after this long. */
        val POPULAR_TTL: Duration = Duration.ofHours(6)
        private const val SEARCH_CACHE_SIZE = 100
        private const val EXTRAS_CACHE_SIZE = 50
    }
}

/** Details win where they have a value; search data fills the gaps (Open Library works lack authors). */
internal fun MediaMetadata.mergedWith(details: MediaMetadata) = copy(
    title = details.title.ifBlank { title },
    subtitle = details.subtitle ?: subtitle,
    year = details.year ?: year,
    imageRef = details.imageRef ?: imageRef,
    overview = details.overview ?: overview,
    genres = details.genres.ifEmpty { genres },
    runtimeMinutes = details.runtimeMinutes ?: runtimeMinutes,
    totalUnits = details.totalUnits ?: totalUnits,
    releaseDate = details.releaseDate ?: releaseDate,
    score = details.score ?: score
)
