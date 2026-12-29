package app.hibou.tracker.ui.sport

import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.WorkoutSet
import java.text.NumberFormat
import java.util.Locale

/** The one way a set is written everywhere: "24 × 10", "8", "+10 × 8", "60 с", "+10 × 20 с". */
fun setValue(type: ExerciseType, set: WorkoutSet, locale: Locale, secondsPattern: String): String {
    val amount = if (type == ExerciseType.HOLD) {
        secondsPattern.format(locale, set.seconds)
    } else {
        set.reps.toString()
    }
    val weight = set.weightKg?.takeIf { type == ExerciseType.WEIGHT_REPS || it > 0 } ?: return amount
    val sign = if (type == ExerciseType.WEIGHT_REPS) "" else "+"
    return "$sign${weightText(weight, locale)} × $amount"
}

fun weightText(weight: Double, locale: Locale): String = NumberFormat.getNumberInstance(locale).apply {
    isGroupingUsed = false
    maximumFractionDigits = 2
}.format(weight)
