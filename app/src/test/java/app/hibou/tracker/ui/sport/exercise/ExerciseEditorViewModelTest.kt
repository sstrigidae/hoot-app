package app.hibou.tracker.ui.sport.exercise

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Category
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.categories
import app.hibou.tracker.domain.sport.search
import app.hibou.tracker.domain.sport.zoneIntensity
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
class ExerciseEditorViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = AppDatabase.open(context)
    private var repository = SportRepository(database.sportDao(), emptyList())
    private val viewModel = ExerciseEditorViewModel(repository, "")
    private val zones = mapOf(MuscleZone.LATS to Involvement.PRIMARY, MuscleZone.BICEPS to Involvement.SECONDARY)

    @After
    fun close() = database.close()

    private fun saved(): List<Exercise> = runBlocking {
        shadowOf(Looper.getMainLooper()).idle()
        withTimeout(5_000) { repository.customExercises.first { it.isNotEmpty() } }
    }

    private fun await(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!done() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun savedId(): String {
        await { viewModel.savedId != null }
        return checkNotNull(viewModel.savedId)
    }

    @Test
    fun exerciseIsSavedWithATrimmedNameAndStaysAfterARestart() {
        viewModel.save("  Sample pull  ", ExerciseType.HOLD, zones)
        val id = savedId()

        database.close()
        database = AppDatabase.open(context)
        repository = SportRepository(database.sportDao(), emptyList())

        assertEquals(listOf(Exercise(id, "Sample pull", "Sample pull", ExerciseType.HOLD, zones)), saved())
    }

    @Test
    fun savedExerciseIsFoundSortedIntoCategoriesAndCountedOnTheMap() = runBlocking {
        viewModel.save("Sample pull", ExerciseType.BODYWEIGHT_REPS, zones)
        val id = savedId()
        val at = Instant.parse("2020-01-01T08:00:00Z")
        repository.addSet(WorkoutSet(exerciseId = id, at = at, reps = 5))
        val exercises = repository.exercises.first()

        assertEquals(id, search(exercises, "pull", "uk", emptySet()).single().exercise.id)
        assertEquals(listOf(Category.BACK), exercises.single().categories())
        val intensity = zoneIntensity(exercises, repository.sets.first(), 7, at, ZoneOffset.UTC)
        assertEquals(1f, intensity[MuscleZone.LATS])
        assertEquals(0.5f, intensity[MuscleZone.BICEPS])
    }

    @Test
    fun editorStartsFromTheExerciseAndChangesIt() {
        val id = runBlocking { repository.addCustomExercise("Sample pull", ExerciseType.HOLD, zones) }
        val editor = ExerciseEditorViewModel(repository, "", id)
        await { editor.initial != null }
        assertEquals(ExerciseDraft("Sample pull", ExerciseType.HOLD, zones), editor.initial)
        assertFalse(editor.zonesOnly)

        editor.save(" Sample hang ", ExerciseType.BODYWEIGHT_REPS, zones)
        await { editor.savedId != null }

        assertEquals(id, editor.savedId)
        assertEquals(
            listOf(Exercise(id, "Sample hang", "Sample hang", ExerciseType.BODYWEIGHT_REPS, zones)),
            saved(),
        )
    }

    @Test
    fun onlyTheZonesOfAnExerciseWithSetsAreOpen() {
        val id = runBlocking {
            repository.addCustomExercise("Sample pull", ExerciseType.HOLD, emptyMap()).also {
                repository.addSet(WorkoutSet(exerciseId = it, at = Instant.EPOCH, seconds = 30))
            }
        }
        val editor = ExerciseEditorViewModel(repository, "", id)
        await { editor.initial != null }
        assertTrue(editor.zonesOnly)

        editor.save("Sample pull", ExerciseType.HOLD, zones)
        await { editor.savedId != null }

        assertEquals(zones, saved().single().zones)
    }

    @Test
    fun savingTwiceGivesOneExercise() {
        viewModel.save("Sample pull", ExerciseType.HOLD, zones)
        viewModel.save("Sample pull", ExerciseType.HOLD, zones)
        savedId()

        assertEquals(1, saved().size)
    }

    @Test
    fun nothingIsSavedWithoutANameOrZones() = runBlocking {
        viewModel.save("  ", ExerciseType.HOLD, zones)
        viewModel.save("Sample pull", ExerciseType.HOLD, emptyMap())
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(viewModel.savedId)
        assertEquals(emptyList<Exercise>(), repository.customExercises.first())
    }
}
