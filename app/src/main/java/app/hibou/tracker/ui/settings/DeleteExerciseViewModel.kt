package app.hibou.tracker.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.ui.sport.addset.EXERCISE_ID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeleteExerciseData(val exercise: Exercise, val setCount: Int) {
    /** The name has to be typed, ignoring case and the spaces around it. */
    fun confirmedBy(typed: CharSequence) = typed.toString().trim().equals(exercise.nameEn.trim(), ignoreCase = true)
}

class DeleteExerciseViewModel(
    private val repository: SportRepository,
    private val exerciseId: String,
) : ViewModel() {
    /** The exercise is not there, and it is not this screen that has just deleted it. */
    var missing by mutableStateOf(false)
        private set

    var deleting by mutableStateOf(false)
        private set

    /** Set once the exercise is out of the database. */
    var deleted by mutableStateOf(false)
        private set

    /** Null while loading. Keeps the last value after the deletion, for the closing screen. */
    val data = combine(repository.customExercises, repository.sets) { exercises, sets ->
        val exercise = exercises.find { it.id == exerciseId }
        missing = exercise == null && !deleting
        // While deleting, the sets can go before the exercise does; "no sets" must not flash then.
        exercise?.takeUnless { deleting }
            ?.let { DeleteExerciseData(it, sets.count { set -> set.exerciseId == exerciseId }) }
    }
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(typed: CharSequence) {
        if (deleting || data.value?.confirmedBy(typed) != true) return
        deleting = true
        viewModelScope.launch {
            // Leaving the screen right after the tap must not leave the decision half done.
            withContext(NonCancellable) { repository.deleteCustomExercise(exerciseId) }
            deleted = true
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                DeleteExerciseViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    checkNotNull(createSavedStateHandle()[EXERCISE_ID]),
                )
            }
        }
    }
}
