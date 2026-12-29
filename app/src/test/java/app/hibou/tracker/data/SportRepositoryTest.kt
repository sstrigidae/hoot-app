package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.catalog.CatalogName
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SportRepositoryTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val catalog = listOf(
        CatalogExercise(
            id = "sample",
            type = ExerciseType.HOLD,
            name = CatalogName(uk = "Приклад", en = "Sample"),
            zones = mapOf(MuscleZone.CORE to Involvement.PRIMARY),
        ),
    )
    private val repository = SportRepository(database.sportDao(), catalog)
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

        repository.deleteSets(listOf(changed))
        assertEquals(emptyList<WorkoutSet>(), repository.sets.first())
    }

    @Test
    fun recentSetsReachBackForTheWholeLastDayOnly() = runBlocking {
        val today = LocalDate.of(2020, 3, 1)
        suspend fun add(time: String) = WorkoutSet(exerciseId = "sample", at = Instant.parse(time), seconds = 30)
            .let { it.copy(id = repository.addSet(it)) }
        suspend fun recent() = repository.recentSets(today, ZoneOffset.UTC).first()

        assertEquals(emptyList<WorkoutSet>(), recent())
        add("2019-10-01T12:00:00Z")
        val morning = add("2019-12-01T04:00:00Z")
        val night = add("2019-12-02T03:59:59Z")
        assertEquals(listOf(morning, night), recent())

        // With a newer past day the list goes back only as far as the longest period.
        val lastMonth = add("2020-02-10T12:00:00Z")
        val now = add("2020-03-01T12:00:00Z")
        assertEquals(listOf(lastMonth, now), recent())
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
        repository.deleteSets(listOf(added))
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
            listOf(Exercise(id, "Sample pull", "Sample pull", ExerciseType.BODYWEIGHT_REPS, zones)),
            repository.customExercises.first(),
        )
        assertEquals("custom:", id.take(7))
    }

    @Test
    fun customExerciseWithoutSetsIsChanged() = runBlocking {
        val id = repository.addCustomExercise(
            "Sample pull",
            ExerciseType.BODYWEIGHT_REPS,
            mapOf(MuscleZone.LATS to Involvement.PRIMARY, MuscleZone.BICEPS to Involvement.SECONDARY),
        )
        val zones = mapOf(MuscleZone.LATS to Involvement.MINOR, MuscleZone.CORE to Involvement.PRIMARY)

        assertTrue(repository.updateCustomExercise(id, "Sample hang", ExerciseType.HOLD, zones))

        assertEquals(
            listOf(Exercise(id, "Sample hang", "Sample hang", ExerciseType.HOLD, zones)),
            repository.customExercises.first(),
        )
    }

    @Test
    fun customExerciseWithSetsIsNotChangedUntilTheyAreAllDeleted() = runBlocking {
        val zones = mapOf(MuscleZone.LATS to Involvement.PRIMARY)
        val id = repository.addCustomExercise("Sample pull", ExerciseType.BODYWEIGHT_REPS, zones)
        val before = repository.customExercises.first()
        val set = WorkoutSet(exerciseId = id, at = at, reps = 5)
        val added = set.copy(id = repository.addSet(set))
        val newZones = mapOf(MuscleZone.CORE to Involvement.PRIMARY)

        assertFalse(repository.updateCustomExercise(id, "Sample hang", ExerciseType.HOLD, newZones))
        assertEquals(before, repository.customExercises.first())
        assertEquals(listOf(added), repository.sets.first())

        repository.deleteSets(listOf(added))

        assertTrue(repository.updateCustomExercise(id, "Sample hang", ExerciseType.HOLD, newZones))
        assertEquals("Sample hang", repository.customExercises.first().single().nameEn)
    }

    @Test
    fun zonesLeftOutByAnImportCanBeSetOnceDespiteSets() = runBlocking {
        val id = repository.addCustomExercise("Sample pull", ExerciseType.BODYWEIGHT_REPS, emptyMap())
        repository.addSet(WorkoutSet(exerciseId = id, at = at, reps = 5))
        val zones = mapOf(MuscleZone.LATS to Involvement.PRIMARY)

        assertFalse(repository.updateCustomExercise(id, "Sample hang", ExerciseType.BODYWEIGHT_REPS, zones))
        assertFalse(repository.updateCustomExercise(id, "Sample pull", ExerciseType.HOLD, zones))
        assertEquals(emptyMap<MuscleZone, Involvement>(), repository.customExercises.first().single().zones)

        assertTrue(repository.updateCustomExercise(id, "Sample pull", ExerciseType.BODYWEIGHT_REPS, zones))
        assertEquals(zones, repository.customExercises.first().single().zones)
        assertEquals(1, repository.sets.first().size)

        val others = mapOf(MuscleZone.CORE to Involvement.PRIMARY)
        assertFalse(repository.updateCustomExercise(id, "Sample pull", ExerciseType.BODYWEIGHT_REPS, others))
    }

    @Test
    fun deletedSetIsNotRestoredAfterTheTypeNoLongerFitsIt() = runBlocking {
        val zones = mapOf(MuscleZone.CORE to Involvement.PRIMARY)
        val id = repository.addCustomExercise("Sample hold", ExerciseType.HOLD, zones)
        val set = WorkoutSet(exerciseId = id, at = at, seconds = 30)
        val added = set.copy(id = repository.addSet(set))
        repository.deleteSets(listOf(added))

        repository.updateCustomExercise(id, "Sample pull", ExerciseType.BODYWEIGHT_REPS, zones)
        repository.restoreSets(listOf(added))
        assertEquals(emptyList<WorkoutSet>(), repository.sets.first())

        repository.updateCustomExercise(id, "Sample hold", ExerciseType.HOLD, zones)
        repository.restoreSets(listOf(added))
        assertEquals(listOf(added), repository.sets.first())
    }

    @Test
    fun catalogAndCustomExercisesAreMerged() = runBlocking {
        val zones = mapOf(MuscleZone.LATS to Involvement.PRIMARY)
        val id = repository.addCustomExercise("Sample pull", ExerciseType.BODYWEIGHT_REPS, zones)

        assertEquals(
            listOf("Приклад" to "sample", "Sample pull" to id),
            repository.exercises.first().map { it.nameUk to it.id },
        )
        assertEquals(listOf("Sample", "Sample pull"), repository.exercises.first().map { it.nameEn })
    }

    @Test
    fun appLoadsBundledCatalog() = runBlocking {
        val container = AppContainer(ApplicationProvider.getApplicationContext<Context>())

        assertTrue(container.sportRepository.exercises.first().any { it.id == "pull_up" })
    }

    @Test
    fun writeAheadLoggingIsOff() {
        assertFalse(database.openHelper.writableDatabase.isWriteAheadLoggingEnabled)
    }
}
