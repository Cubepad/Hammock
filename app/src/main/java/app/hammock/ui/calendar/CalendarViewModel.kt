package app.hammock.ui.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.rules.Upcoming
import app.hammock.domain.rules.UpcomingRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CalendarUiState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val upcoming: Upcoming = Upcoming(listOf(YearMonth.from(today)), emptyList()),
    /** The month on show, always one of [Upcoming.months]. */
    val month: YearMonth = YearMonth.from(today)
) {
    val isEmpty: Boolean get() = !loading && upcoming.isEmpty
    val previousMonth: YearMonth? get() = upcoming.months.lastOrNull { it.isBefore(month) }
    val nextMonth: YearMonth? get() = upcoming.months.firstOrNull { it.isAfter(month) }
}

/**
 * The release calendar: titles in the library that aren't out yet and new episodes of shows in
 * it, a month at a time from this month on.
 */
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    media: MediaRepository,
    progress: ProgressRepository,
    clock: Clock
) : ViewModel() {
    private val today = LocalDate.now(clock)
    private val selectedMonth = savedStateHandle.getStateFlow<String?>(MONTH_KEY, null)

    val uiState: StateFlow<CalendarUiState> = combine(
        media.observeLibrary(),
        progress.observeAiringFrom(today),
        selectedMonth
    ) { items, episodes, month ->
        val upcoming = UpcomingRules.build(items, episodes, today)
        val chosen = month?.let(YearMonth::parse)?.takeIf { it in upcoming.months }
        CalendarUiState(
            loading = false,
            today = today,
            upcoming = upcoming,
            month = chosen ?: upcoming.days.firstOrNull()?.let { YearMonth.from(it.date) } ?: YearMonth.from(today)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState(today = today))

    fun showMonth(month: YearMonth) {
        savedStateHandle[MONTH_KEY] = month.toString()
    }

    private companion object {
        const val MONTH_KEY = "month"
    }
}
