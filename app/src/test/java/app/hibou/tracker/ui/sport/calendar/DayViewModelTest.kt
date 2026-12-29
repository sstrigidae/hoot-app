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
import app.hibou.tracker.domain.sport.dayOf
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

    private fun isEmpty() = runBlocking { viewModel.isEmpty() }

    private fun calendarOffersUndo() = runBlocking {
        val zone = ZoneId.systemDefault()
        val days = repository.sets.first().map { dayOf(it.at, zone) }.toSet()
        offersUndo(editViewModel.deleted, days, zone)
    }

    @Test
    fun aDayWithSetsStaysAndKeepsItsUndo() {
        add()
        val second = add()

        editViewModel.delete(second)
        passMillis(0)
        runBlocking { withTimeout(5_000) { repository.sets.first { it.size == 1 } } }

        assertFalse(isEmpty())
        assertFalse(calendarOffersUndo())
    }

    @Test
    fun aDeletedLastSetEmptiesTheDayAtOnceAndTheCalendarOffersUndoForFiveSeconds() {
        val set = add()

        editViewModel.delete(set)
        awaitSets(emptyList())
        assertTrue(isEmpty())
        passMillis(4_999)
        assertTrue(calendarOffersUndo())

        passMillis(1)
        assertFalse(calendarOffersUndo())
    }

    @Test
    fun anUndoFromTheCalendarBringsTheDayBack() {
        val set = add()
        editViewModel.delete(set)
        awaitSets(emptyList())

        editViewModel.undo()
        awaitSets(listOf(set))

        assertFalse(isEmpty())
        assertFalse(calendarOffersUndo())
    }

    @Test
    fun aLastSetMovedToAnotherDateEmptiesTheDayWithoutUndo() {
        val set = add()
        val moved = at - Duration.ofDays(1)

        editViewModel.save(exercise, set, mapOf(SetField.SECONDS to "30", SetField.ADDED_WEIGHT to ""), moved)
        awaitSets(listOf(set.copy(at = moved)))

        assertTrue(isEmpty())
        assertFalse(calendarOffersUndo())
    }
}
