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
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val UNDO_MILLIS = 5_000L

class EditSetViewModel(
    private val repository: SportRepository,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    /** The set that can still be brought back. */
    var deleted by mutableStateOf<WorkoutSet?>(null)
        private set

    private var restoring by mutableStateOf(false)

    /** From a deletion until its undo has run out or the set is back. */
    val undoPending get() = deleted != null || restoring

    private var undoTimeout: Job? = null

    /** A set's own time is accepted even if the clock has since been turned back. */
    fun isInFuture(original: WorkoutSet, at: Instant) = at != original.at && at > now()

    fun save(exercise: Exercise, original: WorkoutSet, texts: Map<SetField, CharSequence>, at: Instant = original.at) {
        if (isInFuture(original, at)) return
        val changed = typedSet(exercise, texts, at)?.copy(id = original.id) ?: return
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
        restoring = true
        viewModelScope.launch {
            // With its old id, so the restored set is the same in every way.
            repository.restoreSet(set)
            restoring = false
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                EditSetViewModel((this[APPLICATION_KEY] as App).container.sportRepository)
            }
        }
    }
}
