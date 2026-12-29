package app.hibou.tracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.isEditable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class OwnExercise(val exercise: Exercise, val editable: Boolean)

class CustomExercisesViewModel(repository: SportRepository) : ViewModel() {
    /** Null while loading. */
    val exercises = combine(repository.customExercises, repository.sets) { exercises, sets ->
        val used = sets.mapTo(mutableSetOf()) { it.exerciseId }
        exercises.map { OwnExercise(it, it.isEditable(hasSets = it.id in used)) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                CustomExercisesViewModel((this[APPLICATION_KEY] as App).container.sportRepository)
            }
        }
    }
}
