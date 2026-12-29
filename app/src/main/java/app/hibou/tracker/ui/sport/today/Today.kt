package app.hibou.tracker.ui.sport.today

import app.hibou.tracker.domain.sport.DEFAULT_PERIOD
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.domain.sport.workouts
import app.hibou.tracker.domain.sport.zoneIntensity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class TodayExercise(
    val exercise: Exercise,
    /** Oldest first. */
    val sets: List<WorkoutSet>,
)

data class TodayWorkout(
    /** 1 for the first workout of the day. */
    val number: Int,
    val minutes: Long,
    /** The most recently done exercise first. */
    val exercises: List<TodayExercise>,
)

data class Today(
    val hasAnySets: Boolean,
    /** Newest first. */
    val workouts: List<TodayWorkout>,
    /** Days shown on the body map. */
    val period: Int,
    val intensity: Map<MuscleZone, Float>,
) {
    // A sum of the shown numbers, so the title always matches the workout rows.
    val minutes: Long get() = workouts.sumOf { it.minutes }
}

fun today(
    exercises: List<Exercise>,
    sets: List<WorkoutSet>,
    now: Instant,
    zone: ZoneId,
    period: Int = DEFAULT_PERIOD,
): Today {
    val intensity = zoneIntensity(exercises, sets, period, now, zone)
    return Today(sets.isNotEmpty(), dayWorkouts(exercises, sets, dayOf(now, zone), zone), period, intensity)
}

/** The workouts of one [day], newest first. */
fun dayWorkouts(
    exercises: List<Exercise>,
    sets: List<WorkoutSet>,
    day: LocalDate,
    zone: ZoneId,
): List<TodayWorkout> {
    val byId = exercises.associateBy { it.id }
    val daySets = sets.filter { dayOf(it.at, zone) == day }
    return workouts(daySets, zone).mapIndexed { index, workout ->
        val groups = workout.sets.groupBy { it.exerciseId }.values
            .sortedByDescending { it.last().at }
            .mapNotNull { own -> byId[own.first().exerciseId]?.let { TodayExercise(it, own) } }
        TodayWorkout(index + 1, workout.duration.toMinutes(), groups)
    }.asReversed()
}
