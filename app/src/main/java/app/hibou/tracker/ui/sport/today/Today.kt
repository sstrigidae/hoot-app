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

/** All workouts of one day taken together. */
data class WorkoutDay(
    val date: LocalDate,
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
    /** The last day with sets before today. */
    val past: WorkoutDay? = null,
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
    val day = dayOf(now, zone)
    val earlier = sets.filter { dayOf(it.at, zone) < day }
    val last = earlier.maxOfOrNull { it.at }?.let { dayOf(it, zone) }
    val past = workoutDays(exercises, earlier.filter { dayOf(it.at, zone) == last }, zone).firstOrNull()
    return Today(sets.isNotEmpty(), dayWorkouts(exercises, sets, day, zone), period, intensity, past)
}

/** Every day that has sets, newest first. */
fun workoutDays(exercises: List<Exercise>, sets: List<WorkoutSet>, zone: ZoneId): List<WorkoutDay> =
    sets.groupBy { dayOf(it.at, zone) }.entries
        .sortedByDescending { it.key }
        .map { (date, daySets) ->
            val workouts = dayWorkouts(exercises, daySets, date, zone)
            // The workouts are newest first, so the sets of one exercise have to be put back in order.
            val groups = workouts.flatMap { it.exercises }.groupBy { it.exercise.id }.values.map { parts ->
                TodayExercise(parts.first().exercise, parts.flatMap { it.sets }.sortedBy { it.at })
            }
            WorkoutDay(date, workouts.sumOf { it.minutes }, groups)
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
