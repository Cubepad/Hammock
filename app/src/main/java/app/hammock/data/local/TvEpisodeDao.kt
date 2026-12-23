package app.hammock.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

data class WatchedCountRow(val itemId: Long, val watched: Int, val total: Int)

@Dao
interface TvEpisodeDao {
    @Upsert
    suspend fun upsertAll(episodes: List<TvEpisodeEntity>)

    @Query("SELECT * FROM tv_episodes WHERE itemId = :itemId ORDER BY season, episode")
    fun observe(itemId: Long): Flow<List<TvEpisodeEntity>>

    @Query("SELECT * FROM tv_episodes WHERE itemId = :itemId ORDER BY season, episode")
    suspend fun get(itemId: Long): List<TvEpisodeEntity>

    /** Watched and total regular episodes per show, for progress bars. */
    @Query(
        """
        SELECT itemId, SUM(watched) AS watched, COUNT(*) AS total FROM tv_episodes
        WHERE season > 0 GROUP BY itemId
        """
    )
    fun observeWatchedCounts(): Flow<List<WatchedCountRow>>

    /** Regular episodes of finished shows that have a date and aren't ticked off, to spot new ones. */
    @Query(
        """
        SELECT * FROM tv_episodes WHERE season > 0 AND watched = 0 AND airDate IS NOT NULL
        AND itemId IN (SELECT id FROM media_items WHERE status = 'FINISHED')
        """
    )
    fun observeUnwatchedOfFinished(): Flow<List<TvEpisodeEntity>>

    /** Regular episodes airing on or after [from], soonest first, for the release calendar. */
    @Query("SELECT * FROM tv_episodes WHERE season > 0 AND airDate >= :from ORDER BY airDate, season, episode")
    fun observeAiringFrom(from: LocalDate): Flow<List<TvEpisodeEntity>>

    @Query("SELECT * FROM tv_episodes WHERE itemId = :itemId AND season = :season ORDER BY episode")
    suspend fun getSeason(itemId: Long, season: Int): List<TvEpisodeEntity>

    @Query(
        "UPDATE tv_episodes SET watched = :watched WHERE itemId = :itemId AND season = :season AND episode = :episode"
    )
    suspend fun setWatched(itemId: Long, season: Int, episode: Int, watched: Boolean)

    /** Marks everything up to and including season [season] episode [episode] as watched. */
    @Query(
        """
        UPDATE tv_episodes SET watched = 1 WHERE itemId = :itemId
        AND (season < :season OR (season = :season AND episode <= :episode)) AND season > 0
        """
    )
    suspend fun markWatchedThrough(itemId: Long, season: Int, episode: Int)

    /** Ticks a whole season of regular episodes on or off. */
    @Query("UPDATE tv_episodes SET watched = :watched WHERE itemId = :itemId AND season = :season")
    suspend fun setSeasonWatched(itemId: Long, season: Int, watched: Boolean)
}
