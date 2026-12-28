package app.hibou.tracker.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TabTest {
    @Test
    fun sportIsFirstAndRoutesAreUnique() {
        assertEquals(Tab.SPORT, Tab.entries.first())
        assertEquals(Tab.entries.size, Tab.entries.map { it.route }.toSet().size)
    }
}
