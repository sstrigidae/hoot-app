package app.hibou.tracker.ui.sport.charts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.dailyLoad
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.domain.sport.typicalZone
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val ZONE = "zone"

data class ChartsData(
    val zone: MuscleZone,
    /** The sets of the [zone] on each day that has them. */
    val byDay: Map<LocalDate, Double>,
    val today: LocalDate,
)

class ChartsViewModel(repository: SportRepository, private val state: SavedStateHandle) : ViewModel() {
    /** Null while loading. */
    val data = combine(repository.exercises, repository.sets, state.getStateFlow<MuscleZone?>(ZONE, null)) {
            exercises, sets, chosen ->
        val now = Instant.now()
        val timeZone = ZoneId.systemDefault()
        val zone = chosen ?: typicalZone(exercises, sets, now, timeZone)
        ChartsData(zone, dailyLoad(zone, exercises, sets, timeZone), dayOf(now, timeZone))
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectZone(zone: MuscleZone) {
        state[ZONE] = zone
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ChartsViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
