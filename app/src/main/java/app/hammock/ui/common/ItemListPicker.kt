package app.hammock.ui.common

import app.hammock.R
import app.hammock.data.repository.ListRepository
import app.hammock.ui.search.ListChoice
import app.hammock.ui.search.ListPickerState
import app.hammock.ui.search.toggle
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/** The "Save to lists" sheet for something already in the library. Saving offers Undo. */
class ItemListPicker @Inject constructor(private val lists: ListRepository, private val messenger: AppMessenger) {
    val state = MutableStateFlow<ListPickerState?>(null)

    suspend fun open(itemId: Long, title: String) {
        lists.ensureDefaultList()
        val all = lists.observeLists().first()
        val checked = lists.listIdsForItem(itemId)
        state.value = ListPickerState(
            title = title,
            metadata = null,
            itemId = itemId,
            choices = all.map { ListChoice(it.id, it.name, it.id in checked) }
        )
    }

    fun toggle(listId: Long) = state.update { it?.toggle(listId) }

    suspend fun createList(name: String) {
        if (name.isBlank()) return
        val id = lists.createList(name)
        state.update { it?.copy(choices = it.choices + ListChoice(id, name.trim(), checked = true)) }
    }

    suspend fun save() {
        val picked = state.value ?: return
        val itemId = picked.itemId ?: return
        state.value = null
        val before = lists.listIdsForItem(itemId)
        val selected = picked.choices.filter { it.checked }.map { it.id }.toSet()
        if (selected == before) return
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

    fun dismiss() {
        state.value = null
    }
}
