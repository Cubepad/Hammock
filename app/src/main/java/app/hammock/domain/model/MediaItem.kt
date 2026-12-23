package app.hammock.domain.model

import java.time.Instant
import java.time.LocalDate

/** An item in the user's library. */
data class MediaItem(
    val id: Long,
    val type: MediaType,
    val source: Source,
    val externalId: String,
    val title: String,
    /** Author, studio or network. */
    val subtitle: String?,
    val year: Int?,
    /** TMDB poster path, IGDB cover image id or Open Library cover id; never a full URL. */
    val imageRef: String?,
    val overview: String?,
    val genres: List<String>,
    /** Movie runtime, or average episode length for TV. */
    val runtimeMinutes: Int?,
    /** Pages for books, episodes for TV, otherwise null. */
    val totalUnits: Int?,
    /** Full release (or first-air) date when the source gives one; used by release alerts. */
    val releaseDate: LocalDate?,
    val status: Status,
    /** 1 to 5, only meaningful when [status] is [Status.FINISHED]. */
    val rating: Int?,
    val note: String?,
    val addedAt: Instant,
    val startedAt: Instant?,
    val finishedAt: Instant?,
    val lastRefreshedAt: Instant
) {
    val key: MediaKey get() = MediaKey(type, source, externalId)
}

/**
 * Identifies an item at its source, whether or not it is in the library. The type is part of it
 * because TMDB numbers movies and shows separately.
 */
data class MediaKey(val type: MediaType, val source: Source, val externalId: String) {
    /** For keying list items. */
    val id: String get() = "$type:$source:$externalId"
}

/**
 * Metadata from a data source: a search result, or the details used to add or refresh an item.
 * Carries no user state.
 */
data class MediaMetadata(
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
    val releaseDate: LocalDate? = null,
    /** The source's audience score out of 10 (TMDB only). Shown, never saved, so it stays current. */
    val score: Double? = null,
    /** What a game is out on. Shown and searched by, never saved. */
    val platforms: Set<GamePlatform> = emptySet(),
    /** How well known it is, from 0 to 1. Only for ordering search results. */
    val fame: Double = 0.0
) {
    val key: MediaKey get() = MediaKey(type, source, externalId)
}

/**
 * What an item page shows beyond the saved details: the audience score, titles like this one and
 * who made it. Fetched when the page opens and kept for the session only.
 */
data class TitleExtras(
    val score: Double? = null,
    val similar: List<MediaMetadata> = emptyList(),
    val makers: List<Maker> = emptyList(),
    /** Every dated movie in this one's series, itself included, in release order. */
    val series: List<MediaMetadata> = emptyList()
)

/** Who made a movie or show, as TMDB numbers them: studios and networks are counted separately. */
data class Maker(val id: Long, val name: String, val kind: MakerKind)

enum class MakerKind {
    STUDIO,

    /** Where a show airs or streams. Networks only have shows. */
    NETWORK
}

/** One page of a studio's or network's movies or shows, most popular first. */
data class MakerWorks(val titles: List<MediaMetadata>, val total: Int, val page: Int, val hasMore: Boolean)
