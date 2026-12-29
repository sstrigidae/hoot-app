package app.hibou.tracker.ui.sport.calendar

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.catalog.CatalogName
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DayViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val exercise =
        Exercise("sample", "Приклад", "Sample", ExerciseType.HOLD, mapOf(MuscleZone.CORE to Involvement.PRIMARY))
    private val catalog = CatalogExercise(
        id = exercise.id,
        type = exercise.type,
        name = CatalogName(uk = exercise.nameUk, en = exercise.nameEn),
        zones = exercise.zones,
    )
    private val repository = SportRepository(database.sportDao(), listOf(catalog))
    private val at = LocalDateTime.parse("2020-01-01T12:00:00").atZone(ZoneId.systemDefault()).toInstant()
    private val viewModel = DayViewModel(repository, SavedStateHandle(mapOf(DAY_DATE to "2020-01-01")))
    private val editViewModel = EditSetViewModel(repository) { at + Duration.ofDays(30) }

    @After
    fun close() = database.close()

    private fun passMillis(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun add() = runBlocking {
        val set = WorkoutSet(exerciseId = "sample", at = at, seconds = 30)
        set.copy(id = repository.addSet(set))
    }

    private fun awaitSets(expected: List<WorkoutSet>) = runBlocking {
        passMillis(0)
        withTimeout(5_000) { repository.sets.first { it == expected } }
    }

    private fun isOver() = runBlocking { viewModel.isOver(editViewModel.undoPending) }

    @Test
    fun aDayWithSetsStays() {
        add()

        assertFalse(isOver())
    }

    @Test
    fun aDeletedLastSetKeepsTheDayUntilTheUndoRunsOut() {
        val set = add()

        editViewModel.delete(set)
        awaitSets(emptyList())
        passMillis(4_999)
        assertFalse(isOver())

        passMillis(1)
        assertTrue(isOver())
    }

    @Test
    fun anUndoneDeletionKeepsTheDayEvenBeforeTheListIsBack() {
        val set = add()
        editViewModel.delete(set)
        awaitSets(emptyList())

        editViewModel.undo()
        assertFalse(isOver())

        awaitSets(listOf(set))
        repeat(500) {
            passMillis(0)
            if (editViewModel.undoPending) Thread.sleep(10)
        }
        assertFalse(editViewModel.undoPending)
        assertFalse(isOver())
    }

    @Test
    fun aLastSetMovedToAnotherDateEndsTheDayAtOnce() {
        val set = add()
        val moved = at - Duration.ofDays(1)

        editViewModel.save(exercise, set, mapOf(SetField.SECONDS to "30", SetField.ADDED_WEIGHT to ""), moved)
        awaitSets(listOf(set.copy(at = moved)))

        assertTrue(isOver())
    }
}
