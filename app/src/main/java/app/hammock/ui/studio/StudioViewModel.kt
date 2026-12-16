package app.hammock.ui.studio

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MakerKind
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.ui.search.NoticeKind
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A studio's movies or its shows, as far as they have been loaded. */
data class Works(
    val rows: List<ResultRow> = emptyList(),
    val total: Int = 0,
    val loading: Boolean = true,
    val hasMore: Boolean = false,
    /** Why the last page couldn't be loaded; what came before it stays. */
    val failure: NoticeKind? = null
) {
    val nothingThere: Boolean get() = !loading && failure == null && rows.isEmpty()
}

data class StudioUiState(
    val name: String,
    val selected: MediaType,
    val works: Map<MediaType, Works>,
    /** True until the first page of everything is in, so the switch doesn't appear late. */
    val opening: Boolean = true
) {
    val shown: Works get() = works.getValue(selected)

    /** What the switch offers; a kind this studio has never made is left out. */
    val types: List<MediaType> get() = works.filterValues { !it.nothingThere }.keys.toList()
}

/**
 * Everything by one studio, or on one network, most popular first. Studios have movies and shows;
 * networks only have shows. Opens on the kind of title it was opened from.
 */
@HiltViewModel
class StudioViewModel @Inject constructor(savedStateHandle: SavedStateHandle, private val media: MediaRepository) :
    ViewModel() {

    private val maker = Maker(
        id = requireNotNull(savedStateHandle.get<Long>(ID_KEY)),
        name = requireNotNull(savedStateHandle.get<String>(NAME_KEY)),
        kind = MakerKind.valueOf(requireNotNull(savedStateHandle.get<String>(KIND_KEY)))
    )

    private data class Loaded(
        val titles: List<MediaMetadata> = emptyList(),
        val total: Int = 0,
        val page: Int = 0,
        val hasMore: Boolean = true,
        val loading: Boolean = false,
        val failure: NoticeKind? = null
    )

    private val types = when (maker.kind) {
        MakerKind.NETWORK -> listOf(MediaType.TV)
        MakerKind.STUDIO -> listOf(MediaType.MOVIE, MediaType.TV)
    }
    private val selected = MutableStateFlow(
        MediaType.valueOf(requireNotNull(savedStateHandle.get<String>(TYPE_KEY))).takeIf { it in types }
            ?: types.first()
    )
    private val loaded = MutableStateFlow(types.associateWith { Loaded() })

    val uiState: StateFlow<StudioUiState> =
        combine(loaded, selected, media.observeLibraryKeys()) { loaded, selected, library ->
            val works = loaded.mapValues { (_, it) ->
                Works(
                    rows = it.titles.map { title -> ResultRow(title, library[title.key], adding = false) },
                    total = it.total,
                    loading = it.loading,
                    hasMore = it.hasMore,
                    failure = it.failure
                )
            }
            StudioUiState(
                name = maker.name,
                selected = selected.takeUnless { works.getValue(it).nothingThere }
                    ?: works.entries.firstOrNull { !it.value.nothingThere }?.key
                    ?: selected,
                works = works,
                opening = loaded.values.any { it.page == 0 && it.failure == null }
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            StudioUiState(maker.name, selected.value, types.associateWith { Works() })
        )

    init {
        types.forEach(::loadMore)
    }

    fun select(type: MediaType) {
        selected.value = type
    }

    /** The next page of one kind, for scrolling near the end and for trying again after a failure. */
    fun loadMore(type: MediaType) {
        val before = loaded.value.getValue(type)
        if (before.loading || !before.hasMore) return
        change(type) { it.copy(loading = true, failure = null) }
        viewModelScope.launch {
            when (val result = media.works(maker, type, before.page + 1)) {
                is NetworkResult.Success -> change(type) {
                    it.copy(
                        // The order can shift between pages, so a title may come round twice.
                        titles = (it.titles + result.data.titles).distinctBy { title -> title.key },
                        total = result.data.total,
                        page = result.data.page,
                        hasMore = result.data.hasMore,
                        loading = false
                    )
                }

                is NetworkResult.Failure -> change(type) {
                    it.copy(
                        loading = false,
                        failure = SearchViewModel.notices(mapOf(Source.TMDB to result)).single().kind
                    )
                }
            }
        }
    }

    private fun change(type: MediaType, how: (Loaded) -> Loaded) =
        loaded.update { it + (type to how(it.getValue(type))) }

    companion object {
        const val ID_KEY = "id"
        const val NAME_KEY = "name"
        const val KIND_KEY = "kind"
        const val TYPE_KEY = "type"
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
