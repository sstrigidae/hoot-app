package app.hibou.tracker.ui.addiction.stats

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PeriodBarsTest {
    private val shorter = Duration.ofDays(1).dividedBy(50)
    private val longer = Duration.ofDays(1).dividedBy(25)

    @Test
    fun `periods written as the same tenth have bars of the same height`() {
        assertEquals(barDays(shorter), barDays(longer), 0f)
        assertEquals(1.3f, barDays(Duration.ofHours(30)), 0f)
    }

    @Test
    fun `the trends get the exact lengths`() {
        assertEquals(0.02, trendDays(shorter), 1e-9)
        assertNotEquals(trendDays(shorter), trendDays(longer))
    }
}
