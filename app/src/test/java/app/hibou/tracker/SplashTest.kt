package app.hibou.tracker

import android.graphics.drawable.AnimatedVectorDrawable
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SplashTest {
    private fun assertOwlIsAnimated() {
        val app = ApplicationProvider.getApplicationContext<App>()
        val theme = ContextThemeWrapper(app, R.style.Theme_Tracker)
        val values = theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowSplashScreenAnimatedIcon))

        assertTrue(values.getDrawable(0) is AnimatedVectorDrawable)
        values.recycle()
    }

    @Config(qualifiers = "notnight")
    @Test
    fun theSplashScreenAnimatesTheOwlInTheLightTheme() = assertOwlIsAnimated()

    @Config(qualifiers = "night")
    @Test
    fun theSplashScreenAnimatesTheOwlInTheDarkTheme() = assertOwlIsAnimated()
}
