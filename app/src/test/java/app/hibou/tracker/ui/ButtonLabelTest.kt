package app.hibou.tracker.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ButtonLabelTest {
    @Test
    fun aLabelBreaksNearItsMiddle() {
        assertEquals("Add\nset", inTwoLines("Add set"))
        assertEquals("I feel\nan urge", inTwoLines("I feel an urge"))
        assertEquals("Додати\nзалежність", inTwoLines("Додати залежність"))
        assertEquals("Urge", inTwoLines("Urge"))
    }
}
