package app.hammock.ui.detail

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.R
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Progress
import app.hammock.domain.model.Status
import app.hammock.domain.model.TvEpisode
import app.hammock.domain.rules.EpisodeRef
import app.hammock.domain.rules.ProgressRules
import app.hammock.domain.rules.ReleaseRules
import app.hammock.ui.common.AppMessage
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.common.UndoableActions
import app.hammock.ui.search.ListChoice
import app.hammock.ui.search.ListPickerState
import app.hammock.ui.search.toggle
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loading episodes from TMDB for a show that has none yet. */
enum class EpisodeSync { IDLE, SYNCING, FAILED }

data class ItemDetailUiState(
    val loading: Boolean = true,
    val item: MediaItem? = null,
    val progress: Progress? = null,
    /** Regular seasons only (no specials), in order. */
    val seasons: Map<Int, List<TvEpisode>> = emptyMap(),
    val nextEpisode: EpisodeRef? = null,
    val lists: List<MediaList> = emptyList(),
    val episodeSync: EpisodeSync = EpisodeSync.IDLE,
    val listPicker: ListPickerState? = null,
    /** Episode rows show stills (a setting that carries across shows). */
    val showStills: Boolean = false,
    /** Stills fetched so far, by season, then episode number. */
    val stills: Map<Int, Map<Int, String>> = emptyMap()
) {
    /** The item was removed; the screen should close. */
    val gone: Boolean get() = !loading && item == null

    val watchedEpisodes: Int get() = seasons.values.sumOf { eps -> eps.count { it.watched } }

    val totalEpisodes: Int get() = seasons.values.sumOf { it.size }
}

sealed interface DetailEvent {
    /** The item was removed; the app-level snackbar offers Undo. */
    data object Removed : DetailEvent
}

@OptIn(FlowPreview::class)
@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val media: MediaRepository,
    private val progressRepository: ProgressRepository,
    private val lists: ListRepository,
    private val messenger: AppMessenger,
    private val settings: SettingsRepository
) : ViewModel() {

    val itemId: Long = requireNotNull(savedStateHandle.get<Long>(ITEM_ID_KEY))

    /** Notes save on their own, shortly after typing stops. */
    val note = TextFieldState()
    val milestoneNote = TextFieldState()

    private val undoable = UndoableActions(progressRepository, messenger)
    private val sync = MutableStateFlow(EpisodeSync.IDLE)
    private val picker = MutableStateFlow<ListPickerState?>(null)
    private val events = Channel<DetailEvent>(Channel.BUFFERED)
    val eventFlow: Flow<DetailEvent> = events.receiveAsFlow()

    private val content = combine(
        media.observeItem(itemId),
        progressRepository.observeProgress(itemId),
        progressRepository.observeEpisodes(itemId),
        lists.observeListsForItem(itemId)
    ) { item, progress, episodes, memberOf ->
        val regular = episodes.filter { it.season > 0 }
        ItemDetailUiState(
            loading = false,
            item = item,
            progress = progress,
            seasons = regular.groupBy { it.season }.toSortedMap(),
            nextEpisode = ProgressRules.nextEpisode(
                regular.map { EpisodeRef(it.season, it.episode) },
                ProgressRules.lastWatched(regular.filter { it.watched }.map { EpisodeRef(it.season, it.episode) })
            ),
            lists = memberOf
        )
    }

    private val stills = MutableStateFlow<Map<Int, Map<Int, String>>>(emptyMap())
    private val loadingStills = mutableSetOf<Int>()

    val uiState: StateFlow<ItemDetailUiState> = combine(
        content,
        sync,
        picker,
        settings.episodeStills,
        stills
    ) { state, syncState, pickerState, showStills, stills ->
        state.copy(episodeSync = syncState, listPicker = pickerState, showStills = showStills, stills = stills)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ItemDetailUiState())

    init {
        viewModelScope.launch {
            val item = media.getItem(itemId) ?: return@launch
            note.setTextAndPlaceCursorAtEnd(item.note.orEmpty())
            progressRepository.observeProgress(itemId).first()?.milestoneNote?.let {
                milestoneNote.setTextAndPlaceCursorAtEnd(it)
            }
            launch { autosave(note) { media.setNote(itemId, it) } }
            launch { autosave(milestoneNote) { progressRepository.setMilestoneNote(itemId, it) } }
            // Games saved before lengths were fetched pick theirs up the first time they're opened.
            val missingLength = item.type == MediaType.GAME && item.runtimeMinutes == null &&
                item.releaseDate != null && ReleaseRules.isOut(item.releaseDate, LocalDate.now())
            media.refresh(itemId, force = missingLength)
            if (item.type == MediaType.TV &&
                progressRepository.observeEpisodes(itemId).first().isEmpty()
            ) {
                syncEpisodes()
            }
        }
    }

    private suspend fun autosave(state: TextFieldState, save: suspend (String?) -> Unit) {
        snapshotFlow { state.text.toString() }
            .distinctUntilChanged()
            .drop(1)
            .debounce(NOTE_DEBOUNCE_MS)
            .collect { save(it.takeIf(String::isNotBlank)) }
    }

    fun setShowStills(show: Boolean) = launch { settings.setEpisodeStills(show) }

    /** Fetches a season's stills once, when the list shows that season with stills on. */
    fun loadStills(season: Int) {
        if (season in stills.value || !loadingStills.add(season)) return
        viewModelScope.launch {
            val result = progressRepository.seasonStills(itemId, season)
            if (result is NetworkResult.Success) stills.update { it + (season to result.data) }
            loadingStills.remove(season)
        }
    }

    fun syncEpisodes() {
        if (sync.value == EpisodeSync.SYNCING) return
        viewModelScope.launch {
            sync.value = EpisodeSync.SYNCING
            val result = progressRepository.syncShow(itemId)
            sync.value = if (result is NetworkResult.Failure) EpisodeSync.FAILED else EpisodeSync.IDLE
        }
    }

    /** Status changes offer Undo, which also puts back any progress the change touched. */
    fun setStatus(status: Status) = launch {
        val type = uiState.value.item?.type ?: return@launch
        if (uiState.value.item?.status == status) return@launch
        undoable.run(itemId, { c, _: Unit -> c.getString(R.string.undo_status, c.getString(status.verbRes(type))) }) {
            media.setStatus(itemId, status)
        }
    }

    /** Tapping the current rating again clears it. */
    fun rate(stars: Int) = launch {
        val current = uiState.value.item?.rating
        media.setRating(itemId, if (current == stars) null else stars)
    }

    fun advanceEpisode() = launch {
        undoable.run<EpisodeRef>(itemId, { c, ref -> c.getString(R.string.undo_episode, ref.season, ref.episode) }) {
            progressRepository.advanceEpisode(itemId)
        }
    }

    /** Ticks a whole season on, or off when it's all watched already. */
    fun setSeasonWatched(season: Int, watched: Boolean) = launch {
        val text = if (watched) R.string.undo_season_on else R.string.undo_season_off
        undoable.run(itemId, { c, _: Unit -> c.getString(text, season) }) {
            progressRepository.setSeasonWatched(itemId, season, watched)
        }
    }

    fun setEpisodeWatched(season: Int, episode: Int, watched: Boolean) =
        launch { progressRepository.setEpisodeWatched(itemId, season, episode, watched) }

    fun markWatchedThrough(season: Int, episode: Int) = launch {
        undoable.run(itemId, { c, _: Unit -> c.getString(R.string.undo_through, season, episode) }) {
            progressRepository.markWatchedThrough(itemId, season, episode)
        }
    }

    fun setPage(page: Int) = launch { progressRepository.setPage(itemId, page) }

    fun stepPage(delta: Int) = launch { progressRepository.stepPage(itemId, delta) }

    fun setPercent(percent: Int) = launch { progressRepository.setPercent(itemId, percent) }

    fun setEndless(endless: Boolean) = launch { progressRepository.setEndless(itemId, endless) }

    fun setMovieWatched(watched: Boolean) = launch {
        val status = if (watched) Status.FINISHED else Status.WANT
        undoable.run(itemId, { c, _: Unit ->
            c.getString(R.string.undo_status, c.getString(status.verbRes(MediaType.MOVIE)))
        }) {
            progressRepository.setMovieWatched(itemId, watched)
        }
    }

    /**
     * Moves the finish to [date], keeping the time of day it had so titles finished the same day
     * stay in order. Today means now.
     */
    fun setFinishedDate(date: LocalDate) = launch {
        val item = uiState.value.item ?: return@launch
        val zone = ZoneId.systemDefault()
        val current = item.finishedAt ?: return@launch
        if (current.atZone(zone).toLocalDate() == date) return@launch
        val at = if (date == LocalDate.now(zone)) {
            Instant.now()
        } else {
            date.atTime(current.atZone(zone).toLocalTime()).atZone(zone).toInstant()
        }
        media.setFinishedAt(itemId, at)
    }

    fun openListPicker() = launch {
        lists.ensureDefaultList()
        val all = lists.observeLists().first()
        val checked = lists.listIdsForItem(itemId)
        picker.value = ListPickerState(
            title = uiState.value.item?.title.orEmpty(),
            metadata = null,
            itemId = itemId,
            choices = all.map { ListChoice(it.id, it.name, it.id in checked) }
        )
    }

    fun toggleList(listId: Long) = picker.update { it?.toggle(listId) }

    fun createList(name: String) {
        if (name.isBlank()) return
        launch {
            val id = lists.createList(name)
            picker.update { it?.copy(choices = it.choices + ListChoice(id, name.trim(), checked = true)) }
        }
    }

    fun saveListPicker() {
        val state = picker.value ?: return
        picker.value = null
        launch {
            val before = lists.listIdsForItem(itemId)
            val selected = state.choices.filter { it.checked }.map { it.id }.toSet()
            if (selected == before) return@launch
            lists.setItemLists(itemId, selected)
            messenger.post(
                AppMessage.Done(
                    text = {
                        it.resources.getQuantityString(R.plurals.search_saved_to_lists, selected.size, selected.size)
                    },
                    undo = { lists.setItemLists(itemId, before) }
                )
            )
        }
    }

    fun dismissListPicker() {
        picker.value = null
    }

    fun refresh() = launch { media.refresh(itemId, force = true) }

    fun remove() = launch {
        val removed = media.remove(itemId) ?: return@launch
        messenger.post(AppMessage.Removed(removed))
        events.send(DetailEvent.Removed)
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        const val ITEM_ID_KEY = "itemId"
        const val NOTE_DEBOUNCE_MS = 600L
    }
}
