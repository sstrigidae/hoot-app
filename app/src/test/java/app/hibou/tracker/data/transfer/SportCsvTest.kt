package app.hibou.tracker.data.transfer

import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class SportCsvTest {
    private val zone = ZoneId.of("Europe/Kyiv")
    private val at = Instant.parse("2020-01-01T08:00:05Z")

    private fun exercise(id: String, type: ExerciseType, nameEn: String = id, nameUk: String = id) =
        Exercise(id, nameUk, nameEn, type, emptyMap())

    private fun rows(exercises: List<Exercise>, sets: List<WorkoutSet>, language: String = "en") =
        sportCsv(exercises, sets, language, zone).removeSuffix("\r\n").split("\r\n").drop(1)

    @Test
    fun theFileStartsWithABomAndTheColumns() {
        val bytes = sportCsv(emptyList(), emptyList(), "en", zone).toByteArray()

        assertEquals(listOf(0xEF, 0xBB, 0xBF), bytes.take(3).map { it.toInt() and 0xFF })
        assertEquals(
            "datetime,exercise,type,weight_kg,reps,seconds\r\n",
            String(bytes.drop(3).toByteArray()),
        )
    }

    @Test
    fun eachTypeFillsOnlyItsColumnsWithADecimalPointAndLocalTime() {
        val exercises = listOf(
            exercise("press", ExerciseType.WEIGHT_REPS),
            exercise("pull", ExerciseType.BODYWEIGHT_REPS),
            exercise("hang", ExerciseType.HOLD),
        )
        val sets = listOf(
            WorkoutSet(exerciseId = "press", at = at, weightKg = 102.5, reps = 8),
            WorkoutSet(exerciseId = "press", at = at, weightKg = 100.0, reps = 5),
            WorkoutSet(exerciseId = "pull", at = at, reps = 12),
            WorkoutSet(exerciseId = "hang", at = at, weightKg = 10.0, seconds = 20),
            WorkoutSet(exerciseId = "hang", at = at, seconds = 60),
        )

        assertEquals(
            listOf(
                "2020-01-01 10:00:05,press,WEIGHT_REPS,102.5,8,",
                "2020-01-01 10:00:05,press,WEIGHT_REPS,100,5,",
                "2020-01-01 10:00:05,pull,BODYWEIGHT_REPS,,12,",
                "2020-01-01 10:00:05,hang,HOLD,10,,20",
                "2020-01-01 10:00:05,hang,HOLD,,,60",
            ),
            rows(exercises, sets),
        )
    }

    @Test
    fun namesAreInTheLanguageAndEscaped() {
        val exercises = listOf(exercise("a", ExerciseType.HOLD, "Hold, \"long\"", "Вис"))
        val sets = listOf(WorkoutSet(exerciseId = "a", at = at, seconds = 1))

        assertEquals(listOf("2020-01-01 10:00:05,\"Hold, \"\"long\"\"\",HOLD,,,1"), rows(exercises, sets))
        assertEquals(listOf("2020-01-01 10:00:05,Вис,HOLD,,,1"), rows(exercises, sets, "uk"))
    }
}
