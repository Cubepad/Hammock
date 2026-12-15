package app.hammock.data.repository

import androidx.room.withTransaction
import app.hammock.data.local.HammockDatabase
import app.hammock.data.local.ListEntity
import app.hammock.data.local.ListItemCrossRef
import app.hammock.data.local.MediaItemEntity
import app.hammock.data.local.toDomain
import app.hammock.domain.model.ListEntry
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaListSummary
import app.hammock.domain.model.PosterRef
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Supplies user-facing names the data layer needs, from string resources. */
interface DefaultListNames {
    val wantTo: String
}

@Singleton
class ListRepository @Inject constructor(
    private val db: HammockDatabase,
    private val names: DefaultListNames,
    private val clock: Clock
) {
    private val listDao = db.listDao()

    fun observeLists(): Flow<List<MediaList>> = listDao.observeAll().map { it.map(ListEntity::toDomain) }

    fun observeSummaries(): Flow<List<MediaListSummary>> =
        combine(listDao.observeWithCounts(), listDao.observePosters()) { lists, posters ->
            val postersByList = posters.groupBy { it.listId }
            lists.map { row ->
                MediaListSummary(
                    list = MediaList(row.id, row.name, row.iconKey, row.sortOrder, row.isDefault, row.createdAt),
                    itemCount = row.itemCount,
                    posters = postersByList[row.id].orEmpty().take(MAX_POSTERS)
                        .map { PosterRef(it.type, it.imageRef, it.title, it.source) }
                )
            }
        }

    fun observeItems(listId: Long): Flow<List<MediaItem>> =
        listDao.observeItems(listId).map { it.map(MediaItemEntity::toDomain) }

    fun observeList(listId: Long): Flow<MediaList?> = listDao.observeById(listId).map { it?.toDomain() }

    fun observeEntries(listId: Long): Flow<List<ListEntry>> = listDao.observeItemRows(listId).map { rows ->
        rows.map { ListEntry(it.item.toDomain(), it.addedToListAt, it.position) }
    }

    fun observeListsForItem(itemId: Long): Flow<List<MediaList>> =
        listDao.observeListsForItem(itemId).map { it.map(ListEntity::toDomain) }

    /** The id of the "Want to" list, creating it on first use. */
    suspend fun ensureDefaultList(): Long = db.withTransaction {
        listDao.getDefault()?.id ?: listDao.insert(
            ListEntity(
                name = names.wantTo,
                iconKey = ICON_BOOKMARK,
                sortOrder = listDao.maxSortOrder() + 1,
                isDefault = true,
                createdAt = clock.instant()
            )
        )
    }

    /** The "Want to" list, creating it on first use. */
    suspend fun getDefaultList(): MediaList {
        val id = ensureDefaultList()
        return requireNotNull(listDao.getById(id)).toDomain()
    }

    suspend fun listIdsForItem(itemId: Long): Set<Long> = listDao.listIdsForItem(itemId).toSet()

    suspend fun createList(name: String, iconKey: String = ICON_LIST): Long = db.withTransaction {
        listDao.insert(
            ListEntity(
                name = name.trim(),
                iconKey = iconKey,
                sortOrder = listDao.maxSortOrder() + 1,
                createdAt = clock.instant()
            )
        )
    }

    suspend fun renameList(listId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        db.withTransaction {
            listDao.getById(listId)?.let { listDao.update(it.copy(name = trimmed)) }
        }
    }

    suspend fun setIcon(listId: Long, iconKey: String) {
        db.withTransaction { listDao.getById(listId)?.let { listDao.update(it.copy(iconKey = iconKey)) } }
    }

    /** Deletes a list (its items stay in the library). The default list cannot be deleted. */
    suspend fun deleteList(listId: Long): Boolean = db.withTransaction {
        val list = listDao.getById(listId) ?: return@withTransaction false
        if (list.isDefault) return@withTransaction false
        listDao.delete(listId)
        true
    }

    suspend fun reorderLists(orderedIds: List<Long>) {
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                listDao.getById(id)?.let { listDao.update(it.copy(sortOrder = index)) }
            }
        }
    }

    /** Adds to the end of the list; does nothing if the item is already in it. */
    suspend fun addItemToList(listId: Long, itemId: Long) {
        db.withTransaction {
            listDao.addItem(
                ListItemCrossRef(
                    listId = listId,
                    itemId = itemId,
                    position = listDao.maxPosition(listId) + 1,
                    addedAt = clock.instant()
                )
            )
        }
    }

    suspend fun removeItemFromList(listId: Long, itemId: Long) = listDao.removeItem(listId, itemId)

    /** Makes the item's lists exactly [listIds]. */
    suspend fun setItemLists(itemId: Long, listIds: Set<Long>) {
        db.withTransaction {
            val current = listDao.listIdsForItem(itemId).toSet()
            (current - listIds).forEach { listDao.removeItem(it, itemId) }
            (listIds - current).forEach { addItemToList(it, itemId) }
        }
    }

    suspend fun reorderItems(listId: Long, orderedItemIds: List<Long>) = listDao.reorder(listId, orderedItemIds)

    companion object {
        const val ICON_BOOKMARK = "bookmark"
        const val ICON_LIST = "list"
        private const val MAX_POSTERS = 4
    }
}
