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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.unit.dp
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class SheetTest {
    private lateinit var running: ActivityController<ComponentActivity>
    private lateinit var sheet: SheetState
    private lateinit var scope: CoroutineScope
    private val scroll = ScrollState(0)
    private var dismissed = false

    @Before
    fun open() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val app = ApplicationProvider.getApplicationContext<App>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        running.get().setContent {
            scope = rememberCoroutineScope()
            sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            AppSheet(
                onDismissRequest = { dismissed = true },
                sheetState = sheet,
                containerColor = Color.White,
                footer = { Text("Pinned", Modifier.fillMaxWidth().height(200.dp)) },
                scroll = scroll,
            ) {
                repeat(60) { Text("Row $it", Modifier.fillMaxWidth().height(48.dp)) }
            }
        }
        frames(100)
        assertEquals(SheetValue.Expanded, sheet.currentValue)
    }

    @After
    fun close() {
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun frames(count: Int) = repeat(count) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
            .forEach { it.measureAndLayoutForTest() }
    }

    /** A quick swipe down, in the middle of the panel unless [from] says otherwise. */
    private fun swipeDown(distance: Float, from: Float = 600f) {
        val window = WindowInspector.getGlobalWindowViews().last()
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, y: Float) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 400f, y, 0)
            window.dispatchTouchEvent(event)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, from)
        repeat(8) {
            frames(1)
            send(MotionEvent.ACTION_MOVE, from + distance * (it + 1) / 8)
        }
        send(MotionEvent.ACTION_UP, from + distance)
        frames(150)
    }

    @Test
    fun aSwipeThatScrollsToTheTopStopsThere() {
        scope.launch { scroll.scrollTo(300) }
        frames(5)

        swipeDown(900f)

        assertEquals(0, scroll.value)
        assertEquals(SheetValue.Expanded, sheet.currentValue)
        assertTrue(!dismissed)

        // The next one begins at the top, so it closes the panel.
        swipeDown(900f)

        assertTrue(dismissed)
    }

    @Test
    fun aSwipeOnThePinnedButtonsScrollsTheContent() {
        scope.launch { scroll.scrollTo(1000) }
        frames(5)

        // The footer is the lowest 400 px of the 1830.
        swipeDown(300f, from = 1600f)

        assertTrue(scroll.value < 1000)
        assertTrue(!dismissed)
    }

    @Test
    fun closingIsNotOverAtOnce() {
        val top = sheet.requireOffset()

        scope.launch { sheet.hide() }
        frames(7)

        // Material's own closing is all but done by now.
        val gone = sheet.requireOffset() - top
        val height = running.get().window.decorView.height - top
        assertTrue("$gone of $height", gone > 0 && gone < height * 0.9f)
        frames(150)
        assertEquals(SheetValue.Hidden, sheet.currentValue)
    }
}
