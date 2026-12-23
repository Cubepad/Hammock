package app.hammock.data.backup

import androidx.room.withTransaction
import app.hammock.data.local.HammockDatabase
import app.hammock.data.local.ListEntity
import app.hammock.data.local.ListItemCrossRef
import app.hammock.data.local.MediaItemEntity
import app.hammock.data.local.ProgressEntity
import app.hammock.data.local.TvEpisodeEntity
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.di.WorkDispatcher
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Exports the whole library to a [HammockBackup] and replaces it with one. */
@Singleton
class BackupRepository @Inject constructor(
    private val db: HammockDatabase,
    private val lists: ListRepository,
    private val listSettings: ListSettingsRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    @WorkDispatcher private val work: CoroutineDispatcher
) {
    private val dao get() = db.backupDao()

    /** Everything, read in one transaction so the file is a consistent picture. */
    suspend fun snapshot(): HammockBackup {
        val look = settings.settings.first()
        return library().copy(themes = look.customThemes, colours = look.colours.key)
    }

    private suspend fun library(): HammockBackup = db.withTransaction {
        val entries = dao.listItems().groupBy { it.listId }
        HammockBackup(
            exportedAt = clock.instant(),
            items = dao.items().map { it.toBackup() },
            lists = dao.lists().map { list -> list.toBackup(entries[list.id].orEmpty()) },
            progress = dao.progress().map { it.toBackup() },
            episodes = dao.episodes().map { it.toBackup() }
        )
    }

    suspend fun export(): String {
        val backup = snapshot()
        return withContext(work) { BackupCodec.encode(backup) }
    }

    /**
     * Replaces the library with [backup] in one transaction: if anything fails, nothing changes.
     * Afterwards there is always a default list, and old lists' view settings are forgotten. Colour
     * themes are added to the ones already here, never replaced.
     */
    suspend fun replaceWith(backup: HammockBackup) {
        val oldListIds = db.withTransaction {
            val old = dao.lists().map { it.id }
            dao.clearEpisodes()
            dao.clearProgress()
            dao.clearListItems()
            dao.clearLists()
            dao.clearItems()
            dao.insertItems(backup.items.map { it.toEntity() })
            dao.insertLists(backup.lists.map { it.toEntity() })
            dao.insertListItems(
                backup.lists.flatMap { list -> list.entries.map { it.toEntity(list.id) } }
            )
            dao.insertProgress(backup.progress.map { it.toEntity() })
            dao.insertEpisodes(backup.episodes.map { it.toEntity() })
            old
        }
        lists.ensureDefaultList()
        oldListIds.forEach { listSettings.clear(it) }
        settings.addThemes(backup.themes, backup.colours)
    }
}

private fun MediaItemEntity.toBackup() = BackupItem(
    id = id, type = type, source = source, externalId = externalId, title = title, subtitle = subtitle,
    year = year, imageRef = imageRef, overview = overview, genres = genres, runtimeMinutes = runtimeMinutes,
    totalUnits = totalUnits, releaseDate = releaseDate, status = status, rating = rating, note = note,
    addedAt = addedAt, startedAt = startedAt, finishedAt = finishedAt, lastRefreshedAt = lastRefreshedAt
)

private fun BackupItem.toEntity() = MediaItemEntity(
    id = id, type = type, source = source, externalId = externalId, title = title, subtitle = subtitle,
    year = year, imageRef = imageRef, overview = overview, genres = genres, runtimeMinutes = runtimeMinutes,
    totalUnits = totalUnits, releaseDate = releaseDate, status = status, rating = rating, note = note,
    addedAt = addedAt, startedAt = startedAt, finishedAt = finishedAt, lastRefreshedAt = lastRefreshedAt
)

private fun ListEntity.toBackup(entries: List<ListItemCrossRef>) = BackupList(
    id = id,
    name = name,
    iconKey = iconKey,
    sortOrder = sortOrder,
    isDefault = isDefault,
    createdAt = createdAt,
    entries = entries.sortedBy { it.position }.map { BackupListEntry(it.itemId, it.position, it.addedAt) }
)

private fun BackupList.toEntity() = ListEntity(
    id = id,
    name = name,
    iconKey = iconKey,
    sortOrder = sortOrder,
    isDefault = isDefault,
    createdAt = createdAt
)

private fun BackupListEntry.toEntity(listId: Long) = ListItemCrossRef(
    listId = listId,
    itemId = itemId,
    position = position,
    addedAt = addedAt
)

private fun ProgressEntity.toBackup() = BackupProgress(
    itemId = itemId,
    season = season,
    episode = episode,
    page = page,
    percent = percent,
    milestoneNote = milestoneNote,
    updatedAt = updatedAt
)

private fun BackupProgress.toEntity() = ProgressEntity(
    itemId = itemId,
    season = season,
    episode = episode,
    page = page,
    percent = percent,
    milestoneNote = milestoneNote,
    updatedAt = updatedAt
)

private fun TvEpisodeEntity.toBackup() = BackupEpisode(
    itemId = itemId,
    season = season,
    episode = episode,
    title = title,
    airDate = airDate,
    watched = watched
)

private fun BackupEpisode.toEntity() = TvEpisodeEntity(
    itemId = itemId,
    season = season,
    episode = episode,
    title = title,
    airDate = airDate,
    watched = watched
)
