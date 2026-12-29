package app.hibou.tracker.domain.sport

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private val DAY_START = LocalTime.of(4, 0)

// Compares local clock time rather than subtracting 4 hours, so DST does not move the boundary.
fun dayOf(at: Instant, zone: ZoneId): LocalDate {
    val local = at.atZone(zone)
    val date = local.toLocalDate()
    return if (local.toLocalTime() < DAY_START) date.minusDays(1) else date
}

fun dayStart(day: LocalDate, zone: ZoneId): Instant = day.atTime(DAY_START).atZone(zone).toInstant()
