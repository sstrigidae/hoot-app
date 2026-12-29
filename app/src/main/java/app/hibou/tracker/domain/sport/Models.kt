package app.hibou.tracker.domain.sport

import java.time.Instant
import java.util.UUID

enum class MuscleZone {
    CHEST, FRONT_DELT, SIDE_DELT, REAR_DELT, TRAPS, LATS, LOWER_BACK, BICEPS, TRICEPS, FOREARMS,
    CORE, GLUTES, QUADS, HAMSTRINGS, CALVES,
}

enum class Involvement(val weight: Double) { PRIMARY(1.0), SECONDARY(0.5), MINOR(0.25) }

enum class ExerciseType { WEIGHT_REPS, BODYWEIGHT_REPS, HOLD }

const val CUSTOM_PREFIX = "custom:"

fun newCustomId() = "$CUSTOM_PREFIX${UUID.randomUUID()}"

data class Exercise(
    val id: String,
    val nameUk: String,
    val nameEn: String,
    val type: ExerciseType,
    val zones: Map<MuscleZone, Involvement>,
    /** Difficulty from 1 to 4; for a weighted exercise it is the technique. Null when not rated. */
    val level: Int? = null,
) {
    val isCustom get() = id.startsWith(CUSTOM_PREFIX)

    fun name(language: String) = if (language == "uk") nameUk else nameEn

    /** The English name to show under [name]; null where it would add nothing. */
    fun englishSubtitle(language: String) = nameEn.takeIf { language == "uk" && nameEn != nameUk }
}

data class WorkoutSet(
    val id: Long = 0,
    val exerciseId: String,
    val at: Instant,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val seconds: Int? = null,
)
