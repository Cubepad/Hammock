package app.hammock.ui.shelf

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.di.WorkDispatcher
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.domain.model.WaitingSort
import app.hammock.domain.rules.WaitingRules
import app.hammock.ui.common.UndoableActions
import app.hammock.ui.components.InProgressEntry
import app.hammock.ui.components.onTheGo
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShelfUiState(
    val type: MediaType,
    val loading: Boolean = true,
    val inProgress: List<InProgressEntry> = emptyList(),
    val wantTo: List<MediaItem> = emptyList(),
    val sort: WaitingSort = WaitingSort.RECENT,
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
    private val undoable: UndoableActions,
    private val settings: SettingsRepository,
    @WorkDispatcher work: CoroutineDispatcher
) : ViewModel() {

    val type: MediaType =
        savedStateHandle.get<String>(SearchViewModel.TYPE_KEY)?.let(MediaType::valueOf) ?: MediaType.MOVIE

    // Fetched once per visit; a failure just leaves the row out.
    private val popular = combine(
        flow { emit((media.popular(type) as? NetworkResult.Success)?.data.orEmpty().take(MAX_POPULAR)) },
        media.observeLibraryKeys()
    ) { titles, keys -> titles.map { ResultRow(it, keys[it.key], adding = false) } }
        .onStart { emit(emptyList()) }

    private val inProgress = combine(
        media.observeByType(type),
        progress.observeAllProgress(),
        progress.observeEpisodeCounts(),
        progress.observeReturned()
    ) { items, progressById, counts, returned ->
        items to onTheGo(items, progressById, counts, returned)
            .map { (item, summary) -> InProgressEntry(item, summary) }
    }

    val uiState: StateFlow<ShelfUiState> = combine(
        inProgress,
        settings.waitingSort(type),
        popular
    ) { (items, inProgress), sort, popular ->
        val onTheGo = inProgress.map { it.item.id }.toSet()
        ShelfUiState(
            type = type,
            loading = false,
            inProgress = inProgress,
            wantTo = WaitingRules.sort(items.filter { it.status == Status.WANT }, sort, LocalDate.now()),
            sort = sort,
            finished = items.filter {
                // One that has come back is above, with what's on the go.
                it.status == Status.FINISHED && it.id !in onTheGo
            }.sortedByDescending { it.finishedAt }.take(MAX_FINISHED),
            totalCount = items.size,
            popular = popular
        )
    }
        // Sorting and filtering the library happens off the main thread, so a big one can't cause stutter.
        .flowOn(work)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ShelfUiState(type))

    fun sortWaiting(sort: WaitingSort) {
        viewModelScope.launch {
            settings.setWaitingSort(type, sort)
            if (sort == WaitingSort.SHORTEST && type == MediaType.GAME) media.fillInLengths(uiState.value.wantTo)
        }
    }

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
