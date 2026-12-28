package app.hibou.tracker.ui.sport.addset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.RecentAndFrequent
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.lastSets
import app.hibou.tracker.domain.sport.recentAndFrequent
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PickerData(
    val exercises: List<Exercise>,
    val groups: RecentAndFrequent,
    val lastSets: Map<String, WorkoutSet>,
)

class ExercisePickerViewModel(repository: SportRepository) : ViewModel() {
    val data = combine(repository.exercises, repository.sets) { exercises, sets ->
        val groups = recentAndFrequent(exercises, sets, Instant.now(), ZoneId.systemDefault())
        PickerData(exercises, groups, lastSets(sets))
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ExercisePickerViewModel((this[APPLICATION_KEY] as App).container.sportRepository)
            }
        }
    }
}
