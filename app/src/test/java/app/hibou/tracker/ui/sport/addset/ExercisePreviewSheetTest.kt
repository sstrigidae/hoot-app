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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
import java.time.Duration

/** The panel under a screen: how it opens, and where a drag may and may not close it. The window is 824 px wide. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class ExercisePreviewSheetTest {
    private lateinit var running: ActivityController<ComponentActivity>

    @Before
    fun open() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val app = ApplicationProvider.getApplicationContext<App>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val exercise = runBlocking { app.container.sportRepository.exercises.first() }
            .first { it.id in app.container.figures.exercises }
        running.get().setContent {
            ExercisePreviewSheet(exercise, "en") { Box(Modifier.fillMaxSize().semantics { testTag = SCREEN }) }
        }
        // The figures are read on another thread.
        for (attempt in 1..500) {
            if (isRead()) break
            Thread.sleep(10)
            frames(1)
        }
        assertTrue("the figures were not read", isRead())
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

    private fun allNodes() = roots().flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }

    private fun scroll() = allNodes().firstNotNullOfOrNull {
        it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
    }

    private fun position() = scroll()!!.value()

    /** Until then the panel holds an empty space, which has nothing to scroll. */
    private fun isRead() = (scroll()?.maxValue?.invoke() ?: 0f) > 0

    /** The handle with the title; it offers to open the closed panel and to close the open one. */
    private fun header() = allNodes().single {
        SemanticsActions.Expand in it.config || SemanticsActions.Collapse in it.config
    }

    private fun isOpen() = SemanticsActions.Collapse in header().config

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

    private fun tapHeader() {
        swipe(412f, header().boundsInWindow.center.y, 0f)
    }

    private fun toTheEnd() {
        tapHeader()
        swipe(412f, 1500f, -1400f)
        swipe(412f, 1500f, -1400f)
        assertTrue(isOpen())
        assertTrue(position() > 0)
    }

    @Test
    fun theClosedPanelLeavesTheScreenAboveItFree() {
        val screen = allNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == SCREEN }

        assertFalse(isOpen())
        assertTrue("less than 56 dp", header().size.height >= 112)
        assertTrue("the screen goes under the panel", screen.boundsInWindow.bottom <= header().boundsInWindow.top)
    }

    @Test
    fun aTapOpensAndBackCloses() {
        tapHeader()
        assertTrue(isOpen())

        running.get().onBackPressedDispatcher.onBackPressed()
        frames(150)

        assertFalse(isOpen())
    }

    @Test
    fun aDragUpOpens() {
        swipe(412f, header().boundsInWindow.center.y, -900f)

        assertTrue(isOpen())
    }

    @Test
    fun aDragInTheSideMarginsScrolls() {
        toTheEnd()
        for (x in listOf(5f, 815f)) {
            for (y in listOf(300f, 900f, 1500f)) {
                swipe(412f, 1500f, -1400f)
                val before = position()
                swipe(x, y, 200f)
                assertTrue("closed by a drag at $x, $y", isOpen())
                assertTrue("not scrolled by a drag at $x, $y", position() < before)
            }
        }
    }

    @Test
    fun aDragThatScrollsBackToTheTopStopsThere() {
        tapHeader()
        swipe(412f, 1000f, -300f)
        assertTrue(position() > 0)

        swipe(412f, 400f, 1300f)

        assertEquals(0f, position())
        assertTrue(isOpen())
    }

    @Test
    fun theHandleClosesMidScroll() {
        toTheEnd()

        swipe(412f, header().boundsInWindow.center.y, 1500f)

        assertFalse(isOpen())
    }

    @Test
    fun aDragThatBeginsAtTheTopCloses() {
        tapHeader()

        swipe(10f, 400f, 1300f)

        assertFalse(isOpen())
    }

    private companion object {
        const val SCREEN = "screen"
    }
}
