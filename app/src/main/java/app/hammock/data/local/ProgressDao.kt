package app.hammock.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Upsert
    suspend fun upsert(progress: ProgressEntity)

    @Query("SELECT * FROM progress WHERE itemId = :itemId")
    suspend fun get(itemId: Long): ProgressEntity?

    @Query("SELECT * FROM progress WHERE itemId = :itemId")
    fun observe(itemId: Long): Flow<ProgressEntity?>

    @Query("DELETE FROM progress WHERE itemId = :itemId")
    suspend fun delete(itemId: Long)

    @Query("SELECT * FROM progress")
    fun observeAll(): Flow<List<ProgressEntity>>
}
