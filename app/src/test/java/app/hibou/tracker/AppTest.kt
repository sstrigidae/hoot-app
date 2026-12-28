package app.hibou.tracker

import org.junit.Assert.assertEquals
import org.junit.Test

class AppTest {
    @Test
    fun appClassIsInApplicationPackage() {
        assertEquals("app.hibou.tracker", App::class.java.packageName)
    }
}
