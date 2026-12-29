package app.hibou.tracker

import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class LauncherIconTest {
    // The themed layer is only there since Android 13.
    @Config(sdk = [35])
    @Test
    fun theIconIsAdaptiveWithAThemedLayer() {
        val app = ApplicationProvider.getApplicationContext<App>()

        val icon = app.getDrawable(app.applicationInfo.icon) as AdaptiveIconDrawable

        assertNotNull(icon.foreground)
        assertNotNull(icon.monochrome)
    }
}
