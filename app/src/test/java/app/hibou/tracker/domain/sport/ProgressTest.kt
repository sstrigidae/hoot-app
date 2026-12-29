package app.hibou.tracker.domain.sport

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressTest {
    private fun set(time: String, weightKg: Double? = null, reps: Int? = null, seconds: Int? = null) = WorkoutSet(
        exerciseId = "sample",
        at = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC),
        weightKg = weightKg,
        reps = reps,
        seconds = seconds,
    )

    private fun best(type: ExerciseType, vararg sets: WorkoutSet) =
        progress(type, sets.toList(), ZoneOffset.UTC).map { it.day.toString() to it.value.toDouble() }

    @Test
    fun weightExercisesShowTheHeaviestSetOfEachDayOldestFirst() {
        val result = best(
            ExerciseType.WEIGHT_REPS,
            set("2020-01-02T10:00:00", weightKg = 22.5, reps = 5),
            set("2020-01-01T10:00:00", weightKg = 20.0, reps = 12),
            set("2020-01-01T10:05:00", weightKg = 30.0, reps = 3),
        )

        assertEquals(listOf("2020-01-01" to 30.0, "2020-01-02" to 22.5), result)
    }

    @Test
    fun bodyweightExercisesShowRepsWhateverTheAddedWeight() {
        val result = best(
            ExerciseType.BODYWEIGHT_REPS,
            set("2020-01-01T10:00:00", reps = 10),
            set("2020-01-01T10:05:00", weightKg = 20.0, reps = 3),
        )

        assertEquals(listOf("2020-01-01" to 10.0), result)
    }

    @Test
    fun holdsShowSecondsWhateverTheAddedWeight() {
        val result = best(
            ExerciseType.HOLD,
            set("2020-01-01T10:00:00", seconds = 60),
            set("2020-01-01T10:05:00", weightKg = 10.0, seconds = 20),
            set("2020-01-02T10:00:00", weightKg = 5.0, seconds = 30),
        )

        assertEquals(listOf("2020-01-01" to 60.0, "2020-01-02" to 30.0), result)
    }

    @Test
    fun aDayStartsAtFour() {
        val sets = listOf(
            set("2020-01-02T03:59:59", reps = 12),
            set("2020-01-02T04:00:00", reps = 8),
        )

        val days = progress(ExerciseType.BODYWEIGHT_REPS, sets, ZoneOffset.UTC).map { it.day }

        assertEquals(listOf(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 2)), days)
    }

    @Test
    fun noSetsGiveNoDays() {
        assertEquals(emptyList<Pair<String, Double>>(), best(ExerciseType.HOLD))
    }
}
