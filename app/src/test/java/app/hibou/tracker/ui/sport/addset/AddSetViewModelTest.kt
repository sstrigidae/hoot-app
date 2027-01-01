package app.hibou.tracker.ui.sport.addset

import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.ui.common.Haptic
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    private fun saved(count: Int): List<WorkoutSet> = await {
        runBlocking { repository.sets.first() }.takeIf { it.size >= count }
    }

    /** The database answers in real time, and its caller resumes on the main looper. */
    private fun <T : Any> await(result: () -> T?): T {
        repeat(500) {
            passMillis(0)
            result()?.let { return it }
            Thread.sleep(10)
        }
        throw AssertionError("Nothing within 5 s")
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
    fun theMusclesFlashForAMomentAfterASavedSet() {
        assertFalse(viewModel.flash)
        viewModel.add(exercise, texts)

        await { viewModel.flash.takeIf { it } }
        passMillis(899)
        assertTrue(viewModel.flash)
        // The next set is not held back by the flash.
        viewModel.hapticDone()
        viewModel.add(exercise, texts)
        await { viewModel.haptic }
        assertEquals(2, saved(2).size)
        passMillis(900)
        assertFalse(viewModel.flash)
    }

    @Test
    fun anExerciseWithoutZonesDoesNotFlash() {
        viewModel.add(exercise.copy(zones = emptyMap()), texts)

        await { viewModel.haptic }
        assertFalse(viewModel.flash)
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

    private fun addAndWait(count: Int, reps: Int) {
        viewModel.add(exercise, mapOf(SetField.REPS to "$reps"))
        saved(count)
        passMillis(500)
    }

    @Test
    fun aRecordIsMarkedFor3Seconds() {
        addAndWait(1, reps = 5)
        assertNull(viewModel.mark)

        viewModel.add(exercise, texts)
        val mark = await { viewModel.mark }
        assertEquals(SetMark(saved(2).last().id, record = true, milestone = null), mark)

        passMillis(2_999)
        assertEquals(mark, viewModel.mark)
        passMillis(1)
        assertNull(viewModel.mark)
    }

    @Test
    fun anAddedSetAndARecordVibrateDifferently() {
        viewModel.add(exercise, mapOf(SetField.REPS to "5"))
        assertEquals(Haptic.SET_ADDED, await { viewModel.haptic })
        viewModel.hapticDone()
        assertNull(viewModel.haptic)

        passMillis(500)
        viewModel.add(exercise, texts)
        assertEquals(Haptic.RECORD, await { viewModel.haptic })
    }

    @Test
    fun theTenthTrainingDayIsMarked() {
        runBlocking {
            for (day in 1L..9) {
                repository.addSet(WorkoutSet(exerciseId = "other", at = at.minus(Duration.ofDays(day)), reps = 1))
            }
        }

        viewModel.add(exercise, texts)

        val mark = await { viewModel.mark }
        assertEquals(SetMark(saved(10).last().id, record = false, milestone = 10), mark)
    }

    @Test
    fun leavingTheScreenRightAfterAddingKeepsTheSet() {
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { viewModel } }
        ViewModelProvider.create(store, factory)[AddSetViewModel::class]

        viewModel.add(exercise, texts)
        store.clear()

        assertEquals(1, saved(1).size)
    }

    @Test
    fun onlyAnOwnExerciseWithoutSetsOrZonesIsEditable() {
        val own = exercise.copy(id = "custom:sample", zones = mapOf(MuscleZone.CORE to Involvement.PRIMARY))
        val set = WorkoutSet(exerciseId = own.id, at = at, reps = 5)

        assertTrue(AddSetData(own, null, emptyList()).editable)
        assertFalse(AddSetData(own, set, emptyList()).editable)
        assertFalse(AddSetData(exercise, null, emptyList()).editable)
        // Its zones are still to be set.
        assertTrue(AddSetData(own.copy(zones = emptyMap()), set, emptyList()).editable)
    }
}
