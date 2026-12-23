package app.hammock.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.remote.getOrNull
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.TitleExtras
import app.hammock.domain.rules.SeriesRules
import app.hammock.ui.search.ResultRow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TitleExtrasUiState(
    /** The source's audience score, out of 10. */
    val score: Double? = null,
    /** "More like this", each marked when it's already in the library. */
    val similar: List<ResultRow> = emptyList(),
    /** Who made it, each with a page of its own. Movies and shows only. */
    val makers: List<Maker> = emptyList(),
    /** The next movie in the series that isn't finished yet. */
    val next: ResultRow? = null
)

/**
 * The audience score, makers and "More like this" for an item page, whether the title is saved (the route
 * has its library id) or not (the route names its source). These are extras: when they can't be
 * fetched the page simply goes without.
 */
@HiltViewModel
class TitleExtrasViewModel @Inject constructor(savedStateHandle: SavedStateHandle, media: MediaRepository) :
    ViewModel() {

    private val extras = MutableStateFlow(TitleExtras())
    private var key: MediaKey? = null

    val uiState: StateFlow<TitleExtrasUiState> =
        combine(extras, media.observeLibraryKeys(), media.observeFinished()) { extras, library, finished ->
            TitleExtrasUiState(
                score = extras.score,
                similar = extras.similar.map { ResultRow(it, library[it.key], adding = false) },
                makers = extras.makers,
                next = key?.let { SeriesRules.next(extras.series, it, finished.mapTo(HashSet()) { item -> item.key }) }
                    ?.let { ResultRow(it, library[it.key], adding = false) }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TitleExtrasUiState())

    init {
        viewModelScope.launch {
            val itemId = savedStateHandle.get<Long>(ItemDetailViewModel.ITEM_ID_KEY)
            val target = if (itemId != null) {
                media.getItem(itemId)?.key
            } else {
                MediaKey(
                    MediaType.valueOf(requireNotNull(savedStateHandle.get<String>(TitleViewModel.TYPE_KEY))),
                    Source.valueOf(requireNotNull(savedStateHandle.get<String>(TitleViewModel.SOURCE_KEY))),
                    requireNotNull(savedStateHandle.get<String>(TitleViewModel.EXTERNAL_ID_KEY))
                )
            }
            key = target
            target?.let { media.extras(it).getOrNull() }?.let { extras.value = it }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
