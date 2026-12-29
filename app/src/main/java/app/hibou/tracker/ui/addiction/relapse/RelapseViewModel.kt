package app.hibou.tracker.ui.addiction.relapse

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
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.domain.addiction.Relapse
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.relapseTimeError
import java.time.Instant
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val ADDICTION_ID = "addictionId"
const val RELAPSE_ID = "relapseId"

/**
 * [relapse] is null if it is not there any more. [triggers] are the ones to offer, [marked] the ids of the
 * ones the relapse has already.
 */
data class RelapseForm(
    val relapse: Relapse?,
    val startAt: Instant,
    val times: List<Instant>,
    val triggers: List<Trigger>,
    val marked: Set<Long>,
)

/** The optional details of a relapse that is already saved. */
class RelapseViewModel(
    private val repository: AddictionRepository,
    addictionId: Long,
    private val relapseId: Long,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    /** Null while loading. */
    val form = combine(
        repository.addictions,
        repository.relapses(addictionId),
        repository.triggers(addictionId),
        repository.relapseTriggers(relapseId),
    ) { addictions, relapses, triggers, marked ->
        val addiction = addictions.find { it.id == addictionId }
        RelapseForm(
            relapse = relapses.find { it.id == relapseId },
            startAt = addiction?.startAt ?: Instant.EPOCH,
            times = relapses.map { it.at },
            triggers = triggers.filterNot { it.hidden },
            marked = marked,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Set once the details are in the database. */
    var saved by mutableStateOf(false)
        private set

    private var saving = false

    /** A null [time] leaves the time as it was saved. */
    fun timeError(time: Instant?): RelapseTimeError? {
        val form = form.value ?: return null
        val relapse = form.relapse ?: return null
        if (time == null) return null
        return relapseTimeError(time, form.startAt, form.times, now(), editing = relapse.at)
    }

    fun save(time: Instant?, note: String, triggerIds: Set<Long>) {
        val relapse = form.value?.relapse ?: return
        if (saving || timeError(time) != null) return
        saving = true
        viewModelScope.launch {
            repository.updateRelapse(relapseId, time ?: relapse.at, note.trim().ifEmpty { null }, triggerIds)
            saved = true
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as App).container
                val arguments = createSavedStateHandle()
                RelapseViewModel(
                    container.addictionRepository,
                    checkNotNull(arguments.get<String>(ADDICTION_ID)).toLong(),
                    checkNotNull(arguments.get<String>(RELAPSE_ID)).toLong(),
                )
            }
        }
    }
}
