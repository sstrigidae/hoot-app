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
import app.hibou.tracker.ui.sport.addset.EXERCISE_ID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal const val EXERCISE_NAME = "name"

/** What the editor shows before anything is changed. */
data class ExerciseDraft(
    val name: String,
    val type: ExerciseType = ExerciseType.WEIGHT_REPS,
    val zones: Map<MuscleZone, Involvement> = emptyMap(),
)

class ExerciseEditorViewModel(
    private val repository: SportRepository,
    initialName: String,
    /** The exercise that is edited, or null for a new one. */
    private val exerciseId: String? = null,
) : ViewModel() {
    val isNew = exerciseId == null

    /** Null while the edited exercise is being read. */
    var initial by mutableStateOf(if (isNew) ExerciseDraft(initialName) else null)
        private set

    /** The edited exercise is not there, as with a restored screen of a deleted one. */
    var missing by mutableStateOf(false)
        private set

    /** The exercise has sets, so its name and type stay. Set before [initial]. */
    var zonesOnly by mutableStateOf(false)
        private set

    init {
        if (exerciseId != null) {
            viewModelScope.launch {
                zonesOnly = repository.sets.first().any { it.exerciseId == exerciseId }
                initial = repository.customExercises.first()
                    .find { it.id == exerciseId }
                    ?.let { ExerciseDraft(it.nameEn, it.type, it.zones) }
                missing = initial == null
            }
        }
    }

    /** Set once the exercise is in the database. */
    var savedId by mutableStateOf<String?>(null)
        private set

    private var saving = false

    fun save(name: String, type: ExerciseType, zones: Map<MuscleZone, Involvement>) {
        if (saving || !canSave(name, zones)) return
        saving = true
        viewModelScope.launch {
            savedId = if (exerciseId == null) {
                repository.addCustomExercise(name.trim(), type, zones)
            } else {
                // A refused change is not offered by any screen; the editor just closes then.
                repository.updateCustomExercise(exerciseId, name.trim(), type, zones)
                exerciseId
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val arguments = createSavedStateHandle()
                ExerciseEditorViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    arguments.get<String>(EXERCISE_NAME).orEmpty(),
                    arguments[EXERCISE_ID],
                )
            }
        }
    }
}
