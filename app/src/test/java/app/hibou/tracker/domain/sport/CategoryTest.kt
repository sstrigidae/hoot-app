package app.hibou.tracker.domain.sport

import app.hibou.tracker.data.catalog.readCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryTest {
    private val catalog = readCatalog(File("src/main/assets/exercises.json").inputStream()).map { it.toExercise() }

    private fun exercise(zones: Map<MuscleZone, Involvement>) =
        Exercise("x", "x", "x", ExerciseType.HOLD, zones)

    @Test
    fun everyZoneIsInExactlyOneCategory() {
        assertEquals(MuscleZone.entries.sorted(), Category.entries.flatMap { it.zones }.sorted())
    }

    @Test
    fun everyCatalogExerciseHasACategory() {
        assertEquals(emptyList<Exercise>(), catalog.filter { it.categories().isEmpty() })
    }

    @Test
    fun dipIsInChestAndArms() {
        assertEquals(listOf(Category.CHEST, Category.ARMS), catalog.single { it.id == "dip" }.categories())
    }

    @Test
    fun withoutPrimaryZoneTheStrongestLevelCounts() {
        val secondary = exercise(
            mapOf(MuscleZone.CORE to Involvement.MINOR, MuscleZone.LATS to Involvement.SECONDARY),
        )
        val minor = exercise(mapOf(MuscleZone.CORE to Involvement.MINOR))

        assertEquals(listOf(Category.BACK), secondary.categories())
        assertEquals(setOf(MuscleZone.LATS), secondary.mainZones())
        assertEquals(listOf(Category.ABS), minor.categories())
    }

    @Test
    fun pullUpZonesByLevel() {
        assertEquals(
            listOf(
                Involvement.PRIMARY to listOf(MuscleZone.LATS),
                Involvement.SECONDARY to listOf(MuscleZone.BICEPS),
                Involvement.MINOR to listOf(MuscleZone.REAR_DELT, MuscleZone.TRAPS, MuscleZone.FOREARMS),
            ),
            catalog.single { it.id == "pull_up" }.zonesByLevel().toList(),
        )
    }

    @Test
    fun levelsGoStrongestFirstAndEmptyOnesAreLeftOut() {
        val zones = exercise(
            mapOf(
                MuscleZone.CORE to Involvement.MINOR,
                MuscleZone.LATS to Involvement.PRIMARY,
                MuscleZone.CHEST to Involvement.PRIMARY,
            ),
        ).zonesByLevel()

        assertEquals(listOf(Involvement.PRIMARY, Involvement.MINOR), zones.keys.toList())
        assertEquals(listOf(MuscleZone.CHEST, MuscleZone.LATS), zones[Involvement.PRIMARY])
    }
}
