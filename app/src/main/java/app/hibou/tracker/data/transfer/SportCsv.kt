package app.hibou.tracker.data.transfer

import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.fields
import app.hibou.tracker.domain.sport.typedSet
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId

private val COLUMNS = listOf("datetime", "exercise", "type", "weight_kg", "reps", "seconds")

/** One set of a file. The exercise of [set] is not known yet, only its name and type. */
data class SportCsvRow(val exercise: String, val type: ExerciseType, val set: WorkoutSet)

sealed interface SportCsv {
    data class Valid(val rows: List<SportCsvRow>) : SportCsv

    data class Invalid(val line: Int, val error: CsvError) : SportCsv
}

/** Every row of the file, or its first error. Times are local to [zone]. */
fun parseSportCsv(text: String, exercises: List<Exercise>, zone: ZoneId, now: Instant): SportCsv {
    val typesByName = exercises.flatMap { listOf(it.nameUk to it.type, it.nameEn to it.type) }
        .groupBy({ it.first }, { it.second })
    val records = parseCsv(text)
    if (records.firstOrNull()?.fields != COLUMNS) {
        return SportCsv.Invalid(records.firstOrNull()?.line ?: 1, CsvError.NO_HEADER)
    }
    val rows = records.drop(1).map { (line, fields) ->
        fun invalid(error: CsvError) = SportCsv.Invalid(line, error)

        if (fields == null) return invalid(CsvError.QUOTES)
        if (fields.size != COLUMNS.size) return invalid(CsvError.COLUMNS)
        val at = time(fields[0], zone)?.toInstant() ?: return invalid(CsvError.DATE)
        if (at > now) return invalid(CsvError.IN_FUTURE)
        val name = fields[1].trim()
        if (name.isEmpty()) return invalid(CsvError.EMPTY_NAME)
        val type = ExerciseType.entries.find { it.name == fields[2] } ?: return invalid(CsvError.TYPE)
        if (typesByName[name]?.contains(type) == false) return invalid(CsvError.OTHER_TYPE)
        val set = set(type, at, weight = fields[3], reps = fields[4], seconds = fields[5])
            ?: return invalid(CsvError.VALUES)
        SportCsvRow(name, type, set)
    }
    return SportCsv.Valid(rows)
}

/** By the rules of the set screen. Null if a value is wrong, missing or not one of the [type]. */
private fun set(type: ExerciseType, at: Instant, weight: String, reps: String, seconds: String): WorkoutSet? {
    if (reps.isNotBlank() && SetField.REPS !in type.fields) return null
    if (seconds.isNotBlank() && SetField.SECONDS !in type.fields) return null
    val texts = mapOf(
        SetField.WEIGHT to weight,
        SetField.ADDED_WEIGHT to weight,
        SetField.REPS to reps,
        SetField.SECONDS to seconds,
    )
    return typedSet(Exercise("", "", "", type, emptyMap()), texts, at)
}

/** Every set as one row, in the given order. Names are in [language], times are local to [zone]. */
fun sportCsv(exercises: List<Exercise>, sets: List<WorkoutSet>, language: String, zone: ZoneId): String {
    val byId = exercises.associateBy { it.id }
    val rows = sets.mapNotNull { set ->
        val exercise = byId[set.exerciseId] ?: return@mapNotNull null
        csvLine(
            listOf(
                CSV_TIME.format(set.at.atZone(zone)),
                exercise.name(language),
                exercise.type.name,
                set.weightKg?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty(),
                set.reps?.toString().orEmpty(),
                set.seconds?.toString().orEmpty(),
            ),
        )
    }
    return BOM + csvLine(COLUMNS) + rows.joinToString("")
}
