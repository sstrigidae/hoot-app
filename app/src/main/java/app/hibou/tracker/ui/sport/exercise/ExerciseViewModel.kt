package app.hibou.tracker.ui.sport.exercise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.domain.sport.DayBest
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.domain.sport.progress
import app.hibou.tracker.domain.sport.records
import app.hibou.tracker.ui.sport.addset.EXERCISE_ID
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ExerciseData(
    val exercise: Exercise,
    /** Empty without sets, and so are the [records]. */
    val progress: List<DayBest>,
    val records: Map<SetField, BigDecimal>,
    val today: LocalDate,
)

class ExerciseViewModel(repository: SportRepository, exerciseId: String) : ViewModel() {
    /** Null while loading. */
    val data = combine(repository.exercises, repository.sets) { exercises, sets ->
        val own = sets.filter { it.exerciseId == exerciseId }
        exercises.find { it.id == exerciseId }?.let {
            val zone = ZoneId.systemDefault()
            ExerciseData(it, progress(it.type, own, zone), records(it.type, own), dayOf(Instant.now(), zone))
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ExerciseViewModel(
                    (this[APPLICATION_KEY] as App).container.sportRepository,
                    checkNotNull(createSavedStateHandle()[EXERCISE_ID]),
                )
            }
        }
    }
}
