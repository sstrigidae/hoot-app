package app.hibou.tracker.domain.sport

import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetInputTest {
    private val at = Instant.parse("2020-01-01T08:00:00Z")

    private fun exercise(type: ExerciseType) =
        Exercise("sample", "Приклад", "Sample", type, mapOf(MuscleZone.CORE to Involvement.PRIMARY))

    private fun typed(type: ExerciseType, vararg texts: Pair<SetField, String>) =
        typedSet(exercise(type), texts.toMap(), at)

    private fun set(weightKg: Double? = null, reps: Int? = null, seconds: Int? = null) =
        WorkoutSet(exerciseId = "sample", at = at, weightKg = weightKg, reps = reps, seconds = seconds)

    private fun stepped(field: SetField, text: String, delta: String) =
        field.stepped(text, BigDecimal(delta)).toFieldText(',')

    @Test
    fun eachTypeHasItsFieldsAndSteps() {
        assertEquals(listOf(SetField.WEIGHT, SetField.REPS), ExerciseType.WEIGHT_REPS.fields)
        assertEquals(listOf(SetField.REPS, SetField.ADDED_WEIGHT), ExerciseType.BODYWEIGHT_REPS.fields)
        assertEquals(listOf(SetField.SECONDS, SetField.ADDED_WEIGHT), ExerciseType.HOLD.fields)
        assertEquals(
            listOf("2.5" to "1", "2.5" to "1", "1" to "null", "1" to "null"),
            SetField.entries.map { it.step.toString() to it.fineStep.toString() },
        )
    }

    @Test
    fun commaAndDotAreTheSame() {
        assertEquals(set(weightKg = 102.5, reps = 3), typed(ExerciseType.WEIGHT_REPS, SetField.WEIGHT to "102,5", SetField.REPS to "3"))
        assertEquals(set(weightKg = 102.5, reps = 3), typed(ExerciseType.WEIGHT_REPS, SetField.WEIGHT to "102.5", SetField.REPS to "3"))
    }

    @Test
    fun zeroOrEmptyAddedWeightIsNoWeight() {
        for (weight in listOf("", "0", "0,0")) {
            assertEquals(set(reps = 8), typed(ExerciseType.BODYWEIGHT_REPS, SetField.REPS to "8", SetField.ADDED_WEIGHT to weight))
            assertEquals(set(seconds = 60), typed(ExerciseType.HOLD, SetField.SECONDS to "60", SetField.ADDED_WEIGHT to weight))
        }
        assertEquals(set(weightKg = 10.0, seconds = 20), typed(ExerciseType.HOLD, SetField.SECONDS to "20", SetField.ADDED_WEIGHT to "10"))
    }

    @Test
    fun zeroIsKeptAsARequiredWeight() {
        assertEquals(set(weightKg = 0.0, reps = 10), typed(ExerciseType.WEIGHT_REPS, SetField.WEIGHT to "0", SetField.REPS to "10"))
    }

    @Test
    fun emptyRequiredAndWrongValuesAreNotSaved() {
        assertNull(typed(ExerciseType.WEIGHT_REPS, SetField.WEIGHT to "", SetField.REPS to "10"))
        assertNull(typed(ExerciseType.WEIGHT_REPS, SetField.WEIGHT to "20", SetField.REPS to ""))
        assertNull(typed(ExerciseType.HOLD, SetField.SECONDS to "0"))
        assertNull(typed(ExerciseType.BODYWEIGHT_REPS, SetField.REPS to "8", SetField.ADDED_WEIGHT to "-1"))
        for (text in listOf("abc", "1,2,3", "NaN", "Infinity", "1e3", "-", ",")) {
            assertNull(text, SetField.WEIGHT.parse(text))
        }
        for (text in listOf("0", "-2", "2,5", "2.0", "99999999999")) {
            assertNull(text, SetField.REPS.parse(text))
        }
    }

    @Test
    fun absurdValuesAreRejected() {
        val pasted = "9".repeat(400)
        assertNull(typed(ExerciseType.WEIGHT_REPS, SetField.WEIGHT to pasted, SetField.REPS to "3"))
        assertNull(typed(ExerciseType.BODYWEIGHT_REPS, SetField.REPS to "8", SetField.ADDED_WEIGHT to pasted))
        for (field in SetField.entries) {
            assertNull(field.parse("10001"))
            assertTrue(isTooBig(pasted))
            assertEquals(MAX_VALUE, field.parse("10000"))
        }
        assertEquals("10000", stepped(SetField.WEIGHT, pasted, "2.5"))
    }

    @Test
    fun onlyTypedWrongValuesAreErrors() {
        assertFalse(SetField.REPS.isError(""))
        assertTrue(SetField.REPS.isError("0"))
        assertTrue(SetField.WEIGHT.isError("-1"))
        assertFalse(SetField.WEIGHT.isError("0"))
    }

    @Test
    fun buttonsStepFromTheValueAndStopAtTheMinimum() {
        assertEquals("26,5", stepped(SetField.WEIGHT, "24", "2.5"))
        assertEquals("25", stepped(SetField.WEIGHT, "24", "1"))
        assertEquals("1,1", stepped(SetField.WEIGHT, "0,1", "1"))
        assertEquals("0", stepped(SetField.WEIGHT, "2", "-2.5"))
        assertEquals("1", stepped(SetField.REPS, "1", "-1"))
        assertEquals("100", stepped(SetField.SECONDS, "99", "1"))
    }

    @Test
    fun emptyFieldStepsFromZero() {
        assertEquals("2,5", stepped(SetField.WEIGHT, "", "2.5"))
        assertEquals("1", stepped(SetField.REPS, "", "1"))
        assertEquals("1", stepped(SetField.SECONDS, "", "-1"))
    }

    @Test
    fun fieldsStartFromAnEarlierSet() {
        val weighted = set(weightKg = 10.0, seconds = 20)
        assertEquals("10", SetField.ADDED_WEIGHT.valueOf(weighted)?.toFieldText(','))
        assertEquals("20", SetField.SECONDS.valueOf(weighted)?.toFieldText(','))
        assertNull(SetField.ADDED_WEIGHT.valueOf(set(reps = 8)))
        assertEquals("102,5", SetField.WEIGHT.valueOf(set(weightKg = 102.5, reps = 3))?.toFieldText(','))
        assertEquals("0", SetField.WEIGHT.valueOf(set(weightKg = 0.0, reps = 3))?.toFieldText(','))
    }
}
