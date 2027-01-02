package app.hibou.tracker.ui.common

import app.hibou.tracker.domain.ChartRange
import app.hibou.tracker.domain.percentChange
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeChartTest {
    // 2020-06-01 is a Monday.
    private fun labels(range: ChartRange, vararg dates: String) = dates.map { axisLabel(LocalDate.parse(it), range) }

    @Test
    fun `a week has a date under each day, with the month on its first`() {
        assertEquals(
            listOf(AxisLabel.DAY, AxisLabel.DAY_AND_MONTH, AxisLabel.DAY),
            labels(ChartRange.WEEK, "2020-05-31", "2020-06-01", "2020-06-02"),
        )
    }

    @Test
    fun `a month has a date under each Monday, with the month on its first one`() {
        assertEquals(
            listOf(null, AxisLabel.DAY_AND_MONTH, null, AxisLabel.DAY),
            labels(ChartRange.MONTH, "2020-05-31", "2020-06-01", "2020-06-02", "2020-06-08"),
        )
    }

    @Test
    fun `a year has each month`() {
        assertEquals(listOf(AxisLabel.MONTH, AxisLabel.MONTH), labels(ChartRange.YEAR, "2020-06-01", "2020-07-01"))
    }

    @Test
    fun `values written the same have the same height`() {
        assertEquals(shownValue(0.001), shownValue(0.004), 0.0)
        assertEquals(0.0, shownValue(0.004), 0.0)
        assertEquals(2.25, shownValue(2.25), 0.0)
        assertEquals(1.33, shownValue(1.3349), 0.0)
    }

    @Test
    fun `a line is scaled around its values, not from zero`() {
        assertEquals(78.0 to 3.0, lineScale(80.0, 85.0))
        assertEquals(79.0 to 1.0, lineScale(80.0, 80.0))
    }

    @Test
    fun `the bottom of a line is a multiple of the step, which grows when the top would not fit`() {
        // A step of 30 from 30 would end at 120, under the highest value.
        assertEquals(40.0 to 40.0, lineScale(50.0, 120.0))
    }

    @Test
    fun `the scale of a line does not go below zero`() {
        assertEquals(0.0 to 1.0, lineScale(0.0, 0.0))
        assertEquals(0.0 to 5.0, lineScale(0.5, 12.0))
    }

    @Test
    fun `grid lines are a round number apart and reach the highest value`() {
        assertEquals(
            listOf(1.0, 1.0, 2.0, 4.0, 50.0),
            listOf(0.0, 2.5, 4.25, 12.0, 150.0).map { gridStep(it) },
        )
    }

    @Test
    fun `averages that are written the same have no change`() {
        val previous = shownValue(0.083, 1)
        val average = shownValue(0.138, 1)

        assertEquals(previous, average, 0.0)
        assertEquals(0, percentChange(previous, average))
    }

    @Test
    fun `a tip is above its value while there is room`() {
        assertEquals(64f, tipTop(100f, 30f, 6f, below = true), 0f)
        assertEquals(64f, tipTop(100f, 30f, 6f, below = false), 0f)
    }

    @Test
    fun `without room a tip of a line goes under the dot and one of a bar stays at the top`() {
        assertEquals(22f, tipTop(16f, 30f, 6f, below = true), 0f)
        assertEquals(0f, tipTop(16f, 30f, 6f, below = false), 0f)
    }
}
