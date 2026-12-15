package app.hammock.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.rules.History
import app.hammock.domain.rules.HistoryRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HistoryUiState(
    val loading: Boolean = true,
    val history: History? = null,
    val today: LocalDate = LocalDate.now()
) {
    val isEmpty: Boolean get() = !loading && (history == null || history.summary.total == 0)
}

/** History: what was finished, a year at a time, with that year's totals. */
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    media: MediaRepository,
    private val clock: Clock
) : ViewModel() {
    private val selectedYear = savedStateHandle.getStateFlow<Int?>(YEAR_KEY, null)

    val uiState: StateFlow<HistoryUiState> = combine(media.observeFinished(), selectedYear) { items, year ->
        val today = LocalDate.now(clock)
        HistoryUiState(
            loading = false,
            history = HistoryRules.build(items, clock.zone, year, today),
            today = today
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun selectYear(year: Int) {
        savedStateHandle[YEAR_KEY] = year
    }

    private companion object {
        const val YEAR_KEY = "year"
    }
}
