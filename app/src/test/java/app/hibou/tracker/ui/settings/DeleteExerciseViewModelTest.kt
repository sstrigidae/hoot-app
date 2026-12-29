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
import app.hibou.tracker.ui.sport.addset.AddSetViewModel
import app.hibou.tracker.ui.sport.exercise.ExerciseEditorViewModel
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DeleteExerciseViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val collecting = CoroutineScope(Dispatchers.Main + Job())
    private val zones = mapOf(MuscleZone.CORE to Involvement.PRIMARY)

    @After
    fun close() {
        collecting.cancel()
        database.close()
    }

    /** The database answers in real time, and its caller resumes on the main looper. */
    private fun await(done: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        throw AssertionError("Nothing within 5 s")
    }

    @Test
    fun deletesOnlyWhenTheNameIsTyped() {
        val id = runBlocking {
            repository.addCustomExercise("Приклад тяги", ExerciseType.HOLD, zones).also {
                repository.addSet(
                    WorkoutSet(exerciseId = it, at = Instant.parse("2020-01-01T08:00:00Z"), seconds = 30),
                )
            }
        }
        val viewModel = DeleteExerciseViewModel(repository, id)
        collecting.launch { viewModel.data.collect {} }
        await { viewModel.data.value?.setCount == 1 }

        listOf("", "Приклад", "Приклад тяги 2").forEach { viewModel.delete(it) }
        assertFalse(viewModel.deleting)

        viewModel.delete("  пРИКЛАД ТЯГИ ")
        await { viewModel.deleted }
        await { runBlocking { repository.sets.first() }.isEmpty() }

        assertEquals(emptyList<String>(), runBlocking { repository.customExercises.first() }.map { it.id })
        assertFalse(viewModel.missing)
        assertEquals("Приклад тяги", viewModel.data.value?.exercise?.nameEn)
    }

    @Test
    fun screensOfAMissingExerciseKnowIt() {
        val id = "custom:sample"
        val deletion = DeleteExerciseViewModel(repository, id)
        val addSet = AddSetViewModel(repository, id)
        val editor = ExerciseEditorViewModel(repository, "", id)
        collecting.launch { deletion.data.collect {} }
        collecting.launch { addSet.data.collect {} }

        await { deletion.missing && addSet.missing && editor.missing }
    }
}
