package app.hibou.tracker.ui.sport.addset

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.hibou.tracker.domain.sport.Involvement
import org.junit.Assert.assertEquals
import org.junit.Test

class LevelColorTest {
    @Test
    fun levelsRunFromHighThroughTheMiddleToLow() {
        val low = Color.Yellow
        val high = Color.Red

        assertEquals(
            listOf(high, lerp(low, high, 0.5f), low),
            Involvement.entries.map { levelColor(it, low, high) },
        )
    }
}
