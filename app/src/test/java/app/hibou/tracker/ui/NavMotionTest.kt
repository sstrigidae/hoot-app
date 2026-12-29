package app.hibou.tracker.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NavMotionTest {
    @Test
    fun addictionComesFromTheRight() {
        assertEquals(1, tabStep(Tab.SPORT.route, Tab.ADDICTION.route))
        assertEquals(-1, tabStep(Tab.ADDICTION.route, Tab.SPORT.route))
    }

    @Test
    fun otherScreensAreNotATabMove() {
        assertEquals(0, tabStep(Tab.SPORT.route, "settings"))
        assertEquals(0, tabStep("picker", Tab.SPORT.route))
        assertEquals(0, tabStep(null, null))
    }
}
