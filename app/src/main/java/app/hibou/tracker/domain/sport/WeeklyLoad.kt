package app.hibou.tracker.domain.sport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The sets of [muscle] on each day that has them, weighted by involvement. */
fun dailyLoad(muscle: MuscleZone, exercises: List<Exercise>, sets: List<WorkoutSet>, zone: ZoneId): Map<LocalDate, Double> {
    val byId = exercises.associateBy { it.id }
    return sets
        .mapNotNull { set -> byId[set.exerciseId]?.zones?.get(muscle)?.let { dayOf(set.at, zone) to it.weight } }
        .groupingBy { it.first }
        .fold(0.0) { load, (_, weight) -> load + weight }
}

/** The most loaded zone of the last week, or the chest without sets. */
fun typicalZone(exercises: List<Exercise>, sets: List<WorkoutSet>, now: Instant, zone: ZoneId): MuscleZone =
    mostLoaded(zoneIntensity(exercises, sets, DEFAULT_PERIOD, now, zone)).firstOrNull() ?: MuscleZone.CHEST
