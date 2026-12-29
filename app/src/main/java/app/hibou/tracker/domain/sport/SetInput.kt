package app.hibou.tracker.domain.sport

import java.math.BigDecimal
import java.time.Instant

/** Far above any real value; keeps a pasted string of digits from being saved as Infinity. */
val MAX_VALUE = BigDecimal(10_000)

/** A value typed on the set screen. [fineStep] is the second, smaller pair of buttons. */
enum class SetField(
    val minimum: BigDecimal,
    val step: BigDecimal,
    val fineStep: BigDecimal?,
    val whole: Boolean,
    val optional: Boolean = false,
) {
    WEIGHT(BigDecimal.ZERO, BigDecimal("2.5"), BigDecimal.ONE, whole = false),
    ADDED_WEIGHT(BigDecimal.ZERO, BigDecimal("2.5"), BigDecimal.ONE, whole = false, optional = true),
    REPS(BigDecimal.ONE, BigDecimal.ONE, null, whole = true),
    SECONDS(BigDecimal.ONE, BigDecimal.ONE, null, whole = true),
}

val ExerciseType.fields: List<SetField>
    get() = when (this) {
        ExerciseType.WEIGHT_REPS -> listOf(SetField.WEIGHT, SetField.REPS)
        ExerciseType.BODYWEIGHT_REPS -> listOf(SetField.REPS, SetField.ADDED_WEIGHT)
        ExerciseType.HOLD -> listOf(SetField.SECONDS, SetField.ADDED_WEIGHT)
    }

private val NUMBER = Regex("""-?(\d+([.,]\d*)?|[.,]\d+)""")

/** Comma and dot are the same. Null when [text] is not a number. */
private fun number(text: CharSequence): BigDecimal? =
    text.toString().trim().takeIf(NUMBER::matches)?.replace(',', '.')?.toBigDecimal()

/** The typed value if the field accepts it. */
fun SetField.parse(text: CharSequence): BigDecimal? {
    val value = number(text) ?: return null
    if (value < minimum || value > MAX_VALUE) return null
    if (whole && !text.trim().all(Char::isDigit)) return null
    return value
}

/** An empty field is not an error: a required one only keeps the button off. */
fun SetField.isError(text: CharSequence) = text.isNotBlank() && parse(text) == null

fun isTooBig(text: CharSequence) = number(text)?.let { it > MAX_VALUE } == true

/** The value after a +/− button, kept within the limits. An empty field counts from zero. */
fun SetField.stepped(text: CharSequence, delta: BigDecimal): BigDecimal =
    ((number(text) ?: BigDecimal.ZERO) + delta).coerceIn(minimum, MAX_VALUE)

fun BigDecimal.toFieldText(separator: Char): String =
    stripTrailingZeros().toPlainString().replace('.', separator)

/** What a field starts with, taken from an earlier set. Null leaves it empty. */
fun SetField.valueOf(set: WorkoutSet): BigDecimal? = when (this) {
    SetField.WEIGHT -> set.weightKg?.toBigDecimal()
    SetField.ADDED_WEIGHT -> set.weightKg?.takeIf { it > 0 }?.toBigDecimal()
    SetField.REPS -> set.reps?.toBigDecimal()
    SetField.SECONDS -> set.seconds?.toBigDecimal()
}

/** Null while the typed values cannot be saved. No added weight and zero are stored the same way. */
fun typedSet(exercise: Exercise, texts: Map<SetField, CharSequence>, at: Instant): WorkoutSet? {
    val values = exercise.type.fields.associateWith { field ->
        val text = texts[field] ?: ""
        if (field.optional && text.isBlank()) BigDecimal.ZERO else field.parse(text) ?: return null
    }
    return WorkoutSet(
        exerciseId = exercise.id,
        at = at,
        weightKg = values[SetField.WEIGHT]?.toDouble()
            ?: values[SetField.ADDED_WEIGHT]?.toDouble()?.takeIf { it > 0 },
        reps = values[SetField.REPS]?.toInt(),
        seconds = values[SetField.SECONDS]?.toInt(),
    )
}

/** Whether the values of a saved set are those an exercise of [type] records. */
fun WorkoutSet.fits(type: ExerciseType) = when (type) {
    ExerciseType.WEIGHT_REPS -> weightKg != null && reps != null && seconds == null
    ExerciseType.BODYWEIGHT_REPS -> reps != null && seconds == null
    ExerciseType.HOLD -> seconds != null && reps == null
}
