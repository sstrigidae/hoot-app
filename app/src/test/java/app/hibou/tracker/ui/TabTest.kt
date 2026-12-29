package app.hibou.tracker.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabTest {
    @Test
    fun sportIsFirst() {
        assertEquals(Tab.SPORT, Tab.entries.first())
    }

    // Tabs of different widths.
    private val tabs = listOf(0f to 100f, 100f to 260f)

    @Test
    fun theIndicatorCoversExactlyTheShownTab() {
        assertEquals(tabs[0], indicatorEdges(0f, tabs))
        assertEquals(tabs[1], indicatorEdges(1f, tabs))
    }

    @Test
    fun theIndicatorStretchesOnTheWay() {
        val (left, right) = indicatorEdges(0.5f, tabs)
        assertTrue(left < 50f && right > 180f)
    }

    @Test
    fun itStretchesInARightToLeftLayoutToo() {
        val mirrored = listOf(160f to 260f, 0f to 160f)
        val (left, right) = indicatorEdges(0.5f, tabs)
        val (mirroredLeft, mirroredRight) = indicatorEdges(0.5f, mirrored)
        assertEquals(260f - right, mirroredLeft, 0.001f)
        assertEquals(260f - left, mirroredRight, 0.001f)
    }
}
