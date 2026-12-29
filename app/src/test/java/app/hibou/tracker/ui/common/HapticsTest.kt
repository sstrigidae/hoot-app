package app.hibou.tracker.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsTest {
    @Test
    fun `a changed value ticks`() {
        assertEquals(Haptic.STEP, stepHaptic("40", "42,5"))
        assertEquals(Haptic.STEP, stepHaptic("", "1"))
    }

    @Test
    fun `an unchanged value is a limit`() {
        assertEquals(Haptic.LIMIT, stepHaptic(StringBuilder("0"), "0"))
    }

    @Test
    fun `every vibration is weak`() {
        assertTrue(Haptic.entries.all { haptic -> haptic.ticks.all { it.scale <= 0.7f } })
        assertTrue(Haptic.STEP.ticks.single().scale <= 0.3f)
    }
}
