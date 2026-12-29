package app.hibou.tracker.domain.sport

import java.math.BigDecimal

/**
 * The best value of every field of [type] among the sets of one exercise.
 * A field without a value, such as added weight never used, is missing.
 */
fun records(type: ExerciseType, sets: List<WorkoutSet>): Map<SetField, BigDecimal> =
    type.fields.mapNotNull { field ->
        sets.mapNotNull { field.valueOf(it) }.maxOrNull()?.let { field to it }
    }.toMap()

/**
 * Whether [set] beats a record of the [earlier] sets of its exercise. The very first set beats none;
 * the first added weight after sets without it does.
 */
fun isRecord(type: ExerciseType, earlier: List<WorkoutSet>, set: WorkoutSet): Boolean {
    if (earlier.isEmpty()) return false
    val best = records(type, earlier)
    return type.fields.any { field ->
        val value = field.valueOf(set)
        value != null && value > (best[field] ?: BigDecimal.ZERO)
    }
}
