package app.hammock.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** Library key: just enough to mark search results that are already saved. */
data class LibraryKeyRow(val id: Long, val type: MediaType, val source: Source, val externalId: String)

@Dao
interface MediaItemDao {
    /** Returns the new row id, or -1 if an item with the same type, source and externalId exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: MediaItemEntity): Long

    @Update
    suspend fun update(item: MediaItemEntity)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM media_items WHERE id = :id")
    suspend fun getById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE id = :id")
    fun observeById(id: Long): Flow<MediaItemEntity?>

    @Query("SELECT * FROM media_items WHERE type = :type AND source = :source AND externalId = :externalId")
    suspend fun getByKey(type: MediaType, source: Source, externalId: String): MediaItemEntity?

    @Query("SELECT * FROM media_items ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items")
    suspend fun getAll(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE type = :type ORDER BY addedAt DESC")
    fun observeByType(type: MediaType): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE status = :status ORDER BY addedAt DESC")
    fun observeByStatus(status: Status): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE status = 'FINISHED' ORDER BY finishedAt DESC")
    fun observeFinished(): Flow<List<MediaItemEntity>>

    @Query("SELECT id, type, source, externalId FROM media_items")
    fun observeLibraryKeys(): Flow<List<LibraryKeyRow>>

    @Query("SELECT * FROM media_items WHERE lastRefreshedAt < :before ORDER BY lastRefreshedAt LIMIT :limit")
    suspend fun getStale(before: Instant, limit: Int): List<MediaItemEntity>
}
