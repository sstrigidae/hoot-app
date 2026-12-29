package app.hibou.tracker.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabSwipeTest {
    private fun swipe(from: Tab, x: Float, y: Float = 0f) = swipedTab(from, Offset(x, y), minDistance = 100f)

    @Test
    fun theSwipeLeadsToTheTabOnThatSide() {
        assertEquals(Tab.ADDICTION, swipe(Tab.SPORT, -100f))
        assertEquals(Tab.SPORT, swipe(Tab.ADDICTION, 150f, 40f))
    }

    @Test
    fun thereIsNothingBeyondTheLastTab() {
        assertNull(swipe(Tab.SPORT, 200f))
        assertNull(swipe(Tab.ADDICTION, -200f))
    }

    @Test
    fun aShortOrSlantedSwipeDoesNothing() {
        assertNull(swipe(Tab.SPORT, -99f))
        assertNull(swipe(Tab.SPORT, -200f, 100f))
        assertNull(swipe(Tab.ADDICTION, 200f, -150f))
    }
}
