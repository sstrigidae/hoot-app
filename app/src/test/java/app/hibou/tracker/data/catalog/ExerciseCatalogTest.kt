package app.hibou.tracker.data.catalog

import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogTest {
    // Unknown zones, levels, types and fields fail while reading.
    private val catalog = readCatalog(File("src/main/assets/exercises.json").inputStream())

    @Test
    fun hasAtLeast100Exercises() {
        assertTrue(catalog.size >= 100)
    }

    @Test
    fun idsAndNamesAreFilledAndUnique() {
        listOf(catalog.map { it.id }, catalog.map { it.name.uk }, catalog.map { it.name.en }).forEach { values ->
            assertTrue(values.none { it.isBlank() })
            assertEquals(values.size, values.toSet().size)
        }
        assertTrue(catalog.all { it.id.matches(Regex("[a-z0-9_]+")) })
    }

    @Test
    fun everyExerciseHasPrimaryZone() {
        assertEquals(emptyList<CatalogExercise>(), catalog.filterNot { Involvement.PRIMARY in it.zones.values })
    }

    @Test
    fun everyTypeAndPrimaryZoneIsUsed() {
        assertEquals(ExerciseType.entries.toSet(), catalog.map { it.type }.toSet())
        val primary = catalog.flatMap { exercise ->
            exercise.zones.filterValues { it == Involvement.PRIMARY }.keys
        }
        assertEquals(MuscleZone.entries.toSet(), primary.toSet())
    }

    @Test
    fun levelsRunFrom1To4AndEveryUnweightedExerciseHasOne() {
        assertTrue(catalog.all { it.level == null || it.level in 1..4 })
        assertEquals(emptyList<CatalogExercise>(), catalog.filter { it.type != ExerciseType.WEIGHT_REPS && it.level == null })
        assertEquals(17, catalog.count { it.type == ExerciseType.WEIGHT_REPS && it.level != null })
        assertEquals(2, catalog.single { it.id == "pull_up" }.toExercise().level)
    }

    @Test
    fun pullUpZonesMatchTheSpec() {
        assertEquals(
            mapOf(
                MuscleZone.LATS to Involvement.PRIMARY,
                MuscleZone.BICEPS to Involvement.SECONDARY,
                MuscleZone.TRAPS to Involvement.MINOR,
                MuscleZone.REAR_DELT to Involvement.MINOR,
                MuscleZone.FOREARMS to Involvement.MINOR,
            ),
            catalog.single { it.id == "pull_up" }.zones,
        )
    }

    @Test
    fun nameIsUkrainianOnlyForUkrainian() {
        val pullUp = catalog.single { it.id == "pull_up" }

        assertEquals("Підтягування", pullUp.toExercise().name("uk"))
        assertEquals("Pull-up", pullUp.toExercise().name("en"))
        assertEquals("Pull-up", pullUp.toExercise().name("de"))
    }
}
