package app.hibou.tracker.ui.common

import org.junit.Assert.assertEquals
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
}
