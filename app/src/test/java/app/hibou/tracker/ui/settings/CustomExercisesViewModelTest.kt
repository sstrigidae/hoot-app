package app.hibou.tracker.ui.settings

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class CustomExercisesViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())

    @After
    fun close() = database.close()

    @Test
    fun anExerciseIsEditableOnlyWithoutSets() = runBlocking {
        val zones = mapOf(MuscleZone.CORE to Involvement.PRIMARY)
        val id = repository.addCustomExercise("Sample hold", ExerciseType.HOLD, zones)
        val viewModel = CustomExercisesViewModel(repository)

        suspend fun awaitEditable(editable: Boolean) {
            val collecting = launch { viewModel.exercises.collect {} }
            withTimeout(5_000) {
                while (viewModel.exercises.value?.singleOrNull()?.editable != editable) {
                    shadowOf(Looper.getMainLooper()).idle()
                    delay(10)
                }
            }
            collecting.cancel()
        }

        awaitEditable(true)
        val set = WorkoutSet(exerciseId = id, at = Instant.parse("2020-01-01T08:00:00Z"), seconds = 30)
        val added = set.copy(id = repository.addSet(set))
        awaitEditable(false)
        repository.deleteSets(listOf(added))
        awaitEditable(true)
    }

    @Test
    fun anExerciseWithSetsButNoZonesIsEditable() = runBlocking {
        val id = repository.addCustomExercise("Sample hold", ExerciseType.HOLD, emptyMap())
        repository.addSet(WorkoutSet(exerciseId = id, at = Instant.parse("2020-01-01T08:00:00Z"), seconds = 30))
        val viewModel = CustomExercisesViewModel(repository)
        val collecting = launch { viewModel.exercises.collect {} }

        withTimeout(5_000) {
            while (viewModel.exercises.value == null) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10)
            }
        }
        collecting.cancel()

        assertTrue(viewModel.exercises.value!!.single().editable)
    }
}
