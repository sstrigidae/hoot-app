package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DeleteExerciseTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val at = Instant.parse("2020-01-01T08:00:00Z")
    private val zones = mapOf(MuscleZone.LATS to Involvement.PRIMARY, MuscleZone.BICEPS to Involvement.SECONDARY)

    @After
    fun close() = database.close()

    private suspend fun exercise(name: String) =
        repository.addCustomExercise(name, ExerciseType.BODYWEIGHT_REPS, zones)

    private suspend fun add(exerciseId: String, minute: Long): WorkoutSet {
        val set = WorkoutSet(exerciseId = exerciseId, at = at.plusSeconds(minute * 60), reps = 5)
        return set.copy(id = repository.addSet(set))
    }

    private fun zoneRows(exerciseId: String): Int = database.openHelper.readableDatabase
        .query("SELECT COUNT(*) FROM custom_exercise_zone WHERE exercise_id = ?", arrayOf(exerciseId))
        .use {
            it.moveToFirst()
            it.getInt(0)
        }

    @Test
    fun onlyTheExerciseItsZonesAndItsSetsAreDeleted() = runBlocking {
        val gone = exercise("Sample pull")
        // The same name, so nothing may be matched by it.
        val kept = exercise("Sample pull")
        add(gone, 0)
        val others = listOf(add(kept, 1), add("sample_catalog", 2))
        add(gone, 3)

        repository.deleteCustomExercise(gone)

        assertEquals(listOf(kept), repository.customExercises.first().map { it.id })
        assertEquals(zones, repository.customExercises.first().single().zones)
        assertEquals(0, zoneRows(gone))
        assertEquals(2, zoneRows(kept))
        assertEquals(others, repository.sets.first())
    }

    @Test
    fun nothingIsDeletedWhenOnePartFails() = runBlocking {
        val id = exercise("Sample pull")
        val set = add(id, 0)
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER refuse BEFORE DELETE ON custom_exercise BEGIN SELECT RAISE(ABORT, 'refused'); END",
        )

        assertThrows(Exception::class.java) { runBlocking { repository.deleteCustomExercise(id) } }

        assertEquals(listOf(set), repository.sets.first())
        assertEquals(listOf(id), repository.customExercises.first().map { it.id })
        assertEquals(2, zoneRows(id))
    }

    @Test
    fun aCatalogExerciseCannotBeDeleted() = runBlocking {
        val set = add("sample_catalog", 0)

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.deleteCustomExercise("sample_catalog") }
        }

        assertEquals(listOf(set), repository.sets.first())
    }

    @Test
    fun aDeletedSetDoesNotComeBackAfterItsExerciseIsDeleted() = runBlocking {
        val id = exercise("Sample pull")
        val set = add(id, 0)
        repository.deleteSets(listOf(set))
        repository.deleteCustomExercise(id)

        repository.restoreSets(listOf(set))

        assertEquals(emptyList<WorkoutSet>(), repository.sets.first())
    }

    @Test
    fun changingADeletedExerciseDoesNothing() = runBlocking {
        val id = exercise("Sample pull")
        repository.deleteCustomExercise(id)

        assertEquals(false, repository.updateCustomExercise(id, "Sample hang", ExerciseType.HOLD, zones))

        assertEquals(emptyList<String>(), repository.customExercises.first().map { it.id })
        assertEquals(0, zoneRows(id))
    }
}
