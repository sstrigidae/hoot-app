package app.hibou.tracker.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChartSeriesTest {
    private val today = LocalDate.parse("2020-03-02")

    private fun slots(
        vararg days: Pair<String, Double>,
        range: ChartRange = ChartRange.WEEK,
        empty: Double? = 0.0,
        merge: (List<Double>) -> Double = { it.sum() },
    ) = chartSlots(days.associate { LocalDate.parse(it.first) to it.second }, range, today, empty, merge)

    private fun series(vararg values: Double?) =
        values.mapIndexed { index, value -> Slot(today.plusDays(index.toLong()), value) }

    @Test
    fun `less data than the window is padded with nulls, not zeros`() {
        val result = slots("2020-02-28" to 2.0, "2020-03-01" to 1.0)

        assertEquals(LocalDate.parse("2020-02-25"), result.first().start)
        assertEquals(today, result.last().start)
        assertEquals(listOf(null, null, null, 2.0, 0.0, 1.0, 0.0), result.map { it.value })
    }

    @Test
    fun `a day without data is null when empty is null`() {
        val result = slots("2020-02-28" to 2.0, "2020-03-01" to 1.0, empty = null)

        assertEquals(listOf(null, null, null, 2.0, null, 1.0, null), result.map { it.value })
    }

    @Test
    fun `without data every place is null`() {
        assertEquals(List(7) { null }, slots().map { it.value })
    }

    @Test
    fun `data older than the window starts the series`() {
        val result = slots("2020-01-31" to 1.0)

        assertEquals(LocalDate.parse("2020-01-31"), result.first().start)
        assertEquals(32, result.size)
    }

    @Test
    fun `a year is made of months`() {
        val days = arrayOf("2019-12-31" to 5.0, "2020-02-01" to 2.0, "2020-02-29" to 3.0)

        val sums = slots(*days, range = ChartRange.YEAR)
        assertEquals(12, sums.size)
        assertEquals(LocalDate.parse("2019-04-01"), sums.first().start)
        assertEquals(LocalDate.parse("2020-03-01"), sums.last().start)
        assertEquals(List(8) { null } + listOf(5.0, 0.0, 5.0, 0.0), sums.map { it.value })

        val best = slots(*days, range = ChartRange.YEAR, empty = null, merge = { it.max() })
        assertEquals(List(8) { null } + listOf(5.0, null, 3.0, null), best.map { it.value })
    }

    @Test
    fun `average and best are of the visible values, the previous average of the span before`() {
        val values = series(*Array(10) { it + 1.0 })
        val view = chartView(values, ChartRange.WEEK, values.lastIndex, false)

        assertEquals(7.0, view.average!!, 1e-9)
        assertEquals(2.0, view.previousAverage!!, 1e-9)
        assertEquals(10.0, view.best!!, 1e-9)
    }

    @Test
    fun `nulls are left out of the averages and zeros are not`() {
        val view = chartView(series(null, null, null, null, null, 0.0, 6.0), ChartRange.WEEK, 6, false)

        assertEquals(3.0, view.average!!, 1e-9)
        assertNull(view.previousAverage)
        assertNull(chartView(series(null, null), ChartRange.WEEK, 1, false).average)
        assertNull(chartView(series(null, null), ChartRange.WEEK, 1, false).best)
    }

    @Test
    fun `the unfinished value at the right edge is left out of the numbers`() {
        val values = series(*Array(9) { 2.0 } + 30.0)

        val atEdge = chartView(values, ChartRange.WEEK, 9, true)
        assertEquals(2.0, atEdge.average!!, 1e-9)
        assertEquals(2.0, atEdge.best!!, 1e-9)
        assertEquals(2.0, atEdge.previousAverage!!, 1e-9)
        // The lines still draw it.
        assertNotNull(atEdge.straight!!.line[9])
        assertNotNull(atEdge.smoothed!![9])

        assertEquals(30.0, chartView(values, ChartRange.WEEK, 9, false).best!!, 1e-9)
        assertNull(chartView(series(null, 3.0), ChartRange.WEEK, 1, true).average)
    }

    @Test
    fun `lines need five real values`() {
        val four = chartView(series(null, 1.0, null, 2.0, 3.0, 4.0, null), ChartRange.WEEK, 6, false)
        assertNull(four.straight)
        assertNull(four.smoothed)

        val five = chartView(series(null, 1.0, 5.0, 2.0, 3.0, 4.0, null), ChartRange.WEEK, 6, false)
        assertNotNull(five.straight)
        assertNull(five.smoothed!![0])
        assertNotNull(five.smoothed[1])
        assertNull(five.smoothed[6])
    }

    @Test
    fun `an older value inside the trend counts for the straight line only`() {
        val values = series(1.0, null, null, null, null, null, null, null, null, null, 2.0, 3.0, 4.0, 5.0)
        val view = chartView(values, ChartRange.WEEK, values.lastIndex, false)

        assertNotNull(view.straight)
        assertNull(view.smoothed)
    }

    @Test
    fun `the straight line goes over sixty places and the smoothed one over the visible`() {
        val values = series(*Array(70) { it.toDouble() })
        val view = chartView(values, ChartRange.WEEK, 64, false)

        val straight = view.straight!!.line
        assertEquals(70, straight.size)
        assertNull(straight[4])
        assertEquals(5.0, straight[5]!!, 1e-9)
        assertEquals(64.0, straight[64]!!, 1e-9)
        assertNull(straight[65])

        val smoothed = view.smoothed!!
        assertEquals(70, smoothed.size)
        assertNull(smoothed[57])
        assertEquals(59.0, smoothed[58]!!, 1e-9)
        assertEquals(63.0, smoothed[64]!!, 1e-9)
        assertNull(smoothed[65])
    }

    @Test
    fun `an unfinished value counts only at the right edge`() {
        val values = series(5.0, 5.0, 5.0, 5.0, 5.0, 5.0, 5.0, 0.0)

        val atEdge = chartView(values, ChartRange.WEEK, 7, true)
        assertNull(atEdge.straight!!.line[7])
        assertNull(atEdge.smoothed!![7])
        assertEquals(5.0, atEdge.smoothed[6]!!, 1e-9)

        // The same low value is a finished one here.
        val finished = chartView(values + Slot(today.plusDays(8), 1.0), ChartRange.WEEK, 7, true)
        assertNotNull(finished.straight!!.line[7])
        assertNotNull(finished.smoothed!![7])
    }

    private fun viewAtToday(result: List<Slot>, range: ChartRange, lastUnfinished: Boolean = true) =
        chartView(result, range, result.lastIndex, lastUnfinished)

    @Test
    fun `sets show lines from the fifth day since the first, today's empty one not counted`() {
        fun view(first: String) = viewAtToday(
            slots(*generateSequence(LocalDate.parse(first)) { it.plusDays(1) }
                .takeWhile { it < today }.map { it.toString() to 3.0 }.toList().toTypedArray()),
            ChartRange.WEEK,
        )

        assertNull(view("2020-02-27").straight)
        assertNull(view("2020-02-27").smoothed)
        assertNotNull(view("2020-02-26").straight)
        assertNotNull(view("2020-02-26").smoothed)
    }

    @Test
    fun `a first set today is drawn but not averaged`() {
        val view = viewAtToday(slots("2020-03-02" to 3.0), ChartRange.WEEK)

        assertNull(view.average)
        assertNull(view.previousAverage)
        assertNull(view.best)
        assertNull(view.straight)
    }

    @Test
    fun `data only long ago gives zeros for sets and nothing for progress`() {
        val sets = viewAtToday(slots("2018-01-01" to 3.0), ChartRange.WEEK)
        assertEquals(0.0, sets.average!!, 0.0)
        assertEquals(0.0, sets.previousAverage!!, 0.0)
        assertEquals(0.0, sets.best!!, 0.0)
        assertEquals(TrendDirection.FLAT, sets.straight!!.direction)

        val progress = viewAtToday(slots("2018-01-01" to 3.0, empty = null), ChartRange.WEEK, false)
        assertNull(progress.average)
        assertNull(progress.previousAverage)
        assertNull(progress.best)
        assertNull(progress.straight)
        assertNull(progress.smoothed)
    }

    @Test
    fun `the straight line reaches the sixtieth place back and no further`() {
        fun view(oldest: Long) = viewAtToday(
            slots(
                *(listOf(oldest, 3L, 2L, 1L, 0L).map { today.minusDays(it).toString() to 2.0 }).toTypedArray(),
                range = ChartRange.MONTH,
                empty = null,
            ),
            ChartRange.MONTH,
            false,
        )

        assertNotNull(view(59).straight)
        assertNull(view(60).straight)
    }

    @Test
    fun `a scrolled window averages the unfinished day no more`() {
        val values = series(2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 9.0, 0.0)
        val view = chartView(values, ChartRange.WEEK, 7, true)

        assertEquals(3.0, view.average!!, 1e-9)
        assertEquals(9.0, view.best!!, 1e-9)
        assertEquals(2.0, view.previousAverage!!, 1e-9)
    }

    @Test
    fun `a year over a leap February and the new year`() {
        val days = listOf("2027-03-31", "2027-04-01", "2027-12-31", "2028-01-01", "2028-02-28", "2028-02-29", "2028-03-01")
        val result = chartSlots(
            days.associate { LocalDate.parse(it) to 1.0 },
            ChartRange.YEAR,
            LocalDate.parse("2028-03-31"),
            0.0,
        ) { it.sum() }

        assertEquals(List(13) { LocalDate.parse("2027-03-01").plusMonths(it.toLong()) }, result.map { it.start })
        assertEquals(listOf(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 1.0, 2.0, 1.0), result.map { it.value })
        val view = viewAtToday(result, ChartRange.YEAR)
        // April to February: the current month is not finished.
        assertEquals(5.0 / 11, view.average!!, 1e-9)
        assertEquals(1.0, view.previousAverage!!, 1e-9)
        assertEquals(2.0, view.best!!, 1e-9)
    }

    @Test
    fun `a huge value and all zeros keep the numbers finite`() {
        val huge = viewAtToday(series(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1e12), ChartRange.WEEK, false)
        assertEquals(1e12, huge.best!!, 0.0)
        assertEquals(TrendDirection.UP, huge.straight!!.direction)
        assert(huge.straight.line.filterNotNull().all { it.isFinite() })

        val zeros = viewAtToday(series(*Array(7) { 0.0 }), ChartRange.WEEK, false)
        assertEquals(0.0, zeros.average!!, 0.0)
        assertEquals(TrendDirection.FLAT, zeros.straight!!.direction)
    }
}
