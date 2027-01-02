package app.hibou.tracker.ui.addiction.home

import android.content.ComponentName
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.core.view.children
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.ui.settings.DataViewModel
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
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
class AddictionNameDragTest {
    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
            .forEach { it.measureAndLayoutForTest() }
    }

    @Test
    fun aSecondFlickStartsFromTheFirstBeforeTheChoiceIsStored() {
        val app = ApplicationProvider.getApplicationContext<App>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val addictions = listOf("A", "B", "C").mapIndexed { i, name -> Addiction(i + 1L, name, Instant.EPOCH) }
        val picked = mutableListOf<Long>()
        running.get().setContent {
            // The selection stays on the first, as if the store had not answered yet.
            // The size of the font comes from the top bar.
            ProvideTextStyle(TextStyle(fontSize = 22.sp)) {
                AddictionMenu(
                    addictions,
                    addictions.first(),
                    viewModel(factory = DataViewModel.Factory),
                    { picked += it },
                    {},
                    {},
                )
            }
        }
        idle()
        val window = WindowInspector.getGlobalWindowViews().last()
        fun flickUp() {
            val start = SystemClock.uptimeMillis()
            // The name is at the top left of the window; one step of the finger.
            listOf(MotionEvent.ACTION_DOWN to 0f, MotionEvent.ACTION_MOVE to -80f, MotionEvent.ACTION_UP to -80f)
                .forEach { (action, moved) ->
                    val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 30f, 48f + moved, 0)
                    window.dispatchTouchEvent(event)
                    event.recycle()
                    idle()
                }
        }

        flickUp()
        flickUp()
        assertEquals(listOf(2L, 3L), picked)
        running.pause().stop().destroy()
        // Work left in the queue would be dropped with it, and the next test would never draw.
        idle()
    }
}
