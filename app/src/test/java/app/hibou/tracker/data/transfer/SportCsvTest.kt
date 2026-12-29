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

    private val header = "datetime,exercise,type,weight_kg,reps,seconds\n"
    private val good = "2020-01-01 10:00:05,New press,WEIGHT_REPS,102.5,8,\n"

    private fun parse(text: String) = parseSportCsv(
        text,
        listOf(exercise("press", ExerciseType.WEIGHT_REPS, "Press", "Жим")),
        zone,
        now = Instant.parse("2020-01-02T00:00:00Z"),
    )

    private fun errorOf(row: String) = (parse(header + good + row) as SportCsv.Invalid).also {
        assertEquals(3, it.line)
    }.error

    @Test
    fun rowsAreRead() {
        val rows = listOf(
            SportCsvRow(
                "New press",
                ExerciseType.WEIGHT_REPS,
                WorkoutSet(exerciseId = "", at = at, weightKg = 102.5, reps = 8),
            ),
            SportCsvRow(
                "Hang",
                ExerciseType.HOLD,
                WorkoutSet(exerciseId = "", at = at, seconds = 60),
            ),
        )

        assertEquals(SportCsv.Valid(rows), parse(header + good + "2020-01-01 10:00:05, Hang ,HOLD,,,60"))
        assertEquals(SportCsv.Valid(emptyList()), parse(header))
    }

    @Test
    fun aFileWithoutTheHeaderIsRefused() {
        assertEquals(SportCsv.Invalid(1, CsvError.NO_HEADER), parse(""))
        assertEquals(SportCsv.Invalid(1, CsvError.NO_HEADER), parse(good))
    }

    @Test
    fun aBadRowIsNamedByItsLine() {
        assertEquals(CsvError.QUOTES, errorOf("2020-01-01 10:00:05,\"Press,WEIGHT_REPS,1,1,"))
        assertEquals(CsvError.COLUMNS, errorOf("2020-01-01 10:00:05,Press,WEIGHT_REPS,1,1"))
        assertEquals(CsvError.DATE, errorOf("2020-02-30 10:00:05,Press,WEIGHT_REPS,1,1,"))
        assertEquals(CsvError.IN_FUTURE, errorOf("2020-01-03 10:00:05,Press,WEIGHT_REPS,1,1,"))
        assertEquals(CsvError.EMPTY_NAME, errorOf("2020-01-01 10:00:05, ,WEIGHT_REPS,1,1,"))
        assertEquals(CsvError.TYPE, errorOf("2020-01-01 10:00:05,Press,RUN,1,1,"))
        assertEquals(CsvError.OTHER_TYPE, errorOf("2020-01-01 10:00:05,Press,HOLD,,,1"))
        assertEquals(CsvError.OTHER_TYPE, errorOf("2020-01-01 10:00:05,Жим,HOLD,,,1"))
    }

    @Test
    fun yearsOutside1970To9999AreRefused() {
        for (time in listOf("1969-12-31 23:59:59", "-2020-01-01 10:00:05", "+10000-01-01 10:00:05")) {
            assertEquals(CsvError.DATE, errorOf("$time,Press,WEIGHT_REPS,1,1,"))
        }
    }

    @Test
    fun theValuesMustBeThoseOfTheType() {
        listOf(
            "WEIGHT_REPS,,5,",
            "WEIGHT_REPS,10,,",
            "WEIGHT_REPS,10,5,5",
            "WEIGHT_REPS,-1,5,",
            "WEIGHT_REPS,10001,5,",
            "WEIGHT_REPS,10,0,",
            "WEIGHT_REPS,10,2.5,",
            "WEIGHT_REPS,heavy,5,",
            "BODYWEIGHT_REPS,,,5",
            "HOLD,,5,5",
            "HOLD,,,",
        ).forEach { assertEquals(it, CsvError.VALUES, errorOf("2020-01-01 10:00:05,Other,$it")) }
    }
}
