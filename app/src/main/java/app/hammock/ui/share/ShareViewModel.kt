package app.hammock.ui.share

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.remote.NetworkResult
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.rules.ShareRules
import app.hammock.domain.rules.SharedTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The exact title a shared link points to; [libraryId] is set when it is already saved. */
data class ShareTarget(val metadata: MediaMetadata, val libraryId: Long?)

data class ShareUiState(
    /** Still working out which title was shared. */
    val looking: Boolean = true,
    val shared: SharedTitle = SharedTitle(emptyList()),
    /** The title that found the best match; null when the share never named one. */
    val title: String? = null,
    /** Other titles it could have been, offered unless [title] was matched exactly. */
    val alternatives: List<String> = emptyList(),
    /** Set when the link names one exact title, so its page can open straight away. */
    val target: ShareTarget? = null
)

/**
 * Works out which title another app shared. A TMDB or Open Library link names it exactly;
 * otherwise each title [ShareRules] finds in the words is searched for, likeliest first, until one
 * comes back by the same name. The shared link itself is never opened.
 */
@HiltViewModel
class ShareViewModel @Inject constructor(savedStateHandle: SavedStateHandle, private val media: MediaRepository) :
    ViewModel() {
    private val state = MutableStateFlow(ShareUiState())
    val uiState: StateFlow<ShareUiState> = state.asStateFlow()

    init {
        val shared = ShareRules.read(savedStateHandle[TEXT_KEY], savedStateHandle[SUBJECT_KEY])
        viewModelScope.launch { state.value = find(shared) }
    }

    private suspend fun find(shared: SharedTitle): ShareUiState {
        shared.link?.let { key -> target(key) }?.let { return ShareUiState(shared = shared, target = it) }
        var best: String? = null
        var bestScore = 0
        for (candidate in shared.candidates) {
            val results = media.search(candidate)
            val score = results.items.maxOfOrNull { ShareRules.score(it.title, candidate) } ?: 0
            if (score > bestScore) {
                best = candidate
                bestScore = score
            }
            val offline = results.items.isEmpty() && results.failures.values.any { it == NetworkResult.NetworkError }
            if (score == ShareRules.SAME || offline) break
        }
        val title = best ?: shared.candidates.firstOrNull()
        return ShareUiState(
            looking = false,
            shared = shared,
            title = title,
            alternatives = if (bestScore == ShareRules.SAME &&
                !shared.guessed
            ) {
                emptyList()
            } else {
                shared.candidates.filter { it != title }
            }
        )
    }

    private suspend fun target(key: MediaKey): ShareTarget? {
        val known = MediaMetadata(key.type, key.source, key.externalId, title = "")
        media.observeLibraryKeys().first()[key]?.let { return ShareTarget(known, it) }
        return (media.details(known) as? NetworkResult.Success)?.data
            ?.takeIf { it.title.isNotBlank() }
            ?.let { ShareTarget(it, libraryId = null) }
    }

    companion object {
        const val TEXT_KEY = "text"
        const val SUBJECT_KEY = "subject"
    }
}
