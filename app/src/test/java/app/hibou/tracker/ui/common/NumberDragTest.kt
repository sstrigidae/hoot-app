package app.hibou.tracker.ui.common

import android.content.ComponentName
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.node.RootForTest
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import java.time.Duration
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class NumberDragTest {
    private var more = 0
    private var less = 0

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
            .forEach { it.measureAndLayoutForTest() }
    }

    @Test
    fun swipingLeftCountsUpAndRightCountsDown() {
        val app = ApplicationProvider.getApplicationContext<App>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        running.get().setContent {
            NumberField(
                TextFieldState("10"), "reps", "0", false,
                Step("-1") { less++; true }, Step("+1") { more++; true }, null, null, null,
            )
        }
        idle()
        val window = WindowInspector.getGlobalWindowViews().last()
        fun swipe(distance: Float) {
            val start = SystemClock.uptimeMillis()
            // The number is in the middle of the card, at the top of the window.
            listOf(MotionEvent.ACTION_DOWN to 0f, MotionEvent.ACTION_MOVE to distance, MotionEvent.ACTION_UP to distance)
                .forEach { (action, moved) ->
                    val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 412f + moved, 108f, 0)
                    window.dispatchTouchEvent(event)
                    event.recycle()
                    idle()
                }
        }

        swipe(-120f)
        assertTrue("$more up, $less down", more > 0 && less == 0)
        val up = more
        swipe(120f)
        assertTrue("$more up, $less down", less > 0 && more == up)
        running.pause().stop().destroy()
        // Work left in the queue would be dropped with it, and the next test would never draw.
        idle()
    }
}
