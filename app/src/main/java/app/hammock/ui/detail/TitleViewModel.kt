package app.hammock.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.ui.search.ListChoice
import app.hammock.ui.search.ListPickerState
import app.hammock.ui.search.NoticeKind
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.search.toggle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TitleUiState(
    val metadata: MediaMetadata,
    val loadingDetails: Boolean = true,
    /** Why details couldn't be loaded; the page still shows what it already knows. */
    val failure: NoticeKind? = null,
    /** Set once the title is in the library: the screen then opens the full item page. */
    val libraryId: Long? = null,
    val adding: Boolean = false,
    val listPicker: ListPickerState? = null
)

/**
 * The page for a title that isn't in the library yet (a search result or a popular title). It
 * shows what the source knows about it, and saving it turns the page into the item's own page.
 */
@HiltViewModel
class TitleViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val media: MediaRepository,
    private val lists: ListRepository
) : ViewModel() {

    private val initial = MediaMetadata(
        type = MediaType.valueOf(requireNotNull(savedStateHandle.get<String>(TYPE_KEY))),
        source = Source.valueOf(requireNotNull(savedStateHandle.get<String>(SOURCE_KEY))),
        externalId = requireNotNull(savedStateHandle.get<String>(EXTERNAL_ID_KEY)),
        title = savedStateHandle.get<String>(TITLE_KEY).orEmpty(),
        subtitle = savedStateHandle.get<String>(SUBTITLE_KEY),
        year = savedStateHandle.get<String>(YEAR_KEY)?.toIntOrNull(),
        imageRef = savedStateHandle.get<String>(IMAGE_KEY)
    )

    private val details = MutableStateFlow(TitleUiState(initial))
    private val picker = MutableStateFlow<ListPickerState?>(null)

    val uiState: StateFlow<TitleUiState> = combine(
        details,
        media.observeLibraryKeys().map { it[initial.key] },
        picker
    ) { state, libraryId, picker -> state.copy(libraryId = libraryId, listPicker = picker) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TitleUiState(initial))

    init {
        load()
    }

    fun load() {
        details.update { it.copy(loadingDetails = true, failure = null) }
        viewModelScope.launch {
            when (val result = media.details(initial)) {
                is NetworkResult.Success -> details.update { it.copy(metadata = result.data, loadingDetails = false) }

                is NetworkResult.Failure -> details.update {
                    it.copy(
                        loadingDetails = false,
                        failure = SearchViewModel.notices(mapOf(initial.source to result)).single().kind
                    )
                }
            }
        }
    }

    /** Saves to Want to; the library id that follows opens the full page. */
    fun add(status: Status = Status.WANT) {
        if (details.value.adding) return
        details.update { it.copy(adding = true) }
        viewModelScope.launch {
            try {
                media.addToLibrary(details.value.metadata, status = status)
            } finally {
                details.update { it.copy(adding = false) }
            }
        }
    }

    fun openListPicker() {
        viewModelScope.launch {
            lists.ensureDefaultList()
            val all = lists.observeLists().first()
            picker.value = ListPickerState(
                title = details.value.metadata.title,
                metadata = details.value.metadata,
                itemId = null,
                choices = all.map { ListChoice(it.id, it.name, it.isDefault) }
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
        picker.value = null
        viewModelScope.launch {
            media.addToLibrary(details.value.metadata, state.choices.filter { it.checked }.map { it.id }.toSet())
        }
    }

    fun dismissListPicker() {
        picker.value = null
    }

    companion object {
        const val TYPE_KEY = "type"
        const val SOURCE_KEY = "source"
        const val EXTERNAL_ID_KEY = "externalId"
        const val TITLE_KEY = "title"
        const val SUBTITLE_KEY = "subtitle"
        const val YEAR_KEY = "year"
        const val IMAGE_KEY = "imageRef"
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
