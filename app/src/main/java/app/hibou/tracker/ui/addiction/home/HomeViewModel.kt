package app.hibou.tracker.ui.addiction.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.Shown
import app.hibou.tracker.domain.addiction.Stats
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.domain.addiction.isUrgeOpen
import app.hibou.tracker.domain.addiction.relapseTimeError
import app.hibou.tracker.domain.addiction.stats
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [current] is null when there are no addictions. */
data class Home(val addictions: List<Addiction>, val current: Current?)

/** [urge] is the open one, which the screen asks about. */
data class Current(
    val addiction: Addiction,
    val stats: Stats,
    val urge: Urge?,
    val relapseTimes: List<Instant>,
    val journeyShown: Shown?,
)

data class RecordedRelapse(val addictionId: Long, val relapseId: Long)

data class OpenUrge(val addictionId: Long, val urgeId: Long)

private const val UNDO_MILLIS = 5_000L

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: AddictionRepository,
    private val settings: SettingsStore,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val refreshes = MutableStateFlow(0)

    /** Null while loading. */
    val home = combine(repository.addictions, settings.lastAddictionId, refreshes) { all, lastId, _ ->
        all to lastChosen(all, lastId)
    }
        .flatMapLatest { (all, selected) ->
            if (selected == null) {
                flowOf(Home(all, null))
            } else {
                // A change of the records restarts the loop, so it is never counted with an old time.
                combine(
                    repository.relapses(selected.id),
                    repository.latestUrge(selected.id),
                    settings.journeyShown(selected.id).distinctUntilChanged(),
                    ::Triple,
                )
                    .transformLatest { (relapses, urge, shown) ->
                        val times = relapses.map { it.at }
                        while (true) {
                            val time = now()
                            val stats = stats(selected.startAt, times, time, ZoneId.systemDefault())
                            val open = urge?.takeIf { isUrgeOpen(it.at, it.outcome, time) }
                            emit(Home(all, Current(selected, stats, open, times, shown)))
                            delay(untilNextMinute(stats.currentStreak))
                        }
                    }
            }
        }
        // Not stopped while the screen is away, or it would show the old state for a moment on the way back.
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    /** The screen is in front again. The clock can move on while it is away, with no change in the database. */
    fun refresh() {
        startingUrge = false
        refreshes.update { it + 1 }
    }

    /** An urge whose timer the screen has to open. */
    var openUrge by mutableStateOf<OpenUrge?>(null)
        private set

    /** The urge that was taken back and can still be brought back. */
    var discarded by mutableStateOf<Urge?>(null)
        private set

    private var startingUrge = false
    private var undoTimeout: Job? = null

    /**
     * Saves the urge at once, or opens the one without an answer. Does nothing until the screen is
     * back, so a double tap saves one.
     */
    fun startUrge() {
        val addiction = home.value?.current?.addiction ?: return
        if (startingUrge) return
        startingUrge = true
        forgetUrge()
        val at = now()
        viewModelScope.launch {
            openUrge = OpenUrge(addiction.id, repository.startUrge(addiction.id, at))
        }
    }

    /**
     * Like [startUrge], for the shortcut: the screen may be covered or not loaded yet. Returns the urge whose
     * timer to open, null when there are no addictions.
     */
    suspend fun startUrgeFromShortcut(): OpenUrge? {
        val addiction = lastChosen(repository.addictions.first(), settings.lastAddictionId.first()) ?: return null
        forgetUrge()
        return OpenUrge(addiction.id, repository.startUrge(addiction.id, now()))
    }

    fun urgeOpened() {
        openUrge = null
    }

    /** "By mistake" on the timer. */
    fun discardUrge(urgeId: Long) {
        viewModelScope.launch {
            val urge = repository.discardUrge(urgeId) ?: return@launch
            discarded = urge
            undoTimeout?.cancel()
            undoTimeout = viewModelScope.launch {
                delay(UNDO_MILLIS)
                discarded = null
            }
        }
    }

    fun restoreUrge() {
        val urge = discarded ?: return
        forgetUrge()
        viewModelScope.launch {
            repository.restoreUrge(urge)
            openUrge = OpenUrge(urge.addictionId, urge.id)
        }
    }

    fun forgetUrge() {
        discarded = null
        undoTimeout?.cancel()
    }

    /** The addiction the confirmation asks about, null while there is no question. */
    var asking by mutableStateOf<Addiction?>(null)
        private set

    /** A relapse that was just saved, until the screen has moved on from it. */
    var recorded by mutableStateOf<RecordedRelapse?>(null)
        private set

    /** Why the confirmed relapse was not saved. */
    var error by mutableStateOf<RelapseTimeError?>(null)
        private set

    /** The urge that the relapse will answer with its triggers, null for the plain button. */
    private var askingUrge: Urge? = null

    /** The row of an urge can still be tapped while it fades out, even over another addiction. */
    private fun isAsked(urge: Urge) = urge.id == home.value?.current?.urge?.id

    fun askRelapse(urge: Urge? = null) {
        if (urge != null && !isAsked(urge)) return
        asking = home.value?.current?.addiction
        askingUrge = urge
    }

    fun urgePassed(urge: Urge) {
        if (!isAsked(urge)) return
        viewModelScope.launch { repository.setUrgePassed(urge.id) }
    }

    fun cancelRelapse() {
        asking = null
    }

    /** Does nothing without a question, so a double tap saves one relapse. */
    fun confirmRelapse() {
        val addiction = asking ?: return
        val urge = askingUrge
        asking = null
        val at = now()
        viewModelScope.launch {
            val times = repository.relapses(addiction.id).first().map { it.at }
            error = relapseTimeError(at, addiction.startAt, times, at)
            if (error == null) {
                val id = if (urge == null) {
                    repository.addRelapse(addiction.id, at)
                } else {
                    repository.addRelapseOfUrge(urge.id, at)
                }
                id?.let { recorded = RecordedRelapse(addiction.id, it) }
            }
        }
    }

    fun recordedShown() {
        recorded = null
    }

    fun errorShown() {
        error = null
    }

    /** What has been shown of the journey of the addiction, null if nothing yet. */
    suspend fun journeyShown(addictionId: Long) = settings.journeyShown(addictionId).first()

    suspend fun setJourneyShown(addictionId: Long, shown: Shown) = settings.setJourneyShown(addictionId, shown)

    fun select(addictionId: Long) {
        viewModelScope.launch { settings.setLastAddictionId(addictionId) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as App).container
                HomeViewModel(container.addictionRepository, container.settings)
            }
        }
    }
}

private fun lastChosen(all: List<Addiction>, lastId: Long?) = all.find { it.id == lastId } ?: all.firstOrNull()

/** Milliseconds until the counter of [streak] shows another minute. */
internal fun untilNextMinute(streak: Duration): Long = 60_000 - streak.toMillis() % 60_000
