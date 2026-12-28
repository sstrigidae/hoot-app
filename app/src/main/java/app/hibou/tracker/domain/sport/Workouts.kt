package app.hibou.tracker.domain.sport

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

private val MAX_PAUSE = Duration.ofMinutes(90)
private val LAST_SET_TIME = Duration.ofMinutes(3)

data class Workout(val day: LocalDate, val sets: List<WorkoutSet>) {
    val duration: Duration
        get() = Duration.between(sets.first().at, sets.last().at) + LAST_SET_TIME
}

/** Workouts from oldest to newest, each with its sets in time order. */
fun workouts(sets: List<WorkoutSet>, zone: ZoneId): List<Workout> {
    val result = mutableListOf<Workout>()
    var current = mutableListOf<WorkoutSet>()
    var day: LocalDate? = null
    for (set in sets.sortedBy { it.at }) {
        val setDay = dayOf(set.at, zone)
        if (setDay != day || Duration.between(current.last().at, set.at) > MAX_PAUSE) {
            current = mutableListOf()
            day = setDay
            result += Workout(setDay, current)
        }
        current += set
    }
    return result
}
