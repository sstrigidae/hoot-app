package app.hibou.tracker.ui.sport.addset

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AddSetViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val at = Instant.parse("2020-01-01T08:00:00Z")
    private val exercise =
        Exercise("sample", "Приклад", "Sample", ExerciseType.BODYWEIGHT_REPS, mapOf(MuscleZone.LATS to Involvement.PRIMARY))
    private val viewModel = AddSetViewModel(repository, exercise.id) { at }
    private val texts = mapOf(SetField.REPS to "8", SetField.ADDED_WEIGHT to "")

    @After
    fun close() = database.close()

    private fun passMillis(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun saved(count: Int): List<WorkoutSet> = runBlocking {
        passMillis(0)
        withTimeout(5_000) { repository.sets.first { it.size >= count } }
    }

    @Test
    fun setIsSavedWithTheCurrentTime() {
        viewModel.add(exercise, texts)

        val set = saved(1).single()
        assertEquals(WorkoutSet(set.id, "sample", at, reps = 8), set)
    }

    @Test
    fun doubleTapWithin500MillisGivesOneSet() {
        viewModel.add(exercise, texts)
        passMillis(499)
        assertTrue(viewModel.justAdded)
        viewModel.add(exercise, texts)

        passMillis(1)
        assertFalse(viewModel.justAdded)
        assertEquals(1, saved(1).size)
        viewModel.add(exercise, texts)
        assertEquals(2, saved(2).size)
    }

    @Test
    fun tapsAreIgnoredFor500MillisAfterTheEditPanelCloses() {
        viewModel.ignoreTaps()
        passMillis(499)
        viewModel.add(exercise, texts)
        assertEquals(emptyList<WorkoutSet>(), saved(0))

        passMillis(1)
        viewModel.add(exercise, texts)
        assertEquals(1, saved(1).size)
    }

    @Test
    fun tapsAreIgnoredOnlyWhenTheScreenStartsAfterAnEdit() {
        viewModel.onStart()
        assertFalse(viewModel.justAdded)

        viewModel.edit()
        viewModel.onStart()
        assertTrue(viewModel.justAdded)

        passMillis(500)
        viewModel.onStart()
        assertFalse(viewModel.justAdded)
    }

    @Test
    fun valuesThatCannotBeSavedAreIgnored() {
        viewModel.add(exercise, mapOf(SetField.REPS to "0"))

        assertFalse(viewModel.justAdded)
        assertEquals(emptyList<WorkoutSet>(), saved(0))
    }

    @Test
    fun onlyAnOwnExerciseWithoutSetsIsEditable() {
        val own = exercise.copy(id = "custom:sample")
        val set = WorkoutSet(exerciseId = own.id, at = at, reps = 5)

        assertTrue(AddSetData(own, null, emptyList()).editable)
        assertFalse(AddSetData(own, set, emptyList()).editable)
        assertFalse(AddSetData(exercise, null, emptyList()).editable)
    }
}
