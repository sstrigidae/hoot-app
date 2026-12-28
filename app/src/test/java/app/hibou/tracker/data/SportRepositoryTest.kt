package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SportRepositoryTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao())
    private val at = Instant.parse("2020-01-01T08:00:00Z")

    @After
    fun close() = database.close()

    @Test
    fun setIsAddedChangedAndDeleted() = runBlocking {
        val set = WorkoutSet(exerciseId = "bench_press", at = at, weightKg = 62.5, reps = 8)
        val added = set.copy(id = repository.addSet(set))
        assertEquals(listOf(added), repository.sets.first())

        val changed = added.copy(weightKg = 65.0, reps = 6)
        repository.updateSet(changed)
        assertEquals(listOf(changed), repository.sets.first())

        repository.deleteSet(changed)
        assertEquals(emptyList<WorkoutSet>(), repository.sets.first())
    }

    @Test
    fun emptyValuesStayEmpty() = runBlocking {
        val hold = WorkoutSet(exerciseId = "plank", at = at, seconds = 45)
        val added = hold.copy(id = repository.addSet(hold))

        assertEquals(listOf(added), repository.sets.first())
    }

    @Test
    fun deletedSetCanBeRestored() = runBlocking {
        val set = WorkoutSet(exerciseId = "pull_up", at = at, reps = 5)
        val added = set.copy(id = repository.addSet(set))
        repository.deleteSet(added)
        repository.addSet(added)

        assertEquals(listOf(added), repository.sets.first())
    }

    @Test
    fun timeIsStoredAsWholeUtcSeconds() = runBlocking {
        repository.addSet(WorkoutSet(exerciseId = "pull_up", at = at.plusMillis(750), reps = 5))

        database.openHelper.readableDatabase.query("SELECT at FROM workout_set").use {
            it.moveToFirst()
            assertEquals(1_577_865_600L, it.getLong(0))
        }
        assertEquals(at, repository.sets.first().single().at)
    }

    @Test
    fun customExerciseIsReadBack() = runBlocking {
        val zones = mapOf(
            MuscleZone.LATS to Involvement.PRIMARY,
            MuscleZone.BICEPS to Involvement.SECONDARY,
            MuscleZone.FOREARMS to Involvement.MINOR,
        )
        val id = repository.addCustomExercise("Sample pull", ExerciseType.BODYWEIGHT_REPS, zones)

        assertEquals(
            listOf(Exercise(id, "Sample pull", ExerciseType.BODYWEIGHT_REPS, zones)),
            repository.customExercises.first(),
        )
        assertEquals("custom:", id.take(7))
    }

    @Test
    fun writeAheadLoggingIsOff() {
        assertFalse(database.openHelper.writableDatabase.isWriteAheadLoggingEnabled)
    }
}
