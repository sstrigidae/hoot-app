package app.hibou.tracker.domain.sport

import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

data class DayBest(val day: LocalDate, val value: BigDecimal)

/** The best weight, reps or seconds of each day, oldest first. Added weight does not count here. */
fun progress(type: ExerciseType, sets: List<WorkoutSet>, zone: ZoneId): List<DayBest> {
    // The first field of a type is the one that measures it.
    val field = type.fields.first()
    return sets.groupBy { dayOf(it.at, zone) }
        .mapNotNull { (day, ofDay) -> ofDay.mapNotNull(field::valueOf).maxOrNull()?.let { DayBest(day, it) } }
        .sortedBy { it.day }
}
