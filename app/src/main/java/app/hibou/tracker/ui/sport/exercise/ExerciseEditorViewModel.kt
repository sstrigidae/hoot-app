package app.hibou.tracker.ui.sport.exercise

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
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.canSave
import kotlinx.coroutines.launch

internal const val EXERCISE_NAME = "name"

class ExerciseEditorViewModel(
    private val repository: SportRepository,
    val initialName: String,
) : ViewModel() {
    /** Set once the exercise is in the database. */
    var savedId by mutableStateOf<String?>(null)
        private set

    private var saving = false

    fun save(name: String, type: ExerciseType, zones: Map<MuscleZone, Involvement>) {
        if (saving || !canSave(name, zones)) return
        saving = true
        viewModelScope.launch { savedId = repository.addCustomExercise(name.trim(), type, zones) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ExerciseEditorViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    createSavedStateHandle().get<String>(EXERCISE_NAME).orEmpty(),
                )
            }
        }
    }
}
