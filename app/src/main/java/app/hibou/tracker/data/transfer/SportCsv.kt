package app.hibou.tracker.data.transfer

import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.WorkoutSet
import java.math.BigDecimal
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Without it Excel does not read Cyrillic in a UTF-8 file. */
private const val BOM = "\uFEFF"

private val DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

/** Every set as one row, in the given order. Names are in [language], times are local to [zone]. */
fun sportCsv(exercises: List<Exercise>, sets: List<WorkoutSet>, language: String, zone: ZoneId): String {
    val byId = exercises.associateBy { it.id }
    val rows = sets.mapNotNull { set ->
        val exercise = byId[set.exerciseId] ?: return@mapNotNull null
        csvLine(
            listOf(
                DATE_TIME.format(set.at.atZone(zone)),
                exercise.name(language),
                exercise.type.name,
                set.weightKg?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty(),
                set.reps?.toString().orEmpty(),
                set.seconds?.toString().orEmpty(),
            ),
        )
    }
    val header = csvLine(listOf("datetime", "exercise", "type", "weight_kg", "reps", "seconds"))
    return BOM + header + rows.joinToString("")
}
