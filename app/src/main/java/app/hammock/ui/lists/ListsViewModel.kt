package app.hammock.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.domain.model.MediaListSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ListsUiState(val loading: Boolean = true, val lists: List<MediaListSummary> = emptyList())

@HiltViewModel
class ListsViewModel @Inject constructor(
    private val lists: ListRepository,
    private val settings: ListSettingsRepository
) : ViewModel() {

    val uiState: StateFlow<ListsUiState> = lists.observeSummaries()
        .map { ListsUiState(loading = false, lists = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListsUiState())

    init {
        // The default list always exists, so the screen is never empty of lists.
        viewModelScope.launch { lists.ensureDefaultList() }
    }

    fun createList(name: String, onCreated: (Long) -> Unit = {}) {
        if (name.isBlank()) return
        viewModelScope.launch { onCreated(lists.createList(name)) }
    }

    fun rename(listId: Long, name: String) {
        viewModelScope.launch { lists.renameList(listId, name) }
    }

    fun delete(listId: Long) {
        viewModelScope.launch { if (lists.deleteList(listId)) settings.clear(listId) }
    }

    /** Swaps a list with the one [by] places away: -1 is earlier, 1 is later. */
    fun move(listId: Long, by: Int) {
        val order = uiState.value.lists.map { it.list.id }.toMutableList()
        val from = order.indexOf(listId)
        val to = from + by
        if (from < 0 || to !in order.indices) return
        order.add(to, order.removeAt(from))
        viewModelScope.launch { lists.reorderLists(order) }
    }
}
