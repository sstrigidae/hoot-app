package app.hibou.tracker.domain.sport

import java.time.Instant
import java.time.ZoneId

val PERIODS = listOf(1, 3, 7, 14, 30)
const val DEFAULT_PERIOD = 7

private const val MOST_LOADED_SIZE = 3

/**
 * Load of every zone over the last [days] days, today included, relative to the most loaded zone.
 * Each set counts once with the weight of the involvement, whatever its reps or seconds.
 */
fun zoneIntensity(
    exercises: List<Exercise>,
    sets: List<WorkoutSet>,
    days: Int,
    now: Instant,
    zone: ZoneId,
): Map<MuscleZone, Float> {
    val byId = exercises.associateBy { it.id }
    val today = dayOf(now, zone)
    val period = today.minusDays(days - 1L)..today
    val loads = sets.filter { dayOf(it.at, zone) in period }
        .flatMap { byId[it.exerciseId]?.zones?.entries.orEmpty() }
        .groupingBy { it.key }
        .fold(0.0) { load, (_, involvement) -> load + involvement.weight }
    val max = loads.values.maxOrNull() ?: 1.0
    return MuscleZone.entries.associateWith { ((loads[it] ?: 0.0) / max).toFloat() }
}

/** Up to three zones with the highest load, the highest first. */
fun mostLoaded(intensity: Map<MuscleZone, Float>): List<MuscleZone> =
    intensity.filterValues { it > 0f }.entries
        .sortedByDescending { it.value }
        .take(MOST_LOADED_SIZE)
        .map { it.key }

fun notLoaded(intensity: Map<MuscleZone, Float>): List<MuscleZone> =
    intensity.filterValues { it == 0f }.keys.toList()
