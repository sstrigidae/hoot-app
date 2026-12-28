package app.hibou.tracker.ui.sport

import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class SetValueTest {
    private fun value(
        type: ExerciseType,
        weightKg: Double? = null,
        reps: Int? = null,
        seconds: Int? = null,
        language: String = "uk",
    ) = setValue(
        type,
        WorkoutSet(exerciseId = "x", at = Instant.EPOCH, weightKg = weightKg, reps = reps, seconds = seconds),
        Locale.forLanguageTag(language),
        "%1\$d с",
    )

    @Test
    fun valuesAreWrittenAsInTheDesign() {
        assertEquals("24 × 10", value(ExerciseType.WEIGHT_REPS, weightKg = 24.0, reps = 10))
        assertEquals("8", value(ExerciseType.BODYWEIGHT_REPS, reps = 8))
        assertEquals("+10 × 8", value(ExerciseType.BODYWEIGHT_REPS, weightKg = 10.0, reps = 8))
        assertEquals("60 с", value(ExerciseType.HOLD, seconds = 60))
        assertEquals("+10 × 20 с", value(ExerciseType.HOLD, weightKg = 10.0, seconds = 20))
    }

    @Test
    fun zeroIsShownOnlyAsARequiredWeight() {
        assertEquals("0 × 10", value(ExerciseType.WEIGHT_REPS, weightKg = 0.0, reps = 10))
        assertEquals("8", value(ExerciseType.BODYWEIGHT_REPS, weightKg = 0.0, reps = 8))
    }

    @Test
    fun decimalSeparatorFollowsTheLanguage() {
        assertEquals("102,5 × 3", value(ExerciseType.WEIGHT_REPS, weightKg = 102.5, reps = 3))
        assertEquals("1022.5 × 3", value(ExerciseType.WEIGHT_REPS, weightKg = 1022.5, reps = 3, language = "en"))
    }
}
