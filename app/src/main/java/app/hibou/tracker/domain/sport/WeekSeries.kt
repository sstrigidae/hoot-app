package app.hibou.tracker.domain.sport

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Monday to Sunday weeks in a row with at least [goal] of the training [days]. The week of [today]
 * counts once it has them, and does not break the series before that.
 */
fun weekSeries(days: Set<LocalDate>, goal: Int, today: LocalDate): Int {
    fun monday(date: LocalDate) = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    val counted = days.groupingBy(::monday).eachCount().filterValues { it >= goal }.keys
    val current = monday(today)
    val last = if (current in counted) current else current.minusWeeks(1)
    return generateSequence(last) { it.minusWeeks(1) }.takeWhile { it in counted }.count()
}
