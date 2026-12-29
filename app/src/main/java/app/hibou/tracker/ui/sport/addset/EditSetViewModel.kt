package app.hibou.tracker.ui.sport.addset

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.typedSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val UNDO_MILLIS = 5_000L

class EditSetViewModel(private val repository: SportRepository) : ViewModel() {
    /** The set that can still be brought back. */
    var deleted by mutableStateOf<WorkoutSet?>(null)
        private set

    private var undoTimeout: Job? = null

    /** Changes the values of [original]; it keeps its time. */
    fun save(exercise: Exercise, original: WorkoutSet, texts: Map<SetField, CharSequence>) {
        val changed = typedSet(exercise, texts, original.at)?.copy(id = original.id) ?: return
        viewModelScope.launch { repository.updateSet(changed) }
    }

    fun delete(set: WorkoutSet) {
        deleted = set
        undoTimeout?.cancel()
        undoTimeout = viewModelScope.launch {
            delay(UNDO_MILLIS)
            deleted = null
        }
        viewModelScope.launch { repository.deleteSet(set) }
    }

    /** The undo lives only on the screen of the deletion. */
    fun forget() {
        deleted = null
        undoTimeout?.cancel()
    }

    fun undo() {
        val set = deleted ?: return
        deleted = null
        undoTimeout?.cancel()
        // With its old id, so the restored set is the same in every way.
        viewModelScope.launch { repository.restoreSet(set) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                EditSetViewModel((this[APPLICATION_KEY] as App).container.sportRepository)
            }
        }
    }
}
