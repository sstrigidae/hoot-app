package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.catalog.CatalogName
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.db.ImportCount
import app.hibou.tracker.data.transfer.SportCsv
import app.hibou.tracker.data.transfer.SportCsvRow
import app.hibou.tracker.data.transfer.parseSportCsv
import app.hibou.tracker.data.transfer.sportCsv
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImportSetsTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val core = mapOf(MuscleZone.CORE to Involvement.PRIMARY)
    private val catalog = listOf(
        CatalogExercise("press", ExerciseType.WEIGHT_REPS, CatalogName(uk = "Жим", en = "Press"), core),
        CatalogExercise("pull", ExerciseType.BODYWEIGHT_REPS, CatalogName(uk = "Тяга", en = "Pull"), core),
    )
    private val repository = SportRepository(database.sportDao(), catalog)
    private val zone = ZoneId.of("Europe/Kyiv")
    private val at = Instant.parse("2020-01-01T08:00:05Z")

    @After
    fun close() = database.close()

    private fun press(name: String, weightKg: Double = 50.0, at: Instant = this.at) =
        SportCsvRow(name, ExerciseType.WEIGHT_REPS, WorkoutSet(exerciseId = "", at = at, weightKg = weightKg, reps = 5))

    private suspend fun import(vararg rows: SportCsvRow) = repository.importSets(rows.toList(), zone)

    private suspend fun export(language: String) =
        sportCsv(repository.exercises.first(), repository.sets.first(), language, zone)

    private suspend fun importFile(text: String): ImportCount {
        val csv = parseSportCsv(text, repository.exercises.first(), zone, Instant.now())
        return repository.importSets((csv as SportCsv.Valid).rows, zone)
    }

    @Test
    fun anExportIsReadBackTheSameInEitherLanguage() = runBlocking {
        val hold = repository.addCustomExercise("Hold, \"long\"", ExerciseType.HOLD, core)
        listOf(
            WorkoutSet(exerciseId = "press", at = at, weightKg = 62.35, reps = 8),
            WorkoutSet(exerciseId = "press", at = at.plusSeconds(1), weightKg = 0.0, reps = 8),
            WorkoutSet(exerciseId = "pull", at = at.plusSeconds(3), reps = 12),
            WorkoutSet(exerciseId = "pull", at = at.plusSeconds(4), weightKg = 10.0, reps = 6),
            WorkoutSet(exerciseId = hold, at = at.plusSeconds(5), seconds = 45),
        ).forEach { repository.addSet(it) }

        for (language in listOf("en", "uk")) {
            val file = export(language)
            assertEquals(ImportCount(0, 5), importFile(file))

            val sets = repository.sets.first()
            sets.forEach { repository.deleteSets(listOf(it)) }
            assertEquals(ImportCount(5, 0), importFile(file))
            assertEquals(file, export(language))
            repository.sets.first().forEach { repository.deleteSets(listOf(it)) }
            sets.forEach { repository.addSet(it) }
        }
        assertEquals(1, repository.customExercises.first().size)
    }

    @Test
    fun setsOfAnOwnExerciseNamedLikeACatalogOneAreNotAddedAgain() = runBlocking {
        val twin = repository.addCustomExercise("Press", ExerciseType.WEIGHT_REPS, core)
        repository.addSet(press("").set.copy(exerciseId = twin))

        assertEquals(ImportCount(0, 1), importFile(export("en")))
    }

    @Test
    fun aCatalogExerciseIsFoundByEitherName() = runBlocking {
        assertEquals(ImportCount(2, 1), import(press("Press"), press("Жим", 60.0), press("Жим")))

        assertEquals(listOf("press", "press"), repository.sets.first().map { it.exerciseId })
        assertEquals(emptyList<Any>(), repository.customExercises.first())
    }

    @Test
    fun anUnknownExerciseIsCreatedOnceWithoutZones() = runBlocking {
        val rows = arrayOf(press("Sample press"), press("Sample press", 60.0))
        assertEquals(ImportCount(2, 0), import(*rows))
        assertEquals(ImportCount(0, 2), import(*rows))

        val created = repository.customExercises.first().single()
        assertEquals("Sample press", created.nameEn)
        assertEquals(ExerciseType.WEIGHT_REPS, created.type)
        assertEquals(emptyMap<MuscleZone, Involvement>(), created.zones)
        assertEquals(setOf(created.id), repository.sets.first().map { it.exerciseId }.toSet())
    }

    @Test
    fun onlyTheSameTimeAndValuesAreADuplicate() = runBlocking {
        import(press("Press"))

        val count = import(press("Press"), press("Press", 51.0), press("Press", at = at.plusSeconds(1)))

        assertEquals(ImportCount(2, 1), count)
    }

    @Test
    fun theSameLocalTimeIsTheSameSet() = runBlocking {
        // The clock goes from 4:00 back to 3:00, so there are two of 3:30.
        val first = Instant.parse("2020-10-25T00:30:00Z")
        repository.addSet(press("").set.copy(exerciseId = "press", at = first.plus(Duration.ofHours(1))))

        assertEquals(ImportCount(0, 1), import(press("Press", at = first)))
    }

    @Test
    fun aFailureInTheMiddleLeavesNothing() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER refuse BEFORE INSERT ON workout_set WHEN NEW.weight_kg = 60 " +
                "BEGIN SELECT RAISE(ABORT, 'refused'); END",
        )

        assertThrows(Exception::class.java) {
            runBlocking { import(press("Sample press"), press("Sample press", 60.0)) }
        }

        assertEquals(emptyList<Any>(), repository.sets.first())
        assertEquals(emptyList<Any>(), repository.customExercises.first())
    }
}
