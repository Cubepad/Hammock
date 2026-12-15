package app.hammock.ui.lists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.domain.model.ListEntry
import app.hammock.domain.model.ListSort
import app.hammock.domain.model.ListViewSettings
import app.hammock.domain.model.MediaList
import app.hammock.domain.rules.ListFilters
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ListDetailUiState(
    val loading: Boolean = true,
    val list: MediaList? = null,
    val settings: ListViewSettings = ListViewSettings(),
    val entries: List<ListEntry> = emptyList(),
    val totalCount: Int = 0,
    val genres: List<String> = emptyList()
) {
    /** The list was deleted (here or elsewhere); the screen should close. */
    val gone: Boolean get() = !loading && list == null
}

@HiltViewModel
class ListDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val lists: ListRepository,
    private val settingsRepository: ListSettingsRepository
) : ViewModel() {

    val listId: Long = requireNotNull(savedStateHandle.get<Long>(LIST_ID_KEY))

    val uiState: StateFlow<ListDetailUiState> = combine(
        lists.observeList(listId),
        lists.observeEntries(listId),
        settingsRepository.observe(listId)
    ) { list, entries, settings ->
        ListDetailUiState(
            loading = false,
            list = list,
            settings = settings,
            entries = ListFilters.apply(entries, settings),
            totalCount = entries.size,
            genres = ListFilters.availableGenres(entries).take(MAX_GENRES)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListDetailUiState())

    fun updateSettings(change: (ListViewSettings) -> ListViewSettings) {
        viewModelScope.launch { settingsRepository.update(listId, change) }
    }

    fun toggleGrid() = updateSettings { it.copy(grid = !it.grid) }

    fun setSort(sort: ListSort) = updateSettings { it.copy(sort = sort) }

    fun clearFilters() = updateSettings {
        it.copy(types = emptySet(), statuses = emptySet(), runtime = null, genre = null)
    }

    /** Saves a drag-to-reorder result. */
    fun saveOrder(itemIds: List<Long>) {
        viewModelScope.launch { lists.reorderItems(listId, itemIds) }
    }

    fun rename(name: String) {
        viewModelScope.launch { lists.renameList(listId, name) }
    }

    fun delete() {
        viewModelScope.launch {
            if (lists.deleteList(listId)) settingsRepository.clear(listId)
        }
    }

    companion object {
        const val LIST_ID_KEY = "listId"
        private const val MAX_GENRES = 16
    }
}
