package app.hibou.tracker

import android.content.Intent
import android.content.pm.ShortcutManager
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Bundle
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
import app.hibou.tracker.domain.addiction.HistoryEntry
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

private const val PICKER = "Search exercise"
private const val TIMER = "Do a set and put the phone down"

@RunWith(RobolectricTestRunner::class)
// Apart from the tests of view models, which would leave Compose with an unfinished frame for the next test.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w600dp-h900dp")
class ShortcutsTest {
    private lateinit var running: ActivityController<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<App>()
    private val repository = app.container.addictionRepository

    @Before
    fun prepare() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
    }

    /** Compose shares its frame clock between tests, so none may leave a frame waiting. */
    @After
    fun close() {
        running.pause().stop().destroy()
        idle()
    }

    private fun idle() = repeat(60) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
        nodes()
        Thread.sleep(2)
    }

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    private fun nodes() = WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
        .onEach { it.measureAndLayoutForTest() }
        .flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }

    private fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun texts() = nodes().flatMap { it.texts() }

    private fun await(what: String, done: () -> Boolean) {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            if (done()) return
            Thread.sleep(10)
        }
        throw AssertionError("No $what in ${texts()}")
    }

    private fun waitFor(text: String) = await(text) { text in texts() }

    private fun click(label: String) {
        waitFor(label)
        val click = generateSequence(nodes().last { label in it.texts() }) { it.parent }
            .firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick) }
        assertTrue(click.action!!())
    }

    private fun back() {
        running.get().onBackPressedDispatcher.onBackPressed()
        idle()
    }

    private fun start(intent: Intent, state: Bundle? = null) {
        running = Robolectric.buildActivity(MainActivity::class.java, intent)
        if (state == null) running.setup() else running.setup(state)
    }

    private fun startNormally() = start(Intent(Intent.ACTION_MAIN))

    private fun use(shortcut: Shortcut) {
        running.pause().newIntent(app.shortcutIntent(shortcut)).resume()
        idle()
    }

    private fun addAddiction(name: String = "Sample"): Long =
        runBlocking { repository.addAddiction(name, Instant.now() - Duration.ofDays(1))!! }

    private fun urges(id: Long) =
        runBlocking { repository.history(id).first() }.entries.filterIsInstance<HistoryEntry.OfUrge>()

    private fun published() = app.getSystemService(ShortcutManager::class.java).dynamicShortcuts

    @Test
    fun theUrgeShortcutIsThereOnlyWithAnAddiction() {
        startNormally()
        await("shortcut") { published().map { it.id } == listOf("add_set") }

        val id = addAddiction()
        await("shortcuts") { published().map { it.shortLabel } == listOf("Add set", "Urge") }

        runBlocking { repository.deleteAddiction(id) }
        await("shortcut") { published().map { it.id } == listOf("add_set") }
    }

    @Test
    fun theIconsAreAdaptive() {
        startNormally()
        Shortcut.entries.forEach { assertTrue(app.getDrawable(it.icon) is AdaptiveIconDrawable) }
    }

    @Test
    fun aShortcutLooksLikeTheAppIconToTheSystemButOpensItsScreenOnce() {
        startNormally()
        val icon = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClass(app, MainActivity::class.java)
        val shortcut = app.shortcutIntent(Shortcut.URGE)

        assertTrue(shortcut.filterEquals(icon))
        assertEquals(Shortcut.URGE, shortcut.shortcut())
        assertNull(icon.shortcut())
        assertNull(shortcut.addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY).shortcut())
    }

    @Test
    fun aShortcutThatDidNotOpenBeforeLeavingIsForgotten() {
        val id = addAddiction()
        // Left before the first frame.
        running = Robolectric.buildActivity(MainActivity::class.java, app.shortcutIntent(Shortcut.URGE))
        running.create().start().stop().restart().resume().visible()
        waitFor("Today")
        idle()

        assertTrue(urges(id).isEmpty())
        assertFalse(TIMER in texts())
    }

    @Test
    fun theLabelsFollowTheLanguage() {
        addAddiction()
        startNormally()
        await("shortcuts") { published().map { it.shortLabel } == listOf("Add set", "Urge") }

        RuntimeEnvironment.setQualifiers("+uk")
        running.configurationChange(app.resources.configuration)

        await("shortcuts") { published().map { it.shortLabel } == listOf("Додати підхід", "Тягне") }
    }

    @Test
    fun theUrgeShortcutUsedAgainKeepsOneUrgeAndOneScreen() {
        val id = addAddiction()
        start(app.shortcutIntent(Shortcut.URGE))
        waitFor(TIMER)

        use(Shortcut.URGE)
        use(Shortcut.ADD_SET)
        waitFor(PICKER)
        use(Shortcut.URGE)

        waitFor(TIMER)
        assertEquals(1, urges(id).size)
        back()
        assertFalse(TIMER in texts())
        // The home screen of the addiction, not the sport tab the app starts with.
        waitFor("I feel an urge")
        back()
        waitFor("Add set")
        assertFalse(running.get().onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun anUrgeTakenBackFromTheShortcutCanBeRestored() {
        val id = addAddiction()
        start(app.shortcutIntent(Shortcut.URGE))
        click("By mistake")
        waitFor("Urge not recorded")
        assertTrue(urges(id).isEmpty())
    }

    @Test
    fun theSetShortcutUsedAgainOpensOnePickerOverTheCurrentScreen() {
        startNormally()
        click("Settings")
        waitFor("Days per week for the streak")
        idle()

        use(Shortcut.ADD_SET)
        waitFor(PICKER)
        use(Shortcut.ADD_SET)

        waitFor(PICKER)
        back()
        assertFalse(PICKER in texts())
        waitFor("Days per week for the streak")
    }

    @Test
    fun aRecreatedActivityDoesNotRepeatTheShortcut() {
        start(app.shortcutIntent(Shortcut.ADD_SET))
        waitFor(PICKER)
        idle()
        back()
        assertFalse(PICKER in texts())

        val saved = Bundle()
        running.pause().stop().saveInstanceState(saved).destroy()
        start(app.shortcutIntent(Shortcut.ADD_SET), saved)
        waitFor("Today")
        idle()

        assertFalse(PICKER in texts())
    }

    @Test
    fun withoutAnAddictionAnOldUrgeShortcutOpensTheAddictionTab() {
        start(app.shortcutIntent(Shortcut.URGE))
        waitFor("Add addiction")
        assertFalse(TIMER in texts())
    }
}
