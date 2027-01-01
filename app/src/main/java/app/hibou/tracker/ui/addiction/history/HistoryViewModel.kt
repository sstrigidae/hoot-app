package app.hibou.tracker.ui.addiction.history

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
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Relapse
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.relapseTimeError
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.ui.addiction.relapse.ADDICTION_ID
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val UNDO_MILLIS = 5_000L

/** A day with a relapse (from 4:00) has one row, that of its first tap. */
internal fun oneRowADay(entries: List<HistoryEntry>, zone: ZoneId): List<HistoryEntry> {
    val firsts = entries.filterIsInstance<HistoryEntry.OfRelapse>()
        .groupBy { dayOf(it.at, zone) }
        .values.map { taps -> taps.minBy { it.at } }
        .toSet()
    return entries.filter { it !is HistoryEntry.OfRelapse || it in firsts }
}

class HistoryViewModel(
    private val repository: AddictionRepository,
    addictionId: Long,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    /** Null while loading. */
    val history = repository.history(addictionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The urge that can still be brought back. */
    var deletedUrge by mutableStateOf<Urge?>(null)
        private set

    private var undoTimeout: Job? = null

    /** A null [time] leaves the time of [relapse] as it is. */
    fun timeError(relapse: Relapse, time: Instant?): RelapseTimeError? {
        val history = history.value ?: return null
        if (time == null) return null
        val times = history.entries.filterIsInstance<HistoryEntry.OfRelapse>().map { it.at }
        return relapseTimeError(time, history.startAt, times, now(), editing = relapse.at)
    }

    fun save(relapse: Relapse, time: Instant?, note: String, triggerIds: Set<Long>) {
        if (timeError(relapse, time) != null) return
        viewModelScope.launch {
            repository.updateRelapse(relapse.id, time ?: relapse.at, note.trim().ifEmpty { null }, triggerIds)
        }
    }

    fun deleteRelapse(relapse: Relapse) {
        viewModelScope.launch { repository.deleteRelapse(relapse.id) }
    }

    /** Like [timeError]; unlike relapses, urges may share a time. */
    fun urgeTimeError(time: Instant?): RelapseTimeError? {
        val history = history.value ?: return null
        if (time == null) return null
        return relapseTimeError(time, history.startAt, emptyList(), now())
    }

    /** The [outcome] is only the answer: it neither adds nor deletes a relapse. */
    fun saveUrge(urge: Urge, time: Instant?, outcome: UrgeOutcome?, triggerIds: Set<Long>) {
        if (urgeTimeError(time) != null) return
        viewModelScope.launch { repository.updateUrge(urge.id, time ?: urge.at, outcome, triggerIds) }
    }

    fun deleteUrge(urge: Urge) {
        deletedUrge = urge
        undoTimeout?.cancel()
        undoTimeout = viewModelScope.launch {
            delay(UNDO_MILLIS)
            deletedUrge = null
        }
        viewModelScope.launch { repository.deleteUrge(urge.id) }
    }

    fun restoreUrge() {
        val urge = deletedUrge ?: return
        forgetUrge()
        viewModelScope.launch { repository.restoreUrge(urge) }
    }

    /** The undo lives only on this screen. */
    fun forgetUrge() {
        deletedUrge = null
        undoTimeout?.cancel()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as App).container
                HistoryViewModel(
                    container.addictionRepository,
                    checkNotNull(createSavedStateHandle().get<String>(ADDICTION_ID)).toLong(),
                )
            }
        }
    }
}
