package app.hibou.tracker.ui.addiction.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.Stats
import app.hibou.tracker.domain.addiction.stats
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [current] is null when there are no addictions. */
data class Home(val addictions: List<Addiction>, val current: Current?)

data class Current(val addiction: Addiction, val stats: Stats)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    repository: AddictionRepository,
    private val settings: SettingsStore,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val refreshes = MutableStateFlow(0)

    /** Null while loading. */
    val home = combine(repository.addictions, settings.lastAddictionId, refreshes) { all, lastId, _ ->
        all to (all.find { it.id == lastId } ?: all.firstOrNull())
    }
        .flatMapLatest { (all, selected) ->
            if (selected == null) {
                flowOf(Home(all, null))
            } else {
                // A change of the relapses restarts the loop, so it is never counted with an old time.
                repository.relapses(selected.id).transformLatest { relapses ->
                    val times = relapses.map { it.at }
                    while (true) {
                        val stats = stats(selected.startAt, times, now())
                        emit(Home(all, Current(selected, stats)))
                        delay(untilNextMinute(stats.currentStreak))
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The clock can move on while the screen is away, with no change in the database. */
    fun refresh() = refreshes.update { it + 1 }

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

/** Milliseconds until the counter of [streak] shows another minute. */
internal fun untilNextMinute(streak: Duration): Long = 60_000 - streak.toMillis() % 60_000
