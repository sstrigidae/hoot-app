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
import app.hibou.tracker.ui.sport.today.dayWorkouts
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

/** The navigation argument: an ISO date. */
const val DAY_DATE = "date"

class DayViewModel(repository: SportRepository, state: SavedStateHandle) : ViewModel() {
    val date: LocalDate = LocalDate.parse(checkNotNull(state[DAY_DATE]))

    private val stored = combine(repository.exercises, repository.sets) { exercises, sets ->
        dayWorkouts(exercises, sets, date, ZoneId.systemDefault())
    }

    /** The workouts of the [date], newest first. Null while loading. */
    val workouts = stored.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether there is nothing left to show or to bring back. */
    // Read anew: the [workouts] can still be behind an undo.
    suspend fun isOver(undoPending: Boolean) = !undoPending && stored.first().isEmpty()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                DayViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
