package app.hibou.tracker.domain.sport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class WeeklyLoadTest {
    private val pull = exercise(
        "pull",
        MuscleZone.LATS to Involvement.PRIMARY,
        MuscleZone.BICEPS to Involvement.SECONDARY,
        MuscleZone.FOREARMS to Involvement.MINOR,
    )
    private val curl = exercise("curl", MuscleZone.BICEPS to Involvement.PRIMARY)

    private fun exercise(id: String, vararg zones: Pair<MuscleZone, Involvement>) =
        Exercise(id, id, id, ExerciseType.BODYWEIGHT_REPS, zones.toMap())

    private fun set(exercise: String, time: String) =
        WorkoutSet(exerciseId = exercise, at = Instant.parse("${time}Z"), reps = 8)

    @Test
    fun setsCountWithTheWeightOfTheirInvolvement() {
        val sets = listOf(set("pull", "2020-01-07T10:00:00"), set("curl", "2020-01-07T11:00:00"))
        fun load(muscle: MuscleZone) = dailyLoad(muscle, listOf(pull, curl), sets, ZoneOffset.UTC).values.single()

        assertEquals(1.0, load(MuscleZone.LATS), 0.0)
        assertEquals(1.5, load(MuscleZone.BICEPS), 0.0)
        assertEquals(0.25, load(MuscleZone.FOREARMS), 0.0)
    }

    @Test
    fun dailyLoadHasOnlyTheDaysWithSetsForTheZone() {
        val sets = listOf(
            set("curl", "2020-01-07T10:00:00"),
            set("pull", "2020-01-08T03:59:59"),
            set("pull", "2020-01-09T10:00:00"),
        )
        fun daily(muscle: MuscleZone) = dailyLoad(muscle, listOf(pull, curl), sets, ZoneOffset.UTC)

        assertEquals(
            mapOf(LocalDate.parse("2020-01-07") to 1.5, LocalDate.parse("2020-01-09") to 0.5),
            daily(MuscleZone.BICEPS),
        )
        assertEquals(emptyMap<LocalDate, Double>(), daily(MuscleZone.QUADS))
    }

    // Kyiv skips 03:00-04:00 on 2027-03-28 and repeats it on 2027-10-31.
    @Test
    fun dailyLoadKeepsTheFourOClockBorderOnDaylightSavingNights() {
        val sets = listOf(
            set("curl", "2027-03-28T00:59:59"),
            set("curl", "2027-03-28T01:00:00"),
            set("curl", "2027-10-31T00:30:00"),
            set("curl", "2027-10-31T01:30:00"),
            set("curl", "2027-10-31T01:59:59"),
            set("curl", "2027-10-31T02:00:00"),
        )

        assertEquals(
            mapOf(
                LocalDate.parse("2027-03-27") to 1.0,
                LocalDate.parse("2027-03-28") to 1.0,
                LocalDate.parse("2027-10-30") to 3.0,
                LocalDate.parse("2027-10-31") to 1.0,
            ),
            dailyLoad(MuscleZone.BICEPS, listOf(curl), sets, ZoneId.of("Europe/Kyiv")),
        )
    }

    @Test
    fun theTypicalZoneIsTheMostLoadedOfSevenDaysOrTheChest() {
        fun typical(vararg sets: WorkoutSet) =
            typicalZone(listOf(pull, curl), sets.toList(), Instant.parse("2020-01-10T12:00:00Z"), ZoneOffset.UTC)

        assertEquals(MuscleZone.LATS, typical(set("pull", "2020-01-04T04:00:00")))
        assertEquals(MuscleZone.CHEST, typical(set("pull", "2020-01-04T03:59:59")))
        assertEquals(MuscleZone.CHEST, typical())
    }
}
