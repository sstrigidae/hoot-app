package app.hibou.tracker.ui.sport.addset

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
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.domain.sport.isEditable
import app.hibou.tracker.domain.sport.isRecord
import app.hibou.tracker.domain.sport.milestoneReached
import app.hibou.tracker.domain.sport.typedSet
import app.hibou.tracker.ui.common.Haptic
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val EXERCISE_ID = "exerciseId"

private const val DOUBLE_TAP_MILLIS = 500L
private const val MARK_MILLIS = 3_000L
private const val FLASH_MILLIS = 900L

/** What a just added set is praised for: a record, a number of training days or both. */
data class SetMark(val setId: Long, val record: Boolean, val milestone: Int?)

data class AddSetData(
    val exercise: Exercise,
    /** The latest set of this exercise on any day. */
    val last: WorkoutSet?,
    /** Newest first. */
    val today: List<WorkoutSet>,
) {
    val editable get() = exercise.isEditable(hasSets = last != null)
}

class AddSetViewModel(
    private val repository: SportRepository,
    exerciseId: String,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    val data = combine(repository.exercises, repository.sets) { exercises, sets ->
        val zone = ZoneId.systemDefault()
        val own = sets.filter { it.exerciseId == exerciseId }
        val day = dayOf(now(), zone)
        missing = exercises.none { it.id == exerciseId }
        exercises.find { it.id == exerciseId }?.let { exercise ->
            AddSetData(exercise, own.lastOrNull(), own.filter { dayOf(it.at, zone) == day }.asReversed())
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The exercise is not there, as with a restored screen of a deleted one. */
    var missing by mutableStateOf(false)
        private set

    /** True for a moment after adding or after the edit panel closes, so a double tap adds no extra set. */
    var justAdded by mutableStateOf(false)
        private set

    var mark by mutableStateOf<SetMark?>(null)
        private set

    /** The vibration the screen still owes for a saved set. */
    var haptic by mutableStateOf<Haptic?>(null)
        private set

    /** True for a moment after a set is saved, while the trained muscles are shown. */
    var flash by mutableStateOf(false)
        private set

    private var unblock: Job? = null

    private var flashTimeout: Job? = null

    private var markTimeout: Job? = null

    private var editing = false

    fun edit() {
        editing = true
    }

    /** "Save" in the editor is where "Add set" appears, so a double tap there must add nothing. */
    fun onStart() {
        if (!editing) return
        editing = false
        ignoreTaps()
    }

    fun add(exercise: Exercise, texts: Map<SetField, CharSequence>) {
        if (justAdded) return
        val set = typedSet(exercise, texts, now()) ?: return
        ignoreTaps()
        viewModelScope.launch {
            // Leaving the screen right after the tap must not lose the set.
            val id = withContext(NonCancellable) { repository.addSet(set) }
            val earlier = repository.sets.first().filter { it.id < id }
            val record = isRecord(exercise.type, earlier.filter { it.exerciseId == set.exerciseId }, set)
            val milestone = milestoneReached(earlier, set, ZoneId.systemDefault())
            haptic = if (record) Haptic.RECORD else Haptic.SET_ADDED
            if (exercise.zones.isNotEmpty()) flashMuscles()
            if (record || milestone != null) show(SetMark(id, record, milestone))
        }
    }

    fun hapticDone() {
        haptic = null
    }

    /** A later set without a mark does not cut this one short. */
    private fun show(new: SetMark) {
        mark = new
        markTimeout?.cancel()
        markTimeout = viewModelScope.launch {
            delay(MARK_MILLIS)
            mark = null
        }
    }

    private fun flashMuscles() {
        flash = true
        flashTimeout?.cancel()
        flashTimeout = viewModelScope.launch {
            delay(FLASH_MILLIS)
            flash = false
        }
    }

    /** The closing edit panel uncovers "Add set" under the finger. */
    fun ignoreTaps() {
        justAdded = true
        unblock?.cancel()
        unblock = viewModelScope.launch {
            delay(DOUBLE_TAP_MILLIS)
            justAdded = false
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                AddSetViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    checkNotNull(createSavedStateHandle()[EXERCISE_ID]),
                )
            }
        }
    }
}
