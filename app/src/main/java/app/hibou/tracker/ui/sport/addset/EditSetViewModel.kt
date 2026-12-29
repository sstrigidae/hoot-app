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
    /** The sets that can still be brought back, of the last deletion. */
    var deleted by mutableStateOf<List<WorkoutSet>>(emptyList())
        private set

    private var undoTimeout: Job? = null

    /** A set's own time is accepted even if the clock has since been turned back. */
    fun isInFuture(original: WorkoutSet, at: Instant) = at != original.at && at > now()

    fun save(exercise: Exercise, original: WorkoutSet, texts: Map<SetField, CharSequence>, at: Instant = original.at) {
        if (isInFuture(original, at)) return
        val changed = typedSet(exercise, texts, at)?.copy(id = original.id) ?: return
        viewModelScope.launch { repository.updateSet(changed) }
    }

    fun delete(set: WorkoutSet) = delete(listOf(set))

    fun delete(sets: List<WorkoutSet>) {
        deleted = sets
        undoTimeout?.cancel()
        undoTimeout = viewModelScope.launch {
            delay(UNDO_MILLIS)
            deleted = emptyList()
        }
        viewModelScope.launch { repository.deleteSets(sets) }
    }

    /** The undo lives only on the screen of the deletion. */
    fun forget() {
        deleted = emptyList()
        undoTimeout?.cancel()
    }

    fun undo() {
        val sets = deleted.ifEmpty { return }
        deleted = emptyList()
        undoTimeout?.cancel()
        // With their old ids, so the restored sets are the same in every way.
        viewModelScope.launch { repository.restoreSets(sets) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                EditSetViewModel((this[APPLICATION_KEY] as App).container.sportRepository)
            }
        }
    }
}
