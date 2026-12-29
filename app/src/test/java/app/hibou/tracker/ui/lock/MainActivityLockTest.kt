package app.hibou.tracker.ui.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.children
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.MainActivity
import app.hibou.tracker.domain.sport.WorkoutSet
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.time.Instant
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
import org.robolectric.shadows.ShadowChoreographer

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w600dp-h900dp")
class MainActivityLockTest {
    private lateinit var running: ActivityController<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<App>()

    @Before
    fun prepare() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        // Frames come only as the time moves, otherwise an endless animation never lets the looper go idle.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
    }

    /** Compose shares its frame clock between tests, so none may leave a frame waiting. */
    @After
    fun close() {
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun addPullUps(): Unit = runBlocking {
        app.container.sportRepository.addSet(WorkoutSet(exerciseId = "pull_up", at = Instant.now(), reps = 8))
    }

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    /** Dialogs and panels are windows of their own, so all of them count. */
    private fun nodes() = WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
        // Nothing is drawn here, and it is drawing that lays out the changes.
        .onEach { it.measureAndLayoutForTest() }
        .flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }

    private fun texts() = nodes().flatMap {
        it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } +
            it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            listOfNotNull(it.config.getOrNull(SemanticsProperties.EditableText)?.text)
    }

    private fun waitFor(text: String) {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            if (text in texts()) return
            Thread.sleep(10)
        }
        throw AssertionError("No \"$text\" in ${texts()}")
    }

    private fun isSelected(label: String) = nodes().any { node ->
        node.config.getOrNull(SemanticsProperties.Selected) == true &&
            nodes(node).any { child -> child.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true }
    }

    private fun click(label: String) {
        waitFor(label)
        val button = nodes().last {
            it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true ||
                it.config.getOrNull(SemanticsProperties.Text)?.any { text -> text.text == label } == true
        }
        val click = generateSequence(button) { it.parent }
            .firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick) }
        assertTrue(click.action!!())
    }

    private fun MainActivity.unlock() = ViewModelProvider(this)[LockViewModel::class.java].onUnlocked()

    private fun MainActivity.assertOnlyTheLockIsShown() {
        waitFor("Unlock")
        assertEquals(listOf("Unlock"), texts())
        assertFalse(onBackPressedDispatcher.hasEnabledCallbacks())
    }

    private fun start(state: Bundle? = null): ActivityController<MainActivity> =
        Robolectric.buildActivity(MainActivity::class.java).run {
            if (state == null) setup() else setup(state)
        }.also { running = it }

    private fun ActivityController<MainActivity>.leaveFor(seconds: Long) {
        pause().stop()
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + seconds * 1_000)
        restart().resume()
    }

    @Test
    fun theLockReplacesTheContentAndUnlockingReturnsToTheSameScreen() {
        val controller = start()
        val activity = controller.get()
        assertEquals(0, activity.window.attributes.flags and FLAG_SECURE)
        activity.assertOnlyTheLockIsShown()

        activity.unlock()
        waitFor("Settings")
        click("Settings")
        waitFor("Days per week for the streak")

        controller.leaveFor(31)
        activity.assertOnlyTheLockIsShown()
        activity.unlock()
        waitFor("Days per week for the streak")
    }

    @Test
    fun theScreenSurvivesTwoRestartsWithoutUnlockingBetweenThem() {
        val first = start()
        waitFor("Unlock")
        first.get().unlock()
        waitFor("Settings")
        click("Settings")
        waitFor("Days per week for the streak")
        val saved = Bundle()
        first.pause().stop().saveInstanceState(saved).destroy()

        val second = start(saved)
        second.get().assertOnlyTheLockIsShown()
        second.pause().stop().saveInstanceState(saved).destroy()

        val third = start(saved)
        third.get().assertOnlyTheLockIsShown()
        third.get().unlock()
        waitFor("Days per week for the streak")
    }

    @Test
    fun anOpenPanelDisappearsWithTheLockAndComesBackWithWhatWasTyped() {
        addPullUps()
        val controller = start()
        val activity = controller.get()
        waitFor("Unlock")
        activity.unlock()
        click("Add set")
        click("Pull-up")
        waitFor("Progress and records")
        click("8")
        waitFor("Delete")
        val field = nodes().last { it.config.getOrNull(SemanticsProperties.EditableText)?.text == "8" }
        assertTrue(field.config[SemanticsActions.SetText].action!!(AnnotatedString("123")))
        waitFor("123")

        controller.leaveFor(31)
        activity.assertOnlyTheLockIsShown()
        activity.unlock()
        waitFor("Delete")
        waitFor("123")
    }

    @Test
    fun aFileChosenForLongerThanThirtySecondsIsStillWritten() {
        addPullUps()
        val file = Uri.parse("content://test/sport.csv")
        val written = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStream(file, written)
        val controller = start()
        val activity = controller.get()
        waitFor("Unlock")
        activity.unlock()
        click("Settings")
        click("Data")
        waitFor("Export sport (CSV)")
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        click("Export sport (CSV)")
        val request = shadowOf(activity).nextStartedActivityForResult

        controller.leaveFor(31)
        // The hardest order: the screen that asked for the file is already gone.
        activity.assertOnlyTheLockIsShown()
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(file))
        activity.assertOnlyTheLockIsShown()
        assertEquals(0, written.size())

        activity.unlock()
        waitFor("Saved")
        assertTrue(written.toString("UTF-8").contains("Pull-up"))
    }

    @Test
    fun backBeforeTheSlideHasMovedReturnsToSport() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(false)
        val activity = start().get()
        // The home screen is loaded, so the label of the button changes with the tab.
        click("Addiction")
        waitFor("Add addiction")
        click("Sport")
        waitFor("Add set")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))

        click("Addiction")
        // Stops at the first frame that marks the other tab, before the pages have moved.
        var waited = 0
        while (!isSelected("Addiction") && waited++ < 1000) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1))
        }
        activity.onBackPressedDispatcher.onBackPressed()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))

        assertTrue(isSelected("Sport"))
        assertFalse(activity.isFinishing)
    }

    @Test
    fun theBarFollowsTheTabAndBackReturnsToSport() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(false)
        val activity = start().get()
        waitFor("Today")
        click("Addiction")
        waitFor("Add addiction")

        activity.onBackPressedDispatcher.onBackPressed()
        // Both pages are there while one slides over to the other.
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            nodes()
        }
        waitFor("Add set")
        assertFalse("Add addiction" in texts())
        assertFalse(activity.isFinishing)
        // On the first tab "Back" leaves the app again.
        assertFalse(activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun withoutAScreenLockTheAppOpensAndTheSwitchIsOffAndExplained() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(false)
        start()
        click("Settings")
        waitFor("First turn on the phone's screen lock")
        val switch = nodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Switch }
        assertEquals(ToggleableState.Off, switch.config[SemanticsProperties.ToggleableState])
        assertTrue(SemanticsProperties.Disabled in switch.config)
    }
}
