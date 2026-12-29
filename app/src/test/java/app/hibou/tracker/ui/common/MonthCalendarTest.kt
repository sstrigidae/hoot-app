package app.hibou.tracker.ui.common

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class MonthCalendarTest {
    @Test
    fun weeksStartOnMondayAndAreFullRows() {
        // 1 January 2020 was a Wednesday.
        val weeks = monthWeeks(YearMonth.of(2020, 1))

        assertEquals(listOf(null, null, 1, 2, 3, 4, 5), weeks.first().map { it?.dayOfMonth })
        assertEquals(listOf(27, 28, 29, 30, 31, null, null), weeks.last().map { it?.dayOfMonth })
        assertEquals(List(weeks.size) { 7 }, weeks.map { it.size })
    }

    @Test
    fun aMonthThatStartsOnMondayHasNoLeadingGap() {
        val weeks = monthWeeks(YearMonth.of(2021, 2))

        assertEquals(LocalDate.of(2021, 2, 1), weeks.first().first())
        assertEquals(4, weeks.size)
    }
}
