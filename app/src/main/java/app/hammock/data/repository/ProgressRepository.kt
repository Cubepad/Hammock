package app.hammock.data.repository

import androidx.room.withTransaction
import app.hammock.data.local.HammockDatabase
import app.hammock.data.local.ProgressEntity
import app.hammock.data.local.TvEpisodeEntity
import app.hammock.data.local.isEndless
import app.hammock.data.local.toDomain
import app.hammock.data.local.withEndless
import app.hammock.data.remote.NetworkResult
import app.hammock.data.remote.map
import app.hammock.data.remote.tmdb.TmdbDataSource
import app.hammock.data.remote.tmdb.TvShowDetails
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Progress
import app.hammock.domain.model.Status
import app.hammock.domain.model.TvEpisode
import app.hammock.domain.rules.EpisodeRef
import app.hammock.domain.rules.ProgressRules
import app.hammock.domain.rules.ReturnedShow
import app.hammock.domain.rules.ReturningRules
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** What a one-tap step did, so the snackbar can say it. */
sealed interface QuickStep {
    data class Episode(val ref: EpisodeRef) : QuickStep

    data class Page(val page: Int) : QuickStep

    data class Percent(val percent: Int) : QuickStep

    /** There was nothing left to step through, so it was marked finished. */
    data object Finished : QuickStep

    data object None : QuickStep
}

/** See [ProgressRepository.snapshot]. */
data class ProgressSnapshot(
    val itemId: Long,
    val status: Status,
    val startedAt: Instant?,
    val finishedAt: Instant?,
    val progress: ProgressEntity?,
    val episodes: List<TvEpisodeEntity>
)

/**
 * Progress per media type: TV by season and episode, books by page, games by percent and a
 * milestone note, movies as watched (Finished) or not. Any progress moves a "Want to" item
 * to In progress.
 */
@Singleton
class ProgressRepository @Inject constructor(
    private val db: HammockDatabase,
    private val tmdb: TmdbDataSource,
    private val media: MediaRepository,
    private val clock: Clock
) {
    private val itemDao = db.mediaItemDao()
    private val progressDao = db.progressDao()
    private val episodeDao = db.tvEpisodeDao()

    fun observeProgress(itemId: Long): Flow<Progress?> = progressDao.observe(itemId).map { it?.toDomain() }

    fun observeAllProgress(): Flow<Map<Long, Progress>> =
        progressDao.observeAll().map { rows -> rows.associate { it.itemId to it.toDomain() } }

    /** Watched and total regular episodes per show id. */
    fun observeEpisodeCounts(): Flow<Map<Long, Pair<Int, Int>>> =
        episodeDao.observeWatchedCounts().map { rows -> rows.associate { it.itemId to (it.watched to it.total) } }

    fun observeEpisodes(itemId: Long): Flow<List<TvEpisode>> =
        episodeDao.observe(itemId).map { it.map(TvEpisodeEntity::toDomain) }

    /** Episodes of every show airing on or after [from], soonest first. */
    fun observeAiringFrom(from: LocalDate): Flow<List<TvEpisode>> =
        episodeDao.observeAiringFrom(from).map { it.map(TvEpisodeEntity::toDomain) }

    // region Returning shows

    /** Shows you finished that have come back since, with what's new. */
    fun observeReturned(): Flow<Map<Long, ReturnedShow>> = combine(
        itemDao.observeByStatus(Status.FINISHED),
        episodeDao.observeUnwatchedOfFinished()
    ) { finished, episodes ->
        val today = LocalDate.now(clock)
        val byShow = episodes.map(TvEpisodeEntity::toDomain).groupBy { it.itemId }
        finished.mapNotNull { show ->
            val on = show.finishedAt?.atZone(clock.zone)?.toLocalDate() ?: return@mapNotNull null
            byShow[show.id]?.let { ReturningRules.returned(it, on, today) }?.let { show.id to it }
        }.toMap()
    }.distinctUntilChanged()

    /**
     * Looks for new episodes of the shows you're watching or have finished, each at most once a day
     * and the longest unchecked first. Stops at the first sign that the connection is down.
     */
    suspend fun checkForNewEpisodes() {
        val before = clock.instant().minus(CHECK_INTERVAL)
        val due = itemDao.getAll()
            .filter { it.type == MediaType.TV && (it.status == Status.FINISHED || it.status == Status.IN_PROGRESS) }
            .filter { it.lastRefreshedAt.isBefore(before) }
            .sortedBy { it.lastRefreshedAt }
            .take(MAX_CHECKS)
        for (show in due) {
            when (val result = media.refreshShow(show.id)) {
                is NetworkResult.Success -> syncNewEpisodes(show.id, result.data)
                NetworkResult.NetworkError, NetworkResult.RateLimited, NetworkResult.AuthError -> return
                NetworkResult.NotFound -> Unit
            }
        }
    }

    /** Fetches the seasons that are new or have grown since a show's episodes were last saved. */
    suspend fun syncNewEpisodes(itemId: Long, details: TvShowDetails) {
        val item = itemDao.getById(itemId) ?: return
        val saved = episodeDao.get(itemId).filter { it.season > 0 }
        val listed = details.seasons.associate { it.season to it.episodeCount }
        if (saved.isNotEmpty()) {
            ReturningRules.seasonsToFetch(saved.groupingBy { it.season }.eachCount(), listed, details.lastAired)
                .forEach { syncSeason(itemId, it) }
            return
        }
        // Finished without its episodes ever being opened. They only matter once there's a new one,
        // and then everything up to the day it was finished counts as watched.
        val finished = item.finishedAt?.atZone(clock.zone)?.toLocalDate() ?: return
        if (details.lastAired?.airDate?.isAfter(finished) != true) return
        if (listed.keys.any { syncSeason(itemId, it) is NetworkResult.Failure }) return
        val seen = episodeDao.get(itemId)
            .filter { e -> e.season > 0 && e.airDate?.isAfter(finished) == false }
            .maxWithOrNull(compareBy({ it.season }, { it.episode })) ?: return
        markWatchedThrough(itemId, seen.season, seen.episode)
    }

    /**
     * Picks a finished show back up at its first new episode: that one and everything before it are
     * watched, and the show is on the go again.
     */
    private suspend fun resume(itemId: Long, show: ReturnedShow): EpisodeRef = db.withTransaction {
        markWatchedThrough(itemId, show.first.season, show.first.episode)
        media.setStatus(itemId, Status.IN_PROGRESS)
        EpisodeRef(show.first.season, show.first.episode)
    }

    // endregion

    // region TV

    /** Fetches every season's episodes for a show, keeping watched flags. */
    suspend fun syncShow(itemId: Long): NetworkResult<Unit> {
        val item = itemDao.getById(itemId) ?: return NetworkResult.NotFound
        if (item.type != MediaType.TV) return NetworkResult.NotFound
        val details = when (val r = tmdb.tv(item.externalId)) {
            is NetworkResult.Success -> r.data
            is NetworkResult.Failure -> return r
        }
        for (season in details.seasons) {
            val result = syncSeason(itemId, season.season)
            if (result is NetworkResult.Failure) return result
        }
        return NetworkResult.Success(Unit)
    }

    /**
     * The stills of one season's episodes, by episode number, fetched from TMDB when the episode
     * list is asked to show them. Kept in memory by the caller only; nothing is saved.
     */
    suspend fun seasonStills(itemId: Long, season: Int): NetworkResult<Map<Int, String>> {
        val item = itemDao.getById(itemId) ?: return NetworkResult.NotFound
        return tmdb.season(item.externalId, season).map { episodes ->
            episodes.mapNotNull { e -> e.stillPath?.let { e.episode to it } }.toMap()
        }
    }

    /** Fetches one season from TMDB and merges it into the episode table, keeping watched flags. */
    suspend fun syncSeason(itemId: Long, season: Int): NetworkResult<Unit> {
        val item = itemDao.getById(itemId) ?: return NetworkResult.NotFound
        val episodes = when (val r = tmdb.season(item.externalId, season)) {
            is NetworkResult.Success -> r.data
            is NetworkResult.Failure -> return r
        }
        db.withTransaction {
            val existing = episodeDao.getSeason(itemId, season)
                .associate { EpisodeRef(it.season, it.episode) to it.watched }
            val last = progressDao.get(itemId)?.lastEpisode()
            episodeDao.upsertAll(
                episodes.map {
                    val ref = EpisodeRef(it.season, it.episode)
                    TvEpisodeEntity(
                        itemId = itemId,
                        season = it.season,
                        episode = it.episode,
                        title = it.title,
                        airDate = it.airDate,
                        // Known episodes keep their flag; new ones up to the saved position count as watched.
                        watched = existing[ref] ?: (last != null && ref <= last)
                    )
                }
            )
        }
        return NetworkResult.Success(Unit)
    }

    /**
     * Marks the next episode watched and moves the position to it. Returns the episode, or null
     * when every known episode is already watched.
     */
    suspend fun advanceEpisode(itemId: Long): EpisodeRef? = db.withTransaction {
        val episodes = episodeDao.get(itemId)
        val current = progressDao.get(itemId)?.lastEpisode()
        val next = ProgressRules.nextEpisode(episodes.map { EpisodeRef(it.season, it.episode) }, current)
            ?: return@withTransaction null
        episodeDao.setWatched(itemId, next.season, next.episode, true)
        saveProgress(itemId) { it.copy(season = next.season, episode = next.episode) }
        next
    }

    /**
     * The episode [advanceEpisode] would mark next, or null when every known one is watched. It has
     * no title or date when the show's episodes haven't been saved yet.
     */
    suspend fun upNext(itemId: Long): TvEpisode? {
        val episodes = episodeDao.get(itemId)
        val current = progressDao.get(itemId)?.lastEpisode()
        val next = ProgressRules.nextEpisode(episodes.map { EpisodeRef(it.season, it.episode) }, current) ?: return null
        return episodes.firstOrNull { it.season == next.season && it.episode == next.episode }?.toDomain()
            ?: TvEpisode(itemId, next.season, next.episode, title = null, airDate = null, watched = false)
    }

    /** Toggles one episode; the position becomes the latest watched episode. */
    suspend fun setEpisodeWatched(itemId: Long, season: Int, episode: Int, watched: Boolean) {
        db.withTransaction {
            episodeDao.setWatched(itemId, season, episode, watched)
            updatePositionFromEpisodes(itemId)
        }
    }

    /** Ticks every episode of [season] on, or all of them off. */
    suspend fun setSeasonWatched(itemId: Long, season: Int, watched: Boolean) {
        db.withTransaction {
            episodeDao.setSeasonWatched(itemId, season, watched)
            updatePositionFromEpisodes(itemId)
        }
    }

    /** Marks every episode up to and including this one watched. */
    suspend fun markWatchedThrough(itemId: Long, season: Int, episode: Int) {
        db.withTransaction {
            episodeDao.markWatchedThrough(itemId, season, episode)
            updatePositionFromEpisodes(itemId)
        }
    }

    private suspend fun updatePositionFromEpisodes(itemId: Long) {
        val last = ProgressRules.lastWatched(
            episodeDao.get(itemId).filter { it.watched }.map { EpisodeRef(it.season, it.episode) }
        )
        saveProgress(itemId, start = last != null) { it.copy(season = last?.season, episode = last?.episode) }
    }

    // endregion

    // region Books, games, movies

    /** Sets the current page, clamped to the book's page count. Returns the saved page. */
    suspend fun setPage(itemId: Long, page: Int): Int = db.withTransaction {
        val total = itemDao.getById(itemId)?.totalUnits
        val clamped = ProgressRules.clampPage(page, total)
        saveProgress(itemId, start = clamped > 0) { it.copy(page = clamped) }
        clamped
    }

    /** Moves the page by [delta] from what is saved now, so quick repeated taps all count. */
    suspend fun stepPage(itemId: Long, delta: Int): Int = db.withTransaction {
        val current = progressDao.get(itemId)?.page ?: 0
        setPage(itemId, current + delta)
    }

    suspend fun setPercent(itemId: Long, percent: Int): Int = db.withTransaction {
        val clamped = ProgressRules.clampPercent(percent)
        saveProgress(itemId, start = clamped > 0) { it.copy(percent = clamped) }
        clamped
    }

    /** Moves the percent by [delta] from what is saved now, so quick repeated taps all count. */
    suspend fun stepPercent(itemId: Long, delta: Int): Int = db.withTransaction {
        val current = progressDao.get(itemId)?.percent ?: 0
        setPercent(itemId, current + delta)
    }

    /** Turns a game's percent off, for games that never end, or back on where it was. */
    suspend fun setEndless(itemId: Long, endless: Boolean) {
        db.withTransaction { saveProgress(itemId, start = false) { it.withEndless(endless) } }
    }

    suspend fun setMilestoneNote(itemId: Long, note: String?) {
        db.withTransaction {
            saveProgress(itemId, start = false) { it.copy(milestoneNote = note?.trim()?.takeIf(String::isNotEmpty)) }
        }
    }

    /**
     * The one-tap step on Continue cards: the next episode, [BOOK_STEP] pages or [GAME_STEP]
     * percent. Movies and games with progress turned off have no step.
     */
    suspend fun quickStep(item: MediaItem): QuickStep {
        observeReturned().first()[item.id]?.let { return QuickStep.Episode(resume(item.id, it)) }
        if (isComplete(item)) {
            media.setStatus(item.id, Status.FINISHED)
            return QuickStep.Finished
        }
        return step(item)
    }

    /** All known episodes watched, the last page reached, or the game at 100%. */
    private suspend fun isComplete(item: MediaItem): Boolean = when (item.type) {
        MediaType.TV -> episodeDao.observeWatchedCounts().first()
            .firstOrNull { it.itemId == item.id }
            ?.let { it.total > 0 && it.watched >= it.total } == true

        MediaType.BOOK -> item.totalUnits?.let { total ->
            total > 0 && (progressDao.get(item.id)?.page ?: 0) >= total
        } ==
            true

        MediaType.GAME -> (progressDao.get(item.id)?.percent ?: 0) >= MAX_PERCENT

        MediaType.MOVIE -> false
    }

    private suspend fun step(item: MediaItem): QuickStep = when (item.type) {
        MediaType.TV -> advanceEpisode(item.id)?.let { QuickStep.Episode(it) } ?: QuickStep.None

        MediaType.BOOK -> QuickStep.Page(stepPage(item.id, BOOK_STEP))

        MediaType.GAME -> if (progressDao.get(item.id)?.isEndless == true) {
            QuickStep.None
        } else {
            QuickStep.Percent(stepPercent(item.id, GAME_STEP))
        }

        MediaType.MOVIE -> QuickStep.None
    }

    // region Undo

    /** Everything a progress or status change can touch on one item, taken just before it. */
    suspend fun snapshot(itemId: Long): ProgressSnapshot? {
        // Plain reads, not a transaction: the change that follows runs its own transaction.
        val item = itemDao.getById(itemId) ?: return null
        return ProgressSnapshot(
            itemId,
            item.status,
            item.startedAt,
            item.finishedAt,
            progressDao.get(itemId),
            episodeDao.get(itemId)
        )
    }

    /**
     * Puts an item back as [snapshot] found it: status and its dates, progress and episode ticks.
     * Rating and note are left alone, since they're edited separately.
     */
    suspend fun restore(snapshot: ProgressSnapshot) {
        db.withTransaction {
            val item = itemDao.getById(snapshot.itemId) ?: return@withTransaction
            itemDao.update(
                item.copy(status = snapshot.status, startedAt = snapshot.startedAt, finishedAt = snapshot.finishedAt)
            )
            snapshot.progress?.let { progressDao.upsert(it) } ?: progressDao.delete(snapshot.itemId)
            if (snapshot.episodes.isNotEmpty()) episodeDao.upsertAll(snapshot.episodes)
        }
    }

    // endregion

    /** Movies: watched means Finished; unwatching returns the movie to Want to. */
    suspend fun setMovieWatched(itemId: Long, watched: Boolean) =
        media.setStatus(itemId, if (watched) Status.FINISHED else Status.WANT)

    // endregion

    private suspend fun saveProgress(
        itemId: Long,
        start: Boolean = true,
        change: (ProgressEntity) -> ProgressEntity
    ) {
        val item = itemDao.getById(itemId) ?: return
        val now = clock.instant()
        val current = progressDao.get(itemId) ?: ProgressEntity(itemId = itemId, updatedAt = now)
        progressDao.upsert(change(current).copy(updatedAt = now))
        if (start && item.status == Status.WANT) media.setStatus(itemId, Status.IN_PROGRESS)
    }

    private fun ProgressEntity.lastEpisode(): EpisodeRef? {
        val s = season ?: return null
        val e = episode ?: return null
        return EpisodeRef(s, e)
    }

    companion object {
        /** Pages a book's quick step moves on. */
        const val BOOK_STEP = 10

        /** Percent a game's quick step moves on. */
        const val GAME_STEP = 5

        private const val MAX_PERCENT = 100

        private val CHECK_INTERVAL = Duration.ofDays(1)

        /** Shows looked up in one go; the rest take their turn next time. */
        private const val MAX_CHECKS = 15
    }
}
