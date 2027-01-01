package app.hibou.tracker.domain.sport

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** [load] is the sets of one zone in the week that starts on [monday], weighted by involvement. */
data class WeekLoad(val monday: LocalDate, val load: Double, val isCurrent: Boolean)

/** Every week from the first one with a set for [muscle] up to the current one, oldest first. */
fun weeklyLoad(
    muscle: MuscleZone,
    exercises: List<Exercise>,
    sets: List<WorkoutSet>,
    now: Instant,
    zone: ZoneId,
): List<WeekLoad> {
    val byId = exercises.associateBy { it.id }
    fun weekOf(at: Instant) = dayOf(at, zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    val loads = sets
        .mapNotNull { set -> byId[set.exerciseId]?.zones?.get(muscle)?.let { weekOf(set.at) to it.weight } }
        .groupingBy { it.first }
        .fold(0.0) { load, (_, weight) -> load + weight }
    val first = loads.keys.minOrNull() ?: return emptyList()
    val current = weekOf(now)
    return generateSequence(first) { it.plusWeeks(1) }
        .takeWhile { it <= current }
        .map { WeekLoad(it, loads[it] ?: 0.0, it == current) }
        .toList()
}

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
