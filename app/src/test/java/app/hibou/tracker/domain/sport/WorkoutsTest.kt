package app.hibou.tracker.domain.sport

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutsTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun set(utc: String) = WorkoutSet(exerciseId = "pull_up", at = Instant.parse(utc), reps = 5)

    private fun minutes(vararg values: Long) = values.map { Duration.ofMinutes(it) }

    @Test
    fun noSetsNoWorkouts() {
        assertEquals(emptyList<Workout>(), workouts(emptyList(), kyiv))
    }

    @Test
    fun oneSetLastsThreeMinutes() {
        val set = set("2021-01-10T10:00:00Z")

        val result = workouts(listOf(set), kyiv)

        assertEquals(listOf(Workout(LocalDate.parse("2021-01-10"), listOf(set))), result)
        assertEquals(minutes(3), result.map { it.duration })
    }

    @Test
    fun pauseOfExactly90MinutesKeepsOneWorkout() {
        val result = workouts(listOf(set("2021-01-10T10:00:00Z"), set("2021-01-10T11:30:00Z")), kyiv)

        assertEquals(minutes(93), result.map { it.duration })
    }

    @Test
    fun pauseOver90MinutesStartsNewWorkout() {
        val result = workouts(listOf(set("2021-01-10T10:00:00Z"), set("2021-01-10T11:30:01Z")), kyiv)

        assertEquals(minutes(3, 3), result.map { it.duration })
    }

    @Test
    fun pauseIsCountedFromPreviousSetAndDurationPerWorkout() {
        val sets = listOf(
            set("2021-01-10T08:00:00Z"),
            set("2021-01-10T09:00:00Z"),
            set("2021-01-10T10:00:00Z"),
            set("2021-01-10T12:00:00Z"),
            set("2021-01-10T12:10:30Z"),
        )

        val result = workouts(sets, kyiv)

        assertEquals(listOf(sets.take(3), sets.drop(3)), result.map { it.sets })
        assertEquals(listOf(Duration.ofMinutes(123), Duration.ofSeconds(810)), result.map { it.duration })
    }

    @Test
    fun setsAreSortedByTime() {
        val first = set("2021-01-10T10:00:00Z")
        val second = set("2021-01-10T10:05:00Z")

        assertEquals(listOf(first, second), workouts(listOf(second, first), kyiv).single().sets)
    }

    @Test
    fun fourOClockSplitsWorkout() {
        // 03:59:59 and 04:00:00 in Kyiv.
        val result = workouts(listOf(set("2021-01-10T01:59:59Z"), set("2021-01-10T02:00:00Z")), kyiv)

        assertEquals(
            listOf(LocalDate.parse("2021-01-09"), LocalDate.parse("2021-01-10")),
            result.map { it.day },
        )
        assertEquals(minutes(3, 3), result.map { it.duration })
    }

    @Test
    fun midnightDoesNotSplitWorkout() {
        // 23:50 and 00:10 in Kyiv.
        val result = workouts(listOf(set("2021-01-09T21:50:00Z"), set("2021-01-09T22:10:00Z")), kyiv)

        assertEquals(minutes(23), result.map { it.duration })
    }

    @Test
    fun pauseAndDurationUseRealTimeWhenClocksGoBack() {
        // Warsaw, 2021-10-31: 01:30 to 02:30 (second time) is two hours, not one.
        val warsaw = ZoneId.of("Europe/Warsaw")
        val result = workouts(listOf(set("2021-10-30T23:30:00Z"), set("2021-10-31T01:30:00Z")), warsaw)

        assertEquals(minutes(3, 3), result.map { it.duration })
    }

    @Test
    fun pauseAndDurationUseRealTimeWhenClocksGoForward() {
        // Warsaw, 2021-03-28: 01:30 to 03:30 is one hour, not two.
        val warsaw = ZoneId.of("Europe/Warsaw")
        val result = workouts(listOf(set("2021-03-28T00:30:00Z"), set("2021-03-28T01:30:00Z")), warsaw)

        assertEquals(minutes(63), result.map { it.duration })
    }
}
