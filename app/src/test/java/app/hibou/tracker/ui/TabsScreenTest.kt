package app.hibou.tracker.ui

import android.app.KeyguardManager
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.MainActivity
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

/** The tabs as a whole, in a running app without a lock. */
@RunWith(RobolectricTestRunner::class)
// Native graphics, so that texts are as wide as on a phone.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class TabsScreenTest {
    private lateinit var running: ActivityController<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<App>()

    @Before
    fun prepare() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(false)
        // Frames come only as the time moves, so a slide can be stopped halfway.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
    }

    @After
    fun close() {
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun start(): MainActivity =
        Robolectric.buildActivity(MainActivity::class.java).setup().also { running = it }.get()

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    private fun nodes() = WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
        .onEach { it.measureAndLayoutForTest() }
        .flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }

    private fun find(text: String) = nodes().lastOrNull {
        it.config.getOrNull(SemanticsProperties.Text)?.any { part -> part.text == text } == true
    }

    private fun frames(count: Int) = repeat(count) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        nodes()
    }

    private fun waitFor(text: String) {
        repeat(300) {
            frames(1)
            if (find(text) != null) return
            Thread.sleep(10)
        }
        throw AssertionError("No \"$text\"")
    }

    private fun clickable(text: String) =
        generateSequence(find(text)) { it.parent }.first { SemanticsActions.OnClick in it.config }

    private fun click(text: String) {
        waitFor(text)
        assertTrue(clickable(text).config[SemanticsActions.OnClick].action!!())
    }

    @Test
    fun backAgainDuringTheSlideDoesNotReturnToTheOtherTab() {
        val activity = start()
        click("Addiction")
        waitFor("Add addiction")
        frames(90)

        activity.onBackPressedDispatcher.onBackPressed()
        frames(4)
        activity.onBackPressedDispatcher.onBackPressed()
        frames(90)

        assertTrue(find("Add set") != null)
        assertFalse(find("Add addiction") != null)
    }

    @Test
    fun aTabTappedDuringTheSlideOfBackWins() {
        val activity = start()
        click("Addiction")
        waitFor("Add addiction")
        frames(90)

        activity.onBackPressedDispatcher.onBackPressed()
        frames(4)
        click("Sport")
        frames(90)

        assertTrue(find("Add set") != null)
        assertFalse(find("Add addiction") != null)
    }

    @Test
    @Config(qualifiers = "uk-w412dp-h915dp-xhdpi")
    fun theActionButtonKeepsRoomAtTheLargestFont() {
        RuntimeEnvironment.setFontScale(2f)
        val activity = start()
        // Too wide for one line at this size.
        waitFor("Додати\nпідхід")
        frames(30)

        val width = clickable("Додати\nпідхід").size.width / activity.resources.displayMetrics.density
        assertTrue("The button is $width dp wide", width >= 100)
    }
}
