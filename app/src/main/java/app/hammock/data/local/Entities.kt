package app.hammock.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import java.time.Instant
import java.time.LocalDate

/** One table for every media type. */
@Entity(
    tableName = "media_items",
    indices = [
        // TMDB numbers movies and shows separately, so the type is part of what makes a title unique.
        Index(value = ["source", "externalId", "type"], unique = true),
        Index(value = ["status"])
    ]
)
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: MediaType,
    val source: Source,
    /** TMDB id, IGDB id or Open Library work key (for example OL45883W). */
    val externalId: String,
    val title: String,
    /** Author, studio or network. */
    val subtitle: String?,
    val year: Int?,
    /** posterPath, cover image_id or cover_i. */
    val imageRef: String?,
    val overview: String?,
    val genres: List<String>,
    /** Movies; average episode length for TV. */
    val runtimeMinutes: Int?,
    /** Pages, episodes or null. */
    val totalUnits: Int?,
    val releaseDate: LocalDate? = null,
    val status: Status = Status.WANT,
    /** 1-5, only when FINISHED. */
    val rating: Int? = null,
    val note: String? = null,
    val addedAt: Instant,
    val startedAt: Instant? = null,
    val finishedAt: Instant? = null,
    val lastRefreshedAt: Instant
)

@Entity(tableName = "lists")
data class ListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val sortOrder: Int,
    /** The "Want to" list that one-tap add uses. Exactly one list has this set. */
    val isDefault: Boolean = false,
    val createdAt: Instant
)

@Entity(
    tableName = "list_items",
    primaryKeys = ["listId", "itemId"],
    foreignKeys = [
        ForeignKey(
            entity = ListEntity::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["itemId"])]
)
data class ListItemCrossRef(
    val listId: Long,
    val itemId: Long,
    /** Manual sort position within the list. */
    val position: Int,
    val addedAt: Instant
)

@Entity(
    tableName = "progress",
    foreignKeys = [
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ProgressEntity(
    @PrimaryKey val itemId: Long,
    /** Last watched season and episode (TV). */
    val season: Int? = null,
    val episode: Int? = null,
    val page: Int? = null,
    val percent: Int? = null,
    val milestoneNote: String? = null,
    val updatedAt: Instant
)

@Entity(
    tableName = "tv_episodes",
    primaryKeys = ["itemId", "season", "episode"],
    foreignKeys = [
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TvEpisodeEntity(
    val itemId: Long,
    val season: Int,
    val episode: Int,
    val title: String?,
    val airDate: LocalDate?,
    val watched: Boolean = false
)
