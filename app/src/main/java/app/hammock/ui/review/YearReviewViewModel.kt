package app.hammock.ui.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.rules.HistoryRules
import app.hammock.domain.rules.YearReview
import app.hammock.domain.rules.YearReviewRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class YearReviewUiState(val loading: Boolean = true, val review: YearReview? = null)

/** The year in review for the year in the route. */
@HiltViewModel
class YearReviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    media: MediaRepository,
    clock: Clock
) : ViewModel() {
    private val year: Int = requireNotNull(savedStateHandle.get<Int>(YEAR_KEY))

    val uiState: StateFlow<YearReviewUiState> = media.observeFinished().map { items ->
        val today = LocalDate.now(clock)
        val history = HistoryRules.build(items, clock.zone, year, today)
        // With nothing left in this year, History falls back to another; that isn't this review.
        YearReviewUiState(
            loading = false,
            review = history.takeIf { it.year == year }?.let { YearReviewRules.build(it, today) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), YearReviewUiState())

    companion object {
        const val YEAR_KEY = "year"
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
