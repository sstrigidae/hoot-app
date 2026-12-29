package app.hibou.tracker.ui.sport.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.dayOf
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val MONTH = "month"

data class CalendarData(
    val month: YearMonth,
    /** Every day with sets, of all months. */
    val days: Set<LocalDate>,
    val canGoNext: Boolean,
)

class CalendarViewModel(
    repository: SportRepository,
    private val state: SavedStateHandle,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val refreshes = MutableStateFlow(0)

    /** Null while loading. */
    val data = combine(repository.sets, state.getStateFlow<YearMonth?>(MONTH, null), refreshes) { sets, chosen, _ ->
        val zone = ZoneId.systemDefault()
        val current = currentMonth()
        val month = chosen ?: current
        CalendarData(month, sets.mapTo(mutableSetOf()) { dayOf(it.at, zone) }, month < current)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The month can change while the screen is away, with no change in the database. */
    fun refresh() = refreshes.update { it + 1 }

    /** Moves by [months], never past the current month. */
    fun shiftMonth(months: Long) {
        val current = currentMonth()
        val month = (state.get<YearMonth>(MONTH) ?: current).plusMonths(months)
        // No choice means the current month, also after it changes.
        state[MONTH] = month.takeIf { it < current }
    }

    private fun currentMonth() = YearMonth.from(dayOf(now(), ZoneId.systemDefault()))

    companion object {
        val Factory = viewModelFactory {
            initializer {
                CalendarViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
