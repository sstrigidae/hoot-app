package app.hibou.tracker.ui.sport.today

import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayTest {
    private val exercises = listOf("a", "b").map { Exercise(it, it, it, ExerciseType.BODYWEIGHT_REPS, emptyMap()) }

    private fun set(exercise: String, time: String) =
        WorkoutSet(exerciseId = exercise, at = Instant.parse("2020-01-${time}Z"), reps = 8)

    private fun todayAt(time: String, vararg sets: WorkoutSet) =
        today(exercises, sets.toList(), Instant.parse("2020-01-${time}Z"), ZoneOffset.UTC)

    @Test
    fun setsAreGroupedByExerciseWithTheLatestExerciseFirst() {
        val first = set("a", "02T10:00:00")
        val second = set("b", "02T10:05:00")
        val third = set("a", "02T10:10:00")

        val workout = todayAt("02T11:00:00", first, second, third).workouts.single()

        assertEquals(listOf("a", "b"), workout.exercises.map { it.exercise.id })
        assertEquals(listOf(first, third), workout.exercises.first().sets)
        assertEquals(13, workout.minutes)
    }

    @Test
    fun severalWorkoutsAreNewestFirstAndTheTotalIsTheirSum() {
        val today = todayAt(
            "02T20:00:00",
            set("a", "02T08:00:00"), set("a", "02T08:00:40"),
            set("a", "02T12:00:00"), set("a", "02T12:15:40"),
        )

        assertEquals(listOf(2, 1), today.workouts.map { it.number })
        assertEquals(listOf(18L, 3L), today.workouts.map { it.minutes })
        assertEquals(21, today.minutes)
    }

    @Test
    fun theListStartsOverAtFourInTheMorning() {
        val set = set("a", "02T23:00:00")

        assertEquals(1, todayAt("03T03:59:59", set).workouts.size)
        val next = todayAt("03T04:00:00", set)
        assertTrue(next.workouts.isEmpty())
        assertTrue(next.hasAnySets)
    }

    @Test
    fun emptyDatabaseHasNoSets() {
        val today = todayAt("02T10:00:00")

        assertFalse(today.hasAnySets)
        assertTrue(today.workouts.isEmpty())
    }

    @Test
    fun thePastDayIsTheLastOneBeforeTodayWithItsDuration() {
        val past = todayAt(
            "05T10:00:00",
            set("a", "01T10:00:00"),
            set("b", "02T08:00:00"), set("a", "02T12:00:00"), set("b", "03T03:00:00"),
            set("a", "05T09:00:00"),
        ).past!!

        assertEquals(LocalDate.of(2020, 1, 2), past.date)
        // Three workouts of 3 minutes, the night one still of the same day.
        assertEquals(9, past.minutes)
        assertEquals(listOf("b", "a"), past.exercises.map { it.exercise.id })
        assertEquals(listOf(8, 3), past.exercises.first().sets.map { it.at.atZone(ZoneOffset.UTC).hour })
    }

    @Test
    fun thereIsNoPastDayWithOnlyTodaysSets() {
        assertNull(todayAt("02T11:00:00", set("a", "02T10:00:00")).past)
        assertNull(todayAt("02T11:00:00").past)
    }

    @Test
    fun allDaysAreNewestFirst() {
        val days = workoutDays(
            exercises,
            listOf(set("a", "01T10:00:00"), set("a", "03T10:00:00"), set("b", "04T03:00:00")),
            ZoneOffset.UTC,
        )

        assertEquals(listOf(LocalDate.of(2020, 1, 3), LocalDate.of(2020, 1, 1)), days.map { it.date })
        assertEquals(listOf("b", "a"), days.first().exercises.map { it.exercise.id })
    }

    @Test
    fun aPastDayHasOnlyItsOwnSetsUpToFourInTheMorning() {
        val night = set("a", "03T03:30:00")
        val sets = listOf(set("b", "02T03:30:00"), night, set("b", "03T04:00:00"))

        val workout = dayWorkouts(exercises, sets, LocalDate.of(2020, 1, 2), ZoneOffset.UTC).single()

        assertEquals(listOf(night), workout.exercises.single().sets)
        assertEquals(3, workout.minutes)
    }
}
