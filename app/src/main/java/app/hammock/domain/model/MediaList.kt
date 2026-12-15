package app.hammock.domain.model

import java.time.Instant

/** A user-created list. An item can be in several lists. */
data class MediaList(
    val id: Long,
    val name: String,
    /** Key of a built-in icon, never an emoji. */
    val iconKey: String,
    val sortOrder: Int,
    val isDefault: Boolean,
    val createdAt: Instant
)

/** A list with what the list cards on Home and Lists need. */
data class MediaListSummary(
    val list: MediaList,
    val itemCount: Int,
    /** Up to four posters, most recently added first. */
    val posters: List<PosterRef>
)

data class PosterRef(val type: MediaType, val imageRef: String?, val title: String, val source: Source)
