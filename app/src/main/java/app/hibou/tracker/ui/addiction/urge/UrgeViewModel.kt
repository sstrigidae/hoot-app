package app.hibou.tracker.ui.addiction.urge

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
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.domain.addiction.relapseTimeError
import app.hibou.tracker.domain.addiction.urgeRemaining
import app.hibou.tracker.ui.addiction.relapse.ADDICTION_ID
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

const val URGE_ID = "urgeId"

/** [urge] is null if it is not there any more. [triggers] are the ones to offer. */
data class UrgeForm(val urge: Urge?, val remaining: Duration, val triggers: List<Trigger>)

/** The timer of an urge that is already saved. */
@OptIn(ExperimentalCoroutinesApi::class)
class UrgeViewModel(
    private val repository: AddictionRepository,
    private val addictionId: Long,
    private val urgeId: Long,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val countdown = repository.urge(urgeId).transformLatest { urge ->
        while (true) {
            val left = if (urge == null) Duration.ZERO else urgeRemaining(urge.at, now())
            emit(urge to left)
            if (left.isZero) break
            delay(untilNextSecond(left))
        }
    }

    /** Null while loading. */
    val form = combine(countdown, repository.triggers(addictionId)) { (urge, left), triggers ->
        UrgeForm(urge, left, triggers.filterNot { it.hidden })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether the confirmation of a relapse is shown. */
    var asking by mutableStateOf(false)
        private set

    /** Set once a confirmed relapse is being saved, so the answered urge does not close the screen by itself. */
    var relapsing by mutableStateOf(false)
        private set

    /** The id of the saved relapse. */
    var relapseId by mutableStateOf<Long?>(null)
        private set

    /** Why the confirmed relapse was not saved. */
    var error by mutableStateOf<RelapseTimeError?>(null)
        private set

    /** Choosing the chosen trigger again takes the choice back. */
    fun toggleTrigger(triggerId: Long) {
        val urge = form.value?.urge ?: return
        viewModelScope.launch {
            repository.setUrgeTrigger(urgeId, triggerId.takeIf { it != urge.triggerId })
        }
    }

    fun resist() {
        viewModelScope.launch { repository.resistUrge(urgeId) }
    }

    fun askRelapse() {
        asking = true
    }

    fun cancelRelapse() {
        asking = false
    }

    /** Does nothing without a question, so a double tap saves one relapse. */
    fun confirmRelapse() {
        if (!asking) return
        asking = false
        relapsing = true
        val at = now()
        viewModelScope.launch {
            val addiction = repository.addictions.first().find { it.id == addictionId } ?: return@launch
            val times = repository.relapses(addictionId).first().map { it.at }
            error = relapseTimeError(at, addiction.startAt, times, at)
            if (error == null) relapseId = repository.addRelapseOfUrge(urgeId, at)
            if (relapseId == null) relapsing = false
        }
    }

    fun errorShown() {
        error = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as App).container
                val arguments = createSavedStateHandle()
                UrgeViewModel(
                    container.addictionRepository,
                    checkNotNull(arguments.get<String>(ADDICTION_ID)).toLong(),
                    checkNotNull(arguments.get<String>(URGE_ID)).toLong(),
                )
            }
        }
    }
}

/** Milliseconds until the timer with [remaining] left shows another second. */
internal fun untilNextSecond(remaining: Duration): Long = (remaining.toMillis() - 1) % 1_000 + 1

/** Rounded up, so it starts at "10:00" and shows "00:00" only when the time is over. */
internal fun timerText(remaining: Duration): String {
    val seconds = (remaining.toMillis() + 999) / 1_000
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}
