package app.hammock.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.R
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.Status
import app.hammock.ui.components.ItemActions
import app.hammock.ui.detail.verbRes
import app.hammock.ui.search.ListPickerState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What the menu on a held poster does, on every screen. Each change can be undone. */
@HiltViewModel
class ItemMenuViewModel @Inject constructor(
    private val media: MediaRepository,
    private val undoable: UndoableActions,
    private val picker: ItemListPicker,
    private val messenger: AppMessenger
) : ViewModel() {
    val listPicker: StateFlow<ListPickerState?> get() = picker.state

    val actions = ItemActions(onStatus = ::setStatus, onLists = ::openLists, onRemove = ::remove)

    fun setStatus(item: MediaItem, status: Status) = launch {
        undoable.run(
            item.id,
            { c, _: Unit -> c.getString(R.string.undo_status, c.getString(status.verbRes(item.type))) }
        ) { media.setStatus(item.id, status) }
    }

    fun openLists(item: MediaItem) = launch { picker.open(item.id, item.title) }

    fun remove(item: MediaItem) = launch {
        media.remove(item.id)?.let { messenger.post(AppMessage.Removed(it)) }
    }

    fun toggleList(listId: Long) = picker.toggle(listId)

    fun createList(name: String) = launch { picker.createList(name) }

    fun saveLists() = launch { picker.save() }

    fun dismissLists() = picker.dismiss()

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
