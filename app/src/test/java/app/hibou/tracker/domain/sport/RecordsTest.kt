package app.hibou.tracker.domain.sport

import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    private fun set(weightKg: Double? = null, reps: Int? = null, seconds: Int? = null) =
        WorkoutSet(exerciseId = "sample", at = Instant.EPOCH, weightKg = weightKg, reps = reps, seconds = seconds)

    private fun assertRecords(type: ExerciseType, sets: List<WorkoutSet>, vararg expected: Pair<SetField, String>) {
        val actual = records(type, sets).mapValues { it.value.stripTrailingZeros() }
        assertEquals(expected.associate { it.first to BigDecimal(it.second).stripTrailingZeros() }, actual)
    }

    @Test
    fun weightAndRepsAreSeparateRecords() {
        val earlier = listOf(set(20.0, reps = 10), set(30.0, reps = 5))
        val type = ExerciseType.WEIGHT_REPS

        assertRecords(type, earlier, SetField.WEIGHT to "30", SetField.REPS to "10")
        assertTrue(isRecord(type, earlier, set(32.5, reps = 1)))
        assertTrue(isRecord(type, earlier, set(10.0, reps = 11)))
        assertFalse(isRecord(type, earlier, set(25.0, reps = 8)))
    }

    @Test
    fun repsAndAddedWeightAreSeparateRecords() {
        val earlier = listOf(set(reps = 8), set(5.0, reps = 3))
        val type = ExerciseType.BODYWEIGHT_REPS

        assertRecords(type, earlier, SetField.REPS to "8", SetField.ADDED_WEIGHT to "5")
        assertTrue(isRecord(type, earlier, set(reps = 9)))
        assertTrue(isRecord(type, earlier, set(7.5, reps = 1)))
        assertFalse(isRecord(type, earlier, set(2.5, reps = 6)))
    }

    @Test
    fun secondsAndAddedWeightAreSeparateRecords() {
        val earlier = listOf(set(seconds = 40), set(5.0, seconds = 10))
        val type = ExerciseType.HOLD

        assertRecords(type, earlier, SetField.SECONDS to "40", SetField.ADDED_WEIGHT to "5")
        assertTrue(isRecord(type, earlier, set(seconds = 41)))
        assertTrue(isRecord(type, earlier, set(6.0, seconds = 1)))
        assertFalse(isRecord(type, earlier, set(seconds = 30)))
    }

    @Test
    fun theFirstSetIsNoRecordEvenWithAddedWeight() {
        assertFalse(isRecord(ExerciseType.WEIGHT_REPS, emptyList(), set(20.0, reps = 10)))
        assertFalse(isRecord(ExerciseType.BODYWEIGHT_REPS, emptyList(), set(10.0, reps = 5)))
        assertFalse(isRecord(ExerciseType.HOLD, emptyList(), set(10.0, seconds = 20)))
    }

    @Test
    fun equallingARecordIsNoRecord() {
        assertFalse(isRecord(ExerciseType.WEIGHT_REPS, listOf(set(20.0, reps = 10)), set(20.0, reps = 10)))
        assertFalse(isRecord(ExerciseType.BODYWEIGHT_REPS, listOf(set(5.0, reps = 8)), set(5.0, reps = 8)))
        assertFalse(isRecord(ExerciseType.HOLD, listOf(set(5.0, seconds = 30)), set(5.0, seconds = 30)))
    }

    @Test
    fun theFirstAddedWeightIsARecord() {
        assertTrue(isRecord(ExerciseType.BODYWEIGHT_REPS, listOf(set(reps = 10)), set(5.0, reps = 3)))
        assertTrue(isRecord(ExerciseType.HOLD, listOf(set(seconds = 60)), set(5.0, seconds = 10)))
    }

    @Test
    fun deletingTheRecordSetBringsBackThePreviousRecord() {
        val previous = set(20.0, reps = 10)
        val best = set(30.0, reps = 12)
        val type = ExerciseType.WEIGHT_REPS
        assertRecords(type, listOf(previous, best), SetField.WEIGHT to "30", SetField.REPS to "12")

        assertRecords(type, listOf(previous), SetField.WEIGHT to "20", SetField.REPS to "10")
        assertTrue(isRecord(type, listOf(previous), set(25.0, reps = 10)))
    }
}
