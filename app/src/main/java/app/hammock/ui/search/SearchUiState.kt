package app.hammock.ui.search

import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.Source

/** Why a source returned nothing, phrased for a calm inline message. */
enum class NoticeKind { OFFLINE, RATE_LIMITED, NOT_SET_UP, UNAVAILABLE }

data class SourceNotice(val source: Source, val kind: NoticeKind)

data class ResultRow(
    val metadata: MediaMetadata,
    /** Set when the item is already in the library. */
    val libraryId: Long?,
    val adding: Boolean
) {
    val key: MediaKey get() = metadata.key
    val inLibrary: Boolean get() = libraryId != null
}

/** Something already in the library that matches, found on the phone as you type. */
data class LibraryHit(
    val item: MediaItem,
    /** The bit of your note that matched, when that's why it's here. */
    val note: String?
) {
    /** For opening it the way any other result is. */
    val row: ResultRow get() = ResultRow(
        MediaMetadata(item.type, item.source, item.externalId, item.title, item.subtitle, item.year, item.imageRef),
        libraryId = item.id,
        adding = false
    )
}

sealed interface SearchPhase {
    /** Query too short: the screen shows its library instead. */
    data object Idle : SearchPhase

    data object Loading : SearchPhase

    data object Results : SearchPhase

    /** The source answered and had no match. */
    data object NoMatches : SearchPhase

    /** Nothing came back because the connection is down. */
    data object Offline : SearchPhase
}

data class ListChoice(val id: Long, val name: String, val checked: Boolean)

data class ListPickerState(
    val title: String,
    val metadata: MediaMetadata?,
    val itemId: Long?,
    val choices: List<ListChoice>
) {
    /** An item not yet saved needs at least one list. */
    val canSave: Boolean get() = itemId != null || choices.any { it.checked }
}

data class SearchUiState(
    val phase: SearchPhase = SearchPhase.Idle,
    val rows: List<ResultRow> = emptyList(),
    /** Your own titles that match. They need no connection, so they show before [rows] do. */
    val mine: List<LibraryHit> = emptyList(),
    val notices: List<SourceNotice> = emptyList(),
    val listPicker: ListPickerState? = null,
    /** Results span every media type, so each row names its type. */
    val mixedTypes: Boolean = false,
    /** Recent searches, newest first, for the idle screen. */
    val recent: List<String> = emptyList(),
    /** What games are narrowed to; empty means anything. Offered on the Games shelf only. */
    val platforms: Set<GamePlatform> = emptySet()
)
