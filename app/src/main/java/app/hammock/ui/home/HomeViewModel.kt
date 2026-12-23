package app.hammock.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.di.WorkDispatcher
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaListSummary
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.TimeBudget
import app.hammock.domain.rules.TonightRules
import app.hammock.ui.common.UndoableActions
import app.hammock.ui.components.InProgressEntry
import app.hammock.ui.components.MediaTypeNavOrder
import app.hammock.ui.components.onTheGo
import app.hammock.ui.search.NoticeKind
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "Pick for me": what was picked, and [round], which goes up with every press so the reveal plays
 * again. [revealed] once it has played, so coming back to Home shows the pick without a replay.
 */
data class TonightPick(val item: MediaItem, val round: Int, val revealed: Boolean = false)

sealed interface PopularState {
    data object Loading : PopularState

    data class Loaded(val rows: List<ResultRow>) : PopularState

    data class Failed(val kind: NoticeKind) : PopularState
}

data class HomeUiState(
    val loading: Boolean = true,
    val now: List<InProgressEntry> = emptyList(),
    val waitingCount: Int = 0,
    val libraryCount: Int = 0,
    val budget: TimeBudget = TimeBudget.ANY,
    val tonight: List<MediaItem> = emptyList(),
    /** Everything that fits tonight, for the shuffle before a pick lands. */
    val pickPool: List<MediaItem> = emptyList(),
    val pick: TonightPick? = null,
    val lists: List<MediaListSummary> = emptyList(),
    val popularType: MediaType = MediaTypeNavOrder.first(),
    val popular: PopularState = PopularState.Loading
) {
    val isEmpty: Boolean get() = !loading && libraryCount == 0
    val canPick: Boolean get() = pickPool.isNotEmpty()

    /** Where Tonight sits on the page: after Now, when there is one, and your lists. */
    val tonightIndex: Int get() = if (now.isEmpty()) 1 else 2
}

/**
 * Home: what you're in the middle of (Now), what to start tonight (suggestions and "Pick for me"),
 * your lists, and what's popular this week for one media type at a time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val media: MediaRepository,
    private val progress: ProgressRepository,
    private val undoable: UndoableActions,
    private val lists: ListRepository,
    @WorkDispatcher work: CoroutineDispatcher
) : ViewModel() {

    private var random: Random = Random.Default
    private val budget = savedStateHandle.getStateFlow(BUDGET_KEY, TimeBudget.ANY.name)
    private val popularType = savedStateHandle.getStateFlow(POPULAR_KEY, MediaTypeNavOrder.first().name)
    private val pick = MutableStateFlow<TonightPick?>(null)
    private val popularRetry = MutableStateFlow(0)

    private val popularResult: Flow<Pair<MediaType, NetworkResult<List<MediaMetadata>>?>> =
        combine(popularType, popularRetry) { type, _ -> MediaType.valueOf(type) }
            .flatMapLatest { type ->
                flow {
                    emit(type to null)
                    emit(type to media.popular(type))
                }
            }

    private val library = combine(
        media.observeLibrary(),
        progress.observeAllProgress(),
        progress.observeEpisodeCounts(),
        progress.observeReturned()
    ) { items, progressById, counts, returned ->
        val now = onTheGo(items, progressById, counts, returned).map { (item, summary) ->
            InProgressEntry(item, summary)
        }
        items to now
    }

    private val popular: Flow<Pair<MediaType, PopularState>> =
        combine(popularResult, media.observeLibraryKeys()) { (type, result), keys ->
            type to when (result) {
                null -> PopularState.Loading

                is NetworkResult.Success -> PopularState.Loaded(
                    result.data.take(MAX_POPULAR).map { ResultRow(it, keys[it.key], adding = false) }
                )

                is NetworkResult.Failure -> PopularState.Failed(
                    SearchViewModel.notices(mapOf(type.source() to result)).single().kind
                )
            }
        }

    val uiState: StateFlow<HomeUiState> = combine(
        library,
        budget,
        pick,
        lists.observeSummaries(),
        popular
    ) { (items, now), budgetName, pick, summaries, (type, popular) ->
        val budget = TimeBudget.valueOf(budgetName)
        val today = LocalDate.now()
        val pool = TonightRules.candidates(items, budget, today)
        HomeUiState(
            loading = false,
            now = now,
            waitingCount = items.count { it.status == Status.WANT },
            libraryCount = items.size,
            budget = budget,
            tonight = TonightRules.suggestions(items, budget, today = today),
            pickPool = pool,
            // A pick that no longer fits (started, removed, or the time changed) is cleared.
            pick = pick?.takeIf { p -> pool.any { it.id == p.item.id } },
            lists = summaries,
            popularType = type,
            popular = popular
        )
    }
        // Sorting and filtering the library happens off the main thread, so a big one can't cause stutter.
        .flowOn(work)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState())

    init {
        // Shows you're watching or finished may have aired something new since the app was last open.
        viewModelScope.launch { progress.checkForNewEpisodes() }
    }

    fun setBudget(budget: TimeBudget) {
        savedStateHandle[BUDGET_KEY] = budget.name
    }

    fun pickForMe() {
        val state = uiState.value
        val chosen = TonightRules.pick(state.pickPool, state.budget, random, avoidId = pick.value?.item?.id) ?: return
        pick.update { TonightPick(chosen, (it?.round ?: 0) + 1) }
    }

    /** The reveal of [round] has started; it isn't played for the same pick again. */
    fun pickRevealed(round: Int) = pick.update { if (it?.round == round) it.copy(revealed = true) else it }

    /** Makes a list and hands back its id, so the new one can open. */
    fun createList(name: String, onCreated: (Long) -> Unit) {
        if (name.isBlank()) return
        viewModelScope.launch { onCreated(lists.createList(name)) }
    }

    fun quickStep(item: MediaItem) {
        viewModelScope.launch { undoable.quickStep(item) }
    }

    fun showPopular(type: MediaType) {
        savedStateHandle[POPULAR_KEY] = type.name
    }

    fun retryPopular() = popularRetry.update { it + 1 }

    /** Tests make "Pick for me" repeatable with a seeded random. */
    internal fun useRandom(random: Random) {
        this.random = random
    }

    private fun MediaType.source(): Source = when (this) {
        MediaType.MOVIE, MediaType.TV -> Source.TMDB
        MediaType.GAME -> Source.IGDB
        MediaType.BOOK -> Source.OPEN_LIBRARY
    }

    companion object {
        private const val BUDGET_KEY = "tonight-budget"
        private const val POPULAR_KEY = "popular-type"
        private const val MAX_POPULAR = 20
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
