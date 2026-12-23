package app.hammock.ui.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.R
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.RecentSearchStore
import app.hammock.data.repository.SearchResults
import app.hammock.di.WorkDispatcher
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.LibraryRules
import app.hammock.domain.rules.ShareRules
import app.hammock.domain.rules.SharedTitle
import app.hammock.ui.common.AppMessage
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.common.SecondaryAction
import app.hammock.ui.detail.verbRes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private sealed interface SearchRun {
    data object Idle : SearchRun

    data class Loading(val previous: SearchResults?) : SearchRun

    data class Done(val results: SearchResults) : SearchRun
}

/**
 * Search for one media type, when the shelf it lives on names one ([TYPE_KEY] in the route), or
 * for everything (on Home, whose route has no type).
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val media: MediaRepository,
    private val lists: ListRepository,
    private val recent: RecentSearchStore,
    private val messenger: AppMessenger,
    @WorkDispatcher private val work: CoroutineDispatcher
) : ViewModel() {

    val type: MediaType? = savedStateHandle.get<String>(TYPE_KEY)?.let(MediaType::valueOf)
    private val types: Set<MediaType> = type?.let(::setOf) ?: MediaType.entries.toSet()

    /** The search field's text, owned here so it survives configuration changes. */
    val query = TextFieldState()

    private val retry = MutableStateFlow(0)
    private val adding = MutableStateFlow<Set<MediaKey>>(emptySet())

    /** Items being saved right now, so any screen can show a spinner on its add button. */
    val addingKeys: StateFlow<Set<MediaKey>> get() = adding
    private val picker = MutableStateFlow<ListPickerState?>(null)
    private val platforms = MutableStateFlow<Set<GamePlatform>>(emptySet())
    private var lastResults: SearchResults? = null

    /** Set when another app shared the title being looked for, to put its best match first. */
    private var shared: SharedTitle? = null

    private val typed: Flow<String> = snapshotFlow { query.text.toString() }
        .map { it.trim() }
        .distinctUntilChanged()

    private val normalizedQuery: Flow<String> = typed
        // Wait for a pause in typing; clearing the field takes effect at once.
        .debounce { if (it.length < MIN_QUERY_LENGTH) 0L else DEBOUNCE_MS }

    private val run: Flow<SearchRun> = combine(normalizedQuery, platforms, retry) { q, on, _ -> q to on }
        .flatMapLatest { (q, on) ->
            // flatMapLatest cancels the previous search (and its HTTP calls) when input changes.
            if (q.length < MIN_QUERY_LENGTH) {
                lastResults = null
                flowOf<SearchRun>(SearchRun.Idle)
            } else {
                flow<SearchRun> {
                    emit(SearchRun.Loading(lastResults))
                    val results = media.search(q, types, on)
                    lastResults = results
                    emit(SearchRun.Done(results))
                }
            }
        }

    /**
     * What you already have that matches, at every letter: it's all on the phone. Only things saved
     * before this search count, so a result you add ticks where it is instead of jumping up here.
     */
    private val mine: Flow<List<LibraryHit>> = typed
        .flatMapLatest { q ->
            if (q.length < MIN_QUERY_LENGTH) {
                flowOf(emptyList())
            } else {
                var before: Set<Long>? = null
                media.observeLibrary().map { items ->
                    val known = before ?: items.map { it.id }.toSet().also { before = it }
                    LibraryRules.search(items.filter { it.type in types && it.id in known }, q)
                        .map { LibraryHit(it.item, it.note) }
                }
            }
        }
        .flowOn(work)

    val uiState: StateFlow<SearchUiState> = combine(
        run,
        media.observeLibraryKeys(),
        adding,
        picker,
        recent.observe()
    ) { run, library, adding, picker, recent ->
        buildState(run, library, adding, picker).copy(recent = recent)
    }.combine(platforms) { state, on ->
        // Narrows what's already on screen at once, while the full answer is on its way.
        state.copy(platforms = on, rows = state.rows.filter { it.isOn(on) })
    }.combine(mine) { state, mine ->
        // The library doesn't know what a game is out on, so picking consoles leaves it out. A share
        // looks for one title, and has its own way of putting that first.
        if (state.platforms.isEmpty() && shared == null) state.with(mine) else state
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SearchUiState())

    fun clearQuery() = query.clearText()

    /** Puts a recent search back in the field. */
    fun useRecent(text: String) = query.setTextAndPlaceCursorAtEnd(text)

    /** Searches for [title], found in what another app [shared]. */
    fun findShared(title: String, shared: SharedTitle) {
        this.shared = shared
        query.setTextAndPlaceCursorAtEnd(title)
    }

    fun clearRecent() {
        viewModelScope.launch { recent.clear() }
    }

    /** Remembers the current search once it has led somewhere: a title opened, saved or filed. */
    fun rememberQuery() {
        val q = query.text.toString().trim()
        if (q.length >= MIN_QUERY_LENGTH) viewModelScope.launch { recent.add(q) }
    }

    /** Adds [platform] to what games are narrowed to, or takes it out. */
    fun togglePlatform(platform: GamePlatform) =
        platforms.update { if (platform in it) it - platform else it + platform }

    fun retry() = retry.update { it + 1 }

    /**
     * One-tap add to the default "Want to" list. A long press on the add button picks [status]
     * instead, so something already watched goes straight in, stamped today.
     */
    fun add(row: ResultRow, status: Status = Status.WANT) {
        if (row.inLibrary || row.key in adding.value) return
        rememberQuery()
        adding.update { it + row.key }
        viewModelScope.launch {
            try {
                val itemId = media.addToLibrary(row.metadata, status = status)
                val listName = lists.getDefaultList().name
                val type = row.metadata.type
                messenger.post(
                    AppMessage.Done(
                        text = {
                            if (status == Status.WANT) {
                                it.getString(R.string.search_added_to, listName)
                            } else {
                                it.getString(R.string.search_added_as, it.getString(status.verbRes(type)))
                            }
                        },
                        undo = { media.remove(itemId) },
                        secondary = SecondaryAction(R.string.search_added_change_lists) {
                            openListPicker(row.metadata)
                        }
                    )
                )
            } finally {
                adding.update { it - row.key }
            }
        }
    }

    fun openListPicker(row: ResultRow) {
        rememberQuery()
        openListPicker(row.metadata, row.libraryId)
    }

    /** Opens the list picker for [metadata], wherever it came from (search or Popular on Home). */
    fun openListPicker(metadata: MediaMetadata) {
        viewModelScope.launch { openListPicker(metadata, media.observeLibraryKeys().first()[metadata.key]) }
    }

    private fun openListPicker(metadata: MediaMetadata, libraryId: Long?) {
        viewModelScope.launch {
            lists.ensureDefaultList()
            val all = lists.observeLists().first()
            val checked =
                libraryId?.let { lists.listIdsForItem(it) } ?: all.filter { it.isDefault }.map { it.id }.toSet()
            picker.value = ListPickerState(
                title = metadata.title,
                metadata = metadata,
                itemId = libraryId,
                choices = all.map { ListChoice(it.id, it.name, it.id in checked) }
            )
        }
    }

    fun toggleList(listId: Long) = picker.update { it?.toggle(listId) }

    fun createList(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = lists.createList(name)
            picker.update { it?.copy(choices = it.choices + ListChoice(id, name.trim(), checked = true)) }
        }
    }

    fun saveListPicker() {
        val state = picker.value ?: return
        if (!state.canSave) return
        val selected = state.choices.filter { it.checked }.map { it.id }.toSet()
        picker.value = null
        viewModelScope.launch {
            val itemId = state.itemId
            val undo: suspend () -> Unit
            if (itemId == null) {
                val metadata = state.metadata ?: return@launch
                val newId = media.addToLibrary(metadata, selected)
                undo = { media.remove(newId) }
            } else {
                val before = lists.listIdsForItem(itemId)
                lists.setItemLists(itemId, selected)
                undo = { lists.setItemLists(itemId, before) }
            }
            messenger.post(
                AppMessage.Done(
                    text = {
                        it.resources.getQuantityString(R.plurals.search_saved_to_lists, selected.size, selected.size)
                    },
                    undo = undo
                )
            )
        }
    }

    fun dismissListPicker() {
        picker.value = null
    }

    private fun buildState(
        run: SearchRun,
        library: Map<MediaKey, Long>,
        adding: Set<MediaKey>,
        picker: ListPickerState?
    ): SearchUiState {
        val results = when (run) {
            SearchRun.Idle -> null
            is SearchRun.Loading -> run.previous
            is SearchRun.Done -> run.results
        }
        val rows = results?.items.orEmpty()
            .filter { it.type in types }
            .let { found -> shared?.let { ShareRules.rank(found, query.text.toString(), it) { m -> m } } ?: found }
            .map { ResultRow(it, library[it.key], it.key in adding) }
        val notices = (run as? SearchRun.Done)?.results?.failures?.let(::notices).orEmpty()
        val phase = when (run) {
            SearchRun.Idle -> SearchPhase.Idle

            is SearchRun.Loading -> SearchPhase.Loading

            is SearchRun.Done -> when {
                rows.isNotEmpty() -> SearchPhase.Results
                notices.isNotEmpty() && notices.all { it.kind == NoticeKind.OFFLINE } -> SearchPhase.Offline
                else -> SearchPhase.NoMatches
            }
        }
        return SearchUiState(
            phase = phase,
            rows = rows,
            notices = if (phase == SearchPhase.Offline) emptyList() else notices,
            listPicker = picker,
            mixedTypes = type == null
        )
    }

    companion object {
        const val TYPE_KEY = "type"
        const val DEBOUNCE_MS = 300L
        const val MIN_QUERY_LENGTH = 2
        private const val STOP_TIMEOUT_MS = 5_000L

        internal fun notices(failures: Map<Source, NetworkResult.Failure>): List<SourceNotice> =
            failures.map { (source, failure) ->
                SourceNotice(
                    source,
                    when (failure) {
                        NetworkResult.NetworkError -> NoticeKind.OFFLINE
                        NetworkResult.RateLimited -> NoticeKind.RATE_LIMITED
                        NetworkResult.AuthError -> NoticeKind.NOT_SET_UP
                        NetworkResult.NotFound -> NoticeKind.UNAVAILABLE
                    }
                )
            }
    }
}

/** Puts [mine] with the rest: each title shows once, and there's something to show from the first letters. */
private fun SearchUiState.with(mine: List<LibraryHit>): SearchUiState {
    if (mine.isEmpty()) return this
    val shown = mine.map { it.item.key }.toSet()
    return copy(
        mine = mine,
        rows = rows.filter { it.key !in shown },
        phase = when (phase) {
            // The search itself waits for a pause in typing.
            SearchPhase.Idle -> SearchPhase.Loading

            else -> phase
        }
    )
}

private fun ResultRow.isOn(platforms: Set<GamePlatform>) =
    platforms.isEmpty() || metadata.type != MediaType.GAME || metadata.platforms.any { it in platforms }

fun ListPickerState.toggle(listId: Long) =
    copy(choices = choices.map { if (it.id == listId) it.copy(checked = !it.checked) else it })
