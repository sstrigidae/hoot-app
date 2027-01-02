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
import kotlin.math.abs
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

    /** A quick swipe down, in the middle of the panel unless [from] or [x] say otherwise. */
    private fun swipeDown(distance: Float, from: Float = 600f, x: Float = 400f) {
        val window = WindowInspector.getGlobalWindowViews().last()
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, y: Float) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0)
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

    private fun assertScrollsFrom(x: Float, y: Float) {
        scrolledTo(1000)

        swipeDown(400f, from = y, x = x)

        assertTrue("closed by a drag at $x, $y", !dismissed)
        assertTrue("not scrolled by a drag at $x, $y", scroll.value < 1000)
    }

    // The window is 824 px wide; the handle row is 96 px high.
    @Test
    fun aDragBesideTheHandleScrolls() {
        assertScrollsFrom(10f, 40f)
        assertScrollsFrom(815f, 40f)
        assertScrollsFrom(200f, 70f)
    }

    @Test
    fun aDragInTheSideMarginsScrolls() {
        for (y in listOf(120f, 600f, 1500f)) {
            assertScrollsFrom(5f, y)
            assertScrollsFrom(815f, y)
        }
    }

    @Test
    fun aTapBesideTheHandleDoesNotClose() {
        swipeDown(0f, from = 40f, x = 10f)

        assertTrue(!dismissed)
        assertEquals(SheetValue.Expanded, sheet.currentValue)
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

    /** One touch through [points], in steps of 20 px a frame. Calls [turned] at each point it reaches. */
    private fun drag(vararg points: Float, turned: (Int) -> Unit = {}) {
        val window = WindowInspector.getGlobalWindowViews().last()
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, y: Float) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 400f, y, 0)
            window.dispatchTouchEvent(event)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, points[0])
        for (i in 1..points.lastIndex) {
            val steps = (abs(points[i] - points[i - 1]) / 20).toInt()
            for (step in 1..steps) {
                frames(1)
                send(MotionEvent.ACTION_MOVE, points[i - 1] + (points[i] - points[i - 1]) * step / steps)
            }
            // A move counts with the frame after it.
            frames(1)
            turned(i)
        }
        send(MotionEvent.ACTION_UP, points.last())
    }

    private fun scrolledTo(value: Int) {
        scope.launch { scroll.scrollTo(value) }
        frames(5)
    }

    @Test
    fun oneDragFollowsTheFingerBothWays() {
        scrolledTo(1000)
        val at = mutableListOf(1000)

        drag(600f, 900f, 500f, 800f) { at += scroll.value }

        assertTrue("$at", at[1] < 800 && at[2] > at[1] + 300 && at[3] < at[2] - 200)
    }

    @Test
    fun aDragFromTheTopPullsThePanelBackAndScrollsOn() {
        val offsets = mutableListOf<Float>()

        drag(600f, 900f, 200f) { offsets += sheet.requireOffset() }

        assertTrue("$offsets", offsets[0] > 0 && offsets[1] == 0f)
        assertTrue(scroll.value > 0)
        assertTrue(!dismissed)
    }

    @Test
    fun aDragDuringTheGlideOfTheLastOneTurnsItRound() {
        for (from in listOf(700f, 1700f)) {
            scrolledTo(2000)
            drag(from - 300, from)
            frames(1)
            assertTrue(scroll.isScrollInProgress)
            val down = scroll.value
            drag(from, from - 300)
            assertTrue("from $from: $down to ${scroll.value}", scroll.value > down + 200)

            frames(1)
            assertTrue(scroll.isScrollInProgress)
            val up = scroll.value
            drag(from - 300, from)
            assertTrue("from $from: $up to ${scroll.value}", scroll.value < up - 200)
            frames(150)
        }
    }

    @Test
    fun aSwipePastTheEndDoesNotMoveThePanel() {
        scrolledTo(scroll.maxValue)

        drag(1200f, 600f)

        repeat(40) {
            frames(1)
            assertEquals(0f, sheet.requireOffset())
        }
    }
}
