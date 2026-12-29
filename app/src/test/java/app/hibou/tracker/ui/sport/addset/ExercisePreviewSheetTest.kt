package app.hibou.tracker.ui.sport.addset

import android.content.ComponentName
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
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

/** Where on the preview a drag may and may not close it. The window is 824 px wide; the handle row is 96 px high. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class ExercisePreviewSheetTest {
    private lateinit var running: ActivityController<ComponentActivity>
    private var closed = false

    @Before
    fun open() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val app = ApplicationProvider.getApplicationContext<App>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val exercise = runBlocking { app.container.sportRepository.exercises.first() }
            .first { it.id in app.container.figures.exercises }
        running.get().setContent { ExercisePreviewSheet(exercise, "en") { closed = true } }
        // The figures are read on another thread.
        repeat(500) {
            if (scroll() != null) return@repeat
            Thread.sleep(10)
            frames(1)
        }
        frames(100)
    }

    @After
    fun close() {
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun roots() = WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    private fun scroll() = roots().flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }
        .firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }

    private fun position() = scroll()!!.value()

    private fun frames(count: Int) = repeat(count) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        roots().forEach { it.measureAndLayoutForTest() }
    }

    private fun swipe(x: Float, y: Float, distance: Float) {
        val window = WindowInspector.getGlobalWindowViews().last()
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, at: Float) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, at, 0)
            window.dispatchTouchEvent(event)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, y)
        repeat(8) {
            frames(1)
            send(MotionEvent.ACTION_MOVE, y + distance * (it + 1) / 8)
        }
        send(MotionEvent.ACTION_UP, y + distance)
        frames(150)
    }

    private fun toTheEnd() {
        swipe(412f, 1500f, -1400f)
        swipe(412f, 1500f, -1400f)
        assertTrue(position() > 0)
    }

    private fun assertScrollsFrom(x: Float, y: Float) {
        toTheEnd()
        val before = position()
        swipe(x, y, 400f)
        assertFalse("closed by a drag at $x, $y", closed)
        assertTrue("not scrolled by a drag at $x, $y", position() < before)
    }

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
    fun theHandleClosesMidScroll() {
        toTheEnd()

        swipe(412f, 48f, 900f)

        assertTrue(closed)
    }

    @Test
    fun aTapBesideTheHandleDoesNotClose() {
        swipe(10f, 40f, 0f)

        assertFalse(closed)
    }

    @Test
    fun aDragThatBeginsAtTheTopCloses() {
        swipe(10f, 40f, 900f)

        assertTrue(closed)
    }
}
