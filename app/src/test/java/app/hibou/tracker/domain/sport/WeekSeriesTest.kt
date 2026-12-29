package app.hibou.tracker.domain.sport

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekSeriesTest {
    // A Wednesday.
    private val today = LocalDate.of(2020, 1, 15)

    private fun days(vararg dates: String) = dates.mapTo(mutableSetOf(), LocalDate::parse)

    @Test
    fun aWeekNeedsTheGoalOfDays() {
        val days = days("2020-01-06", "2020-01-08", "2020-01-12")

        assertEquals(1, weekSeries(days, 3, today))
        assertEquals(0, weekSeries(days, 4, today))
    }

    @Test
    fun anUnfinishedCurrentWeekDoesNotBreakTheSeries() {
        val days = days("2019-12-30", "2019-12-31", "2020-01-06", "2020-01-07", "2020-01-13")

        assertEquals(2, weekSeries(days, 2, today))
    }

    @Test
    fun aCountedCurrentWeekIsAdded() {
        val days = days("2020-01-06", "2020-01-07", "2020-01-13", "2020-01-14")

        assertEquals(2, weekSeries(days, 2, today))
    }

    @Test
    fun aMissedWeekBreaksTheSeries() {
        val days = days("2019-12-23", "2019-12-24", "2020-01-06", "2020-01-07")

        assertEquals(1, weekSeries(days, 2, today))
        assertEquals(0, weekSeries(days, 2, today.plusWeeks(1)))
    }

    @Test
    fun noDaysIsNoSeries() {
        assertEquals(0, weekSeries(emptySet(), 1, today))
    }
}
