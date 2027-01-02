package app.hibou.tracker.ui.common

import app.hibou.tracker.ui.addiction.home.neighbour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DragStepsTest {
    private var value = 0
    private val calls = mutableListOf<Boolean>()
    private val drag = DragSteps(10f)

    private fun move(distance: Float, max: Int = 100) = drag.move(distance) { up ->
        calls += up
        val next = (value + if (up) 1 else -1).coerceIn(0, max)
        (next != value).also { value = next }
    }

    @Test
    fun lessThanAStepDoesNothing() {
        move(9f)
        move(-18f)
        assertEquals(emptyList<Boolean>(), calls)
    }

    @Test
    fun smallMovesAddUp() {
        repeat(5) { move(5f) }
        assertEquals(2, value)
    }

    @Test
    fun oneLongMoveTakesEveryStep() {
        move(35f)
        assertEquals(listOf(true, true, true), calls)
        move(-25f)
        assertEquals(1, value)
    }

    @Test
    fun aLimitIsReportedOnce() {
        move(60f, max = 2)
        move(30f, max = 2)
        assertEquals(listOf(true, true, true), calls)
    }

    @Test
    fun turningBackAtALimitStepsAtOnce() {
        move(50f, max = 2)
        move(-10f, max = 2)
        assertEquals(1, value)
        move(10f, max = 2)
        assertEquals(2, value)
    }

    @Test
    fun travelPastALimitIsCounted() {
        move(20f, max = 2)
        assertEquals(0f, drag.over)
        move(10f, max = 2)
        move(15f, max = 2)
        assertEquals(25f, drag.over)
    }

    @Test
    fun turningBackGivesUpTheTravelPastALimit() {
        move(50f, max = 2)
        move(-5f, max = 2)
        assertEquals(45f, drag.over, 0f)
        move(-20f, max = 2)
        assertEquals(0f, drag.over, 0f)
    }

    @Test
    fun aDragStartsOnlyAlongItsAxis() {
        assertNull(dragsAlong(8f, 0f, 8f))
        assertNull(dragsAlong(5f, 5f, 8f))
        assertEquals(true, dragsAlong(-9f, 4f, 8f))
        assertEquals(false, dragsAlong(4f, -9f, 8f))
        assertEquals(false, dragsAlong(9f, 9f, 8f))
    }

    @Test
    fun aListStopsAtBothEnds() {
        assertEquals(1, neighbour(0, 3, forward = true))
        assertEquals(1, neighbour(2, 3, forward = false))
        assertNull(neighbour(2, 3, forward = true))
        assertNull(neighbour(0, 3, forward = false))
        assertNull(neighbour(0, 1, forward = true))
    }

    @Test
    fun theRubberBandGivesWayLessAndLess() {
        assertEquals(0f, rubberBand(0f, 48f), 0f)
        val near = rubberBand(20f, 48f)
        val far = rubberBand(2000f, 48f)
        assertTrue(near > 0f && near < 20f * 0.55f)
        assertTrue(far > near && far < 48f)
        assertEquals(-near, rubberBand(-20f, 48f), 0.001f)
    }
}
