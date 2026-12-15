package app.hammock.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

/** Whole-table reads and writes for export and import. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM media_items ORDER BY id")
    suspend fun items(): List<MediaItemEntity>

    @Query("SELECT * FROM lists ORDER BY id")
    suspend fun lists(): List<ListEntity>

    @Query("SELECT * FROM list_items ORDER BY listId, position")
    suspend fun listItems(): List<ListItemCrossRef>

    @Query("SELECT * FROM progress ORDER BY itemId")
    suspend fun progress(): List<ProgressEntity>

    @Query("SELECT * FROM tv_episodes ORDER BY itemId, season, episode")
    suspend fun episodes(): List<TvEpisodeEntity>

    @Query("SELECT COUNT(*) FROM media_items")
    suspend fun itemCount(): Int

    @Query("SELECT COUNT(*) FROM lists")
    suspend fun listCount(): Int

    @Query("DELETE FROM tv_episodes")
    suspend fun clearEpisodes()

    @Query("DELETE FROM progress")
    suspend fun clearProgress()

    @Query("DELETE FROM list_items")
    suspend fun clearListItems()

    @Query("DELETE FROM lists")
    suspend fun clearLists()

    @Query("DELETE FROM media_items")
    suspend fun clearItems()

    @Insert
    suspend fun insertItems(items: List<MediaItemEntity>)

    @Insert
    suspend fun insertLists(lists: List<ListEntity>)

    @Insert
    suspend fun insertListItems(entries: List<ListItemCrossRef>)

    @Insert
    suspend fun insertProgress(progress: List<ProgressEntity>)

    @Insert
    suspend fun insertEpisodes(episodes: List<TvEpisodeEntity>)
}
