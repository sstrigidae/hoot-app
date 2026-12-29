package app.hibou.tracker.domain.sport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewExerciseTest {
    @Test
    fun tapsCycleThroughTheLevels() {
        assertEquals(Involvement.PRIMARY, nextLevel(null))
        assertEquals(Involvement.SECONDARY, nextLevel(Involvement.PRIMARY))
        assertEquals(Involvement.MINOR, nextLevel(Involvement.SECONDARY))
        assertNull(nextLevel(Involvement.MINOR))
    }

    @Test
    fun nameAndAZoneAreRequired() {
        val zones = mapOf(MuscleZone.CORE to Involvement.MINOR)

        assertTrue(canSave("Sample", zones))
        assertFalse(canSave(" ", zones))
        assertFalse(canSave("Sample", emptyMap()))
    }
}
