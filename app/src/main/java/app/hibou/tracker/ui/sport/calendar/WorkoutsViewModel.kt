package app.hibou.tracker.ui.sport.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.ui.sport.today.workoutDays
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class WorkoutsViewModel(repository: SportRepository) : ViewModel() {
    /** Every day with sets, newest first. Null while loading. */
    val days = combine(repository.exercises, repository.sets) { exercises, sets ->
        workoutDays(exercises, sets, ZoneId.systemDefault())
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                WorkoutsViewModel((this[APPLICATION_KEY] as App).container.sportRepository)
            }
        }
    }
}
