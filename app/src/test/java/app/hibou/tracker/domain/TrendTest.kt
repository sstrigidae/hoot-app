package app.hibou.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendTest {
    private fun assertLine(expected: List<Double>, actual: List<Double>?) {
        assertNotNull(actual)
        assertEquals(expected.size, actual!!.size)
        expected.zip(actual).forEach { (e, a) -> assertEquals(e, a, 1e-9) }
    }

    @Test
    fun `lines start at five values`() {
        val four = listOf(1.0, 2.0, 3.0, 4.0)
        assertNull(straightTrend(four, false))
        assertNull(smoothedTrend(four, false))
        assertLine(four + 5.0, straightTrend(four + 5.0, false))
        assertLine(listOf(2.0, 2.5, 3.0, 3.5, 4.0), smoothedTrend(four + 5.0, false))
    }

    @Test
    fun `straight line fits scattered values`() {
        assertLine(listOf(1.8, 2.4, 3.0, 3.6, 4.2), straightTrend(listOf(1.0, 3.0, 4.0, 3.0, 4.0), false))
    }

    @Test
    fun `a low unfinished value changes no line`() {
        val finished = listOf(5.0, 6.0, 5.0, 7.0, 8.0)
        assertLine(straightTrend(finished, false)!!, straightTrend(finished + 0.1, true))
        assertLine(smoothedTrend(finished, false)!!, smoothedTrend(finished + 0.1, true))
    }

    @Test
    fun `a record unfinished value raises both lines`() {
        val finished = listOf(5.0, 6.0, 5.0, 7.0, 8.0)
        val straight = straightTrend(finished + 20.0, true)!!
        val smoothed = smoothedTrend(finished + 20.0, true)!!
        assertEquals(6, straight.size)
        assertEquals(6, smoothed.size)
        assertTrue(straight.last() > straightTrend(finished, false)!!.last())
        assertTrue(smoothed.last() > smoothedTrend(finished, false)!!.last())
    }

    @Test
    fun `an unfinished value never lowers the smoothed end`() {
        // 5 is above the end, 4, but the 10 would leave the average.
        val finished = listOf(3.0, 3.0, 10.0, 1.0, 1.0)
        assertLine(smoothedTrend(finished, false)!!, smoothedTrend(finished + 5.0, true))
    }

    @Test
    fun `an unfinished value is the fifth only when it counts`() {
        val four = listOf(5.0, 5.0, 5.0, 5.0)
        assertNull(straightTrend(four + 1.0, true))
        assertNull(smoothedTrend(four + 1.0, true))
        assertEquals(5, straightTrend(four + 9.0, true)?.size)
        assertEquals(5, smoothedTrend(four + 9.0, true)?.size)
        assertNull(straightTrend(listOf(3.0), true))
        assertNull(smoothedTrend(listOf(3.0), true))
    }

    @Test
    fun `direction ignores a change under a tenth of the average`() {
        fun direction(from: Double, to: Double) = trendDirection(List(5) { from + (to - from) * it / 4 })
        assertEquals(TrendDirection.UP, direction(94.5, 105.5))
        assertEquals(TrendDirection.DOWN, direction(105.5, 94.5))
        assertEquals(TrendDirection.FLAT, direction(95.5, 104.5))
        assertEquals(TrendDirection.FLAT, direction(104.5, 95.5))
        assertEquals(TrendDirection.FLAT, direction(0.0, 0.0))
        assertEquals(TrendDirection.DOWN, direction(9.0, -1.0))
        assertEquals(TrendDirection.FLAT, trendDirection(straightTrend(List(7) { 0.1 }, false)!!))
    }

    @Test
    fun `gaps are skipped but keep their places`() {
        val trend = straightTrend(listOf(null, 1.0, null, 3.0, 4.0, 5.0, null, 7.0, null), false)!!
        assertNull(trend.line.first())
        assertNull(trend.line.last())
        assertLine(listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0), trend.line.subList(1, 8).map { it!! })
        assertEquals(TrendDirection.UP, trend.direction)
    }

    @Test
    fun `only real values count towards five`() {
        assertNull(straightTrend(listOf(1.0, null, 2.0, 3.0, null, 4.0), false))
        assertNull(straightTrend(listOf(null, null, null, null, null, 4.0), true))
    }

    @Test
    fun `an unfinished value is compared with the line at its own place`() {
        val finished = listOf(1.0, 2.0, 3.0, 4.0, 5.0, null, null)
        assertNull(straightTrend(finished + 8.0, true)!!.line.last())
        assertNotNull(straightTrend(finished + 8.1, true)!!.line.last())
    }

    @Test
    fun `direction with gaps uses the average of the values`() {
        // The line rises by 20. A tenth of the values' average, 197.2, is less, of the line's 202 more.
        val values = listOf(192.0, 193.0, 194.0, 195.0) + List<Double?>(16) { null } + 212.0
        assertEquals(TrendDirection.UP, straightTrend(values, false)!!.direction)
    }

    @Test
    fun `percent is the change of the line over its left value`() {
        val trend = straightTrend(listOf(null, 10.0, 11.0, 12.0, 13.0, 14.0, null), false)!!
        assertEquals(40, trendPercent(trend))
        assertEquals(-50, trendPercent(straightTrend(listOf<Double?>(8.0, 7.0, 6.0, 5.0, 4.0), false)!!))
    }

    @Test
    fun `a line that ends below zero falls by 100 percent`() {
        assertEquals(-100, trendPercent(straightTrend(listOf<Double?>(9.0, 2.0, 0.0, 0.0, 0.0), false)!!))
    }

    @Test
    fun `no percent from zero or below, or without a change`() {
        assertNull(trendPercent(straightTrend(listOf<Double?>(0.0, 1.0, 2.0, 3.0, 4.0), false)!!))
        assertNull(trendPercent(straightTrend(listOf<Double?>(0.0, 0.0, 0.0, 0.0, 10.0), false)!!))
        assertNull(trendPercent(straightTrend(listOf<Double?>(100.0, 101.0, 102.0, 103.0, 104.0), false)!!))
        assertNull(percentChange(0.0, 3.0))
        assertEquals(26, percentChange(2.7, 3.4))
        assertEquals(-100, percentChange(2.0, 0.0))
    }
}
