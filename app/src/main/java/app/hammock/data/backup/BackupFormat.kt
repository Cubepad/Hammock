package app.hammock.data.backup

import app.hammock.domain.model.CustomTheme
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * The export file, version 1. Everything the user made: library items with their status, dates,
 * ratings and notes; lists and what's on them; progress; TV episodes with what's watched; and
 * the colour themes they made.
 * Images are references at the source (as in the database), never image data or full URLs.
 *
 * Changing this shape means a new [version]; import reads every version up to the current one. A new
 * optional part, like [themes], doesn't: an older app just leaves it out.
 */
@Serializable
data class HammockBackup(
    val format: String = FORMAT,
    val version: Int = VERSION,
    @Serializable(with = InstantIso::class) val exportedAt: Instant,
    val items: List<BackupItem> = emptyList(),
    val lists: List<BackupList> = emptyList(),
    val progress: List<BackupProgress> = emptyList(),
    val episodes: List<BackupEpisode> = emptyList(),
    /** Colour themes the user made. Files from before there were any don't have this or [colours]. */
    val themes: List<CustomTheme> = emptyList(),
    /** The colour theme in use, as [app.hammock.domain.model.ColourTheme.key]. */
    val colours: String? = null
) {
    companion object {
        const val FORMAT = "hammock-backup"
        const val VERSION = 1
    }
}

@Serializable
data class BackupItem(
    val id: Long,
    val type: MediaType,
    val source: Source,
    val externalId: String,
    val title: String,
    val subtitle: String? = null,
    val year: Int? = null,
    val imageRef: String? = null,
    val overview: String? = null,
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int? = null,
    val totalUnits: Int? = null,
    @Serializable(with = LocalDateIso::class) val releaseDate: LocalDate? = null,
    val status: Status,
    val rating: Int? = null,
    val note: String? = null,
    @Serializable(with = InstantIso::class) val addedAt: Instant,
    @Serializable(with = InstantIso::class) val startedAt: Instant? = null,
    @Serializable(with = InstantIso::class) val finishedAt: Instant? = null,
    @Serializable(with = InstantIso::class) val lastRefreshedAt: Instant
)

@Serializable
data class BackupList(
    val id: Long,
    val name: String,
    val iconKey: String,
    val sortOrder: Int,
    val isDefault: Boolean = false,
    @Serializable(with = InstantIso::class) val createdAt: Instant,
    val entries: List<BackupListEntry> = emptyList()
)

@Serializable
data class BackupListEntry(
    val itemId: Long,
    val position: Int,
    @Serializable(with = InstantIso::class) val addedAt: Instant
)

@Serializable
data class BackupProgress(
    val itemId: Long,
    val season: Int? = null,
    val episode: Int? = null,
    val page: Int? = null,
    val percent: Int? = null,
    val milestoneNote: String? = null,
    @Serializable(with = InstantIso::class) val updatedAt: Instant
)

@Serializable
data class BackupEpisode(
    val itemId: Long,
    val season: Int,
    val episode: Int,
    val title: String? = null,
    @Serializable(with = LocalDateIso::class) val airDate: LocalDate? = null,
    val watched: Boolean = false
)

/** Instants as ISO-8601 text ("2026-12-07T19:30:00Z"), so the file reads well. */
object InstantIso : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}

/** Dates as ISO-8601 text ("2026-12-07"). */
object LocalDateIso : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}
