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

    private fun weeks(muscle: MuscleZone, now: String, vararg sets: WorkoutSet) =
        weeklyLoad(muscle, listOf(pull, curl), sets.toList(), Instant.parse("${now}Z"), ZoneOffset.UTC)

    private fun week(monday: String, load: Double, isCurrent: Boolean = false) =
        WeekLoad(LocalDate.parse(monday), load, isCurrent)

    // 2020-01-06 is a Monday.
    @Test
    fun aWeekRunsFromMondayToSundayWithDaysStartingAtFour() {
        val result = weeks(
            MuscleZone.BICEPS,
            "2020-01-15T12:00:00",
            set("curl", "2020-01-06T04:00:00"),
            set("curl", "2020-01-13T03:59:59"),
            set("curl", "2020-01-13T04:00:00"),
        )

        assertEquals(listOf(week("2020-01-06", 2.0), week("2020-01-13", 1.0, isCurrent = true)), result)
    }

    @Test
    fun setsCountWithTheWeightOfTheirInvolvement() {
        val sets = arrayOf(set("pull", "2020-01-07T10:00:00"), set("curl", "2020-01-08T10:00:00"))
        fun load(muscle: MuscleZone) = weeks(muscle, "2020-01-08T12:00:00", *sets).single().load

        assertEquals(1.0, load(MuscleZone.LATS), 0.0)
        assertEquals(1.5, load(MuscleZone.BICEPS), 0.0)
        assertEquals(0.25, load(MuscleZone.FOREARMS), 0.0)
    }

    @Test
    fun weeksWithoutSetsAreZeroUpToTheCurrentOne() {
        val result = weeks(
            MuscleZone.LATS,
            "2020-01-28T12:00:00",
            set("pull", "2020-01-07T10:00:00"),
            set("pull", "2020-01-21T10:00:00"),
        )

        assertEquals(
            listOf(
                week("2020-01-06", 1.0),
                week("2020-01-13", 0.0),
                week("2020-01-20", 1.0),
                week("2020-01-27", 0.0, isCurrent = true),
            ),
            result,
        )
    }

    @Test
    fun weeksContinueOverTheNewYear() {
        val result = weeks(
            MuscleZone.LATS,
            "2021-01-05T12:00:00",
            set("pull", "2020-12-23T10:00:00"),
            set("pull", "2021-01-01T10:00:00"),
        )

        assertEquals(
            listOf(week("2020-12-21", 1.0), week("2020-12-28", 1.0), week("2021-01-04", 0.0, isCurrent = true)),
            result,
        )
    }

    @Test
    fun withoutSetsForTheZoneThereAreNoWeeks() {
        assertEquals(emptyList<WeekLoad>(), weeks(MuscleZone.QUADS, "2020-01-08T12:00:00", set("pull", "2020-01-07T10:00:00")))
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
