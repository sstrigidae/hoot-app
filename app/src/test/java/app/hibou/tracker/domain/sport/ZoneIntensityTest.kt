package app.hibou.tracker.domain.sport

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoneIntensityTest {
    private val pull = exercise(
        "pull",
        MuscleZone.LATS to Involvement.PRIMARY,
        MuscleZone.BICEPS to Involvement.SECONDARY,
        MuscleZone.FOREARMS to Involvement.MINOR,
    )
    private val curl = exercise("curl", MuscleZone.BICEPS to Involvement.PRIMARY)

    private fun exercise(id: String, vararg zones: Pair<MuscleZone, Involvement>) =
        Exercise(id, id, id, ExerciseType.BODYWEIGHT_REPS, zones.toMap())

    private fun set(exercise: String, time: String, reps: Int = 8) =
        WorkoutSet(exerciseId = exercise, at = Instant.parse("2020-01-${time}Z"), reps = reps)

    private fun intensity(days: Int, vararg sets: WorkoutSet) =
        zoneIntensity(listOf(pull, curl), sets.toList(), days, Instant.parse("2020-01-10T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun zonesGetTheWeightOfTheirInvolvement() {
        val result = intensity(7, set("pull", "10T10:00:00"))

        assertEquals(1f, result[MuscleZone.LATS])
        assertEquals(0.5f, result[MuscleZone.BICEPS])
        assertEquals(0.25f, result[MuscleZone.FOREARMS])
        assertEquals(0f, result[MuscleZone.QUADS])
    }

    @Test
    fun setsAddUpAndTheMostLoadedZoneIsOne() {
        val result = intensity(7, set("pull", "10T10:00:00"), set("curl", "10T10:05:00"), set("curl", "10T10:10:00"))

        assertEquals(1f, result[MuscleZone.BICEPS])
        assertEquals(1f / 2.5f, result[MuscleZone.LATS])
        assertEquals(0.25f / 2.5f, result[MuscleZone.FOREARMS])
    }

    @Test
    fun aSetCountsOnceWhateverTheReps() {
        val result = intensity(7, set("pull", "10T10:00:00", reps = 30), set("curl", "10T10:05:00", reps = 1))

        assertEquals(1f, result[MuscleZone.BICEPS])
        assertEquals(1f / 1.5f, result[MuscleZone.LATS])
    }

    @Test
    fun withoutSetsEveryZoneIsZero() {
        assertEquals(MuscleZone.entries.associateWith { 0f }, intensity(30))
    }

    @Test
    fun thePeriodIsTodayAndTheDaysBeforeItStartingAtFour() {
        fun lats(days: Int, time: String) = intensity(days, set("pull", time))[MuscleZone.LATS]

        assertEquals(1f, lats(1, "10T04:00:00"))
        assertEquals(0f, lats(1, "10T03:59:59"))
        assertEquals(1f, lats(7, "04T04:00:00"))
        assertEquals(0f, lats(7, "04T03:59:59"))
    }

    @Test
    fun mostLoadedAreThreeHighestAndNotLoadedAreTheZeroOnes() {
        val result = intensity(7, set("pull", "10T10:00:00"), set("curl", "10T10:05:00"))

        assertEquals(listOf(MuscleZone.BICEPS, MuscleZone.LATS, MuscleZone.FOREARMS), mostLoaded(result))
        assertEquals(12, notLoaded(result).size)
        assertEquals(emptyList<MuscleZone>(), mostLoaded(intensity(7)))
    }
}
