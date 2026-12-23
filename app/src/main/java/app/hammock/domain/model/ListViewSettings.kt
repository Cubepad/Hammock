package app.hammock.domain.model

import kotlinx.serialization.Serializable

/** How the user sorts a list. MANUAL is the drag-to-reorder order. */
@Serializable
enum class ListSort { MANUAL, DATE_ADDED, TITLE, YEAR, RATING }

/** The order of what's waiting on a shelf. RECENT, the latest addition first, is the usual one. */
enum class WaitingSort { RECENT, LONGEST_WAIT, SHORTEST, NEWEST }

/** Runtime limits offered by the filter sheet, in minutes. */
@Serializable
enum class RuntimeLimit(val maxMinutes: Int) { UNDER_1H(60), UNDER_2H(120), UNDER_3H(180) }

/** A list's filter, sort and layout choice, remembered per list in DataStore. */
@Serializable
data class ListViewSettings(
    val types: Set<MediaType> = emptySet(),
    val statuses: Set<Status> = emptySet(),
    val runtime: RuntimeLimit? = null,
    val genre: String? = null,
    val sort: ListSort = ListSort.MANUAL,
    val grid: Boolean = true
) {
    val hasFilters: Boolean get() = types.isNotEmpty() || statuses.isNotEmpty() || runtime != null || genre != null
    val filterCount: Int get() = listOf(
        types.isNotEmpty(),
        statuses.isNotEmpty(),
        runtime != null,
        genre != null
    ).count {
        it
    }

    /** Dragging only makes sense when the whole list shows in its manual order. */
    val canReorder: Boolean get() = sort == ListSort.MANUAL && !hasFilters
}

/** An item as it sits in a list. */
data class ListEntry(val item: MediaItem, val addedToListAt: java.time.Instant, val position: Int)
