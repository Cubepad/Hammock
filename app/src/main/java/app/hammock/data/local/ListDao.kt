package app.hammock.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.hammock.domain.model.MediaType
import kotlinx.coroutines.flow.Flow

data class ListWithCountRow(
    val id: Long,
    val name: String,
    val iconKey: String,
    val sortOrder: Int,
    val isDefault: Boolean,
    val createdAt: java.time.Instant,
    val itemCount: Int
)

/** An item with when it joined this list and its manual position. */
data class ListItemRow(
    @androidx.room.Embedded val item: MediaItemEntity,
    val addedToListAt: java.time.Instant,
    val position: Int
)

data class ListPosterRow(
    val listId: Long,
    val type: MediaType,
    val imageRef: String?,
    val title: String,
    val source: app.hammock.domain.model.Source
)

@Dao
interface ListDao {
    @Insert
    suspend fun insert(list: ListEntity): Long

    @Update
    suspend fun update(list: ListEntity)

    @Query("DELETE FROM lists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM lists WHERE id = :id")
    suspend fun getById(id: Long): ListEntity?

    @Query("SELECT * FROM lists WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): ListEntity?

    @Query("SELECT * FROM lists ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<ListEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM lists")
    suspend fun maxSortOrder(): Int

    @Query(
        """
        SELECT l.id, l.name, l.iconKey, l.sortOrder, l.isDefault, l.createdAt, COUNT(li.itemId) AS itemCount
        FROM lists l LEFT JOIN list_items li ON li.listId = l.id
        GROUP BY l.id ORDER BY l.sortOrder, l.id
        """
    )
    fun observeWithCounts(): Flow<List<ListWithCountRow>>

    /** Posters for every list, newest first; the repository keeps the first four per list. */
    @Query(
        """
        SELECT li.listId, m.type, m.imageRef, m.title, m.source FROM list_items li
        JOIN media_items m ON m.id = li.itemId
        ORDER BY li.listId, li.addedAt DESC
        """
    )
    fun observePosters(): Flow<List<ListPosterRow>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItem(ref: ListItemCrossRef): Long

    @Query("DELETE FROM list_items WHERE listId = :listId AND itemId = :itemId")
    suspend fun removeItem(listId: Long, itemId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM list_items WHERE listId = :listId")
    suspend fun maxPosition(listId: Long): Int

    @Query(
        """
        SELECT m.* FROM media_items m JOIN list_items li ON li.itemId = m.id
        WHERE li.listId = :listId ORDER BY li.position
        """
    )
    fun observeItems(listId: Long): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT m.*, li.addedAt AS addedToListAt, li.position AS position FROM media_items m
        JOIN list_items li ON li.itemId = m.id
        WHERE li.listId = :listId ORDER BY li.position
        """
    )
    fun observeItemRows(listId: Long): Flow<List<ListItemRow>>

    @Query("SELECT * FROM lists WHERE id = :id")
    fun observeById(id: Long): Flow<ListEntity?>

    @Query(
        "SELECT l.* FROM lists l JOIN list_items li ON li.listId = l.id WHERE li.itemId = :itemId ORDER BY l.sortOrder"
    )
    fun observeListsForItem(itemId: Long): Flow<List<ListEntity>>

    @Query("SELECT listId FROM list_items WHERE itemId = :itemId")
    suspend fun listIdsForItem(itemId: Long): List<Long>

    @Query("SELECT * FROM list_items WHERE itemId = :itemId")
    suspend fun refsForItem(itemId: Long): List<ListItemCrossRef>

    @Query("UPDATE list_items SET position = :position WHERE listId = :listId AND itemId = :itemId")
    suspend fun setPosition(listId: Long, itemId: Long, position: Int)

    /** Rewrites positions so [orderedItemIds] appear in that order. */
    @Transaction
    suspend fun reorder(listId: Long, orderedItemIds: List<Long>) {
        orderedItemIds.forEachIndexed { index, itemId -> setPosition(listId, itemId, index) }
    }
}
