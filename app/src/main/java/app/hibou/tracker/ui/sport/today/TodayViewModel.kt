package app.hibou.tracker.ui.sport.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.DEFAULT_PERIOD
import app.hibou.tracker.domain.sport.dayOf
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

class TodayViewModel(
    repository: SportRepository,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val refreshes = MutableStateFlow(0)

    private val period = MutableStateFlow(DEFAULT_PERIOD)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val sets = refreshes.flatMapLatest {
        val zone = ZoneId.systemDefault()
        repository.recentSets(dayOf(now(), zone), zone)
    }

    val data = combine(repository.exercises, sets, period, refreshes) { exercises, sets, period, _ ->
        today(exercises, sets, now(), ZoneId.systemDefault(), period)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The day can change while the screen is away, with no change in the database. */
    fun refresh() = refreshes.update { it + 1 }

    fun selectPeriod(days: Int) {
        period.value = days
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                TodayViewModel((this[APPLICATION_KEY] as App).container.sportRepository)
            }
        }
    }
}
