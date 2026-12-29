package app.hibou.tracker.domain.addiction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TriggerRulesTest {
    private val others = listOf("Стрес", "Coffee")

    @Test
    fun refusesWhatCannotBeSaved() {
        assertEquals(TriggerNameError.EMPTY, triggerNameError("   ", others))
        assertEquals(TriggerNameError.SEPARATOR, triggerNameError("Rain;snow", others))
        assertEquals(TriggerNameError.LINE_BREAK, triggerNameError("Rain\nsnow", others))
        assertEquals(TriggerNameError.LINE_BREAK, triggerNameError("Rain\rsnow", others))
        assertEquals(TriggerNameError.TAKEN, triggerNameError("стрес", others))
        assertEquals(TriggerNameError.TAKEN, triggerNameError("Coffee", others))
    }

    @Test
    fun takesANewName() = assertNull(triggerNameError("Rain, snow", others))
}
