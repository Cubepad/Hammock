package app.hammock.ui.shelf

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.ui.common.UndoableActions
import app.hammock.ui.components.InProgressEntry
import app.hammock.ui.components.progressSummary
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShelfUiState(
    val type: MediaType,
    val loading: Boolean = true,
    val inProgress: List<InProgressEntry> = emptyList(),
    val wantTo: List<MediaItem> = emptyList(),
    val finished: List<MediaItem> = emptyList(),
    val totalCount: Int = 0,
    /** This week's popular titles of the type, shown under an empty or sparse shelf. */
    val popular: List<ResultRow> = emptyList()
) {
    /** Few enough saved that the popular row still shows below them. */
    val isSparse: Boolean get() = !loading && totalCount < SPARSE_BELOW

    val isEmpty: Boolean get() = !loading && totalCount == 0
}

private const val SPARSE_BELOW = 4

/** One media type's library: what's in progress, what's waiting, what's done. */
@HiltViewModel
class ShelfViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val media: MediaRepository,
    private val progress: ProgressRepository,
    private val undoable: UndoableActions
) : ViewModel() {

    val type: MediaType =
        savedStateHandle.get<String>(SearchViewModel.TYPE_KEY)?.let(MediaType::valueOf) ?: MediaType.MOVIE

    // Fetched once per visit; a failure just leaves the row out.
    private val popular = combine(
        flow { emit((media.popular(type) as? NetworkResult.Success)?.data.orEmpty().take(MAX_POPULAR)) },
        media.observeLibraryKeys()
    ) { titles, keys -> titles.map { ResultRow(it, keys[it.key], adding = false) } }
        .onStart { emit(emptyList()) }

    val uiState: StateFlow<ShelfUiState> = combine(
        media.observeByType(type),
        progress.observeAllProgress(),
        progress.observeEpisodeCounts(),
        popular
    ) { items, progressById, counts, popular ->
        ShelfUiState(
            type = type,
            loading = false,
            inProgress = items.filter { it.status == Status.IN_PROGRESS }
                .map { InProgressEntry(it, progressSummary(it, progressById[it.id], counts[it.id])) }
                .sortedByDescending { progressById[it.item.id]?.updatedAt ?: it.item.startedAt },
            wantTo = items.filter { it.status == Status.WANT },
            finished = items.filter {
                it.status == Status.FINISHED
            }.sortedByDescending { it.finishedAt }.take(MAX_FINISHED),
            totalCount = items.size,
            popular = popular
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ShelfUiState(type))

    /** The Continue card's one-tap step; see [ProgressRepository.quickStep]. */
    fun quickStep(item: MediaItem) {
        viewModelScope.launch { undoable.quickStep(item) }
    }

    companion object {
        private const val MAX_FINISHED = 12
        private const val MAX_POPULAR = 12
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
