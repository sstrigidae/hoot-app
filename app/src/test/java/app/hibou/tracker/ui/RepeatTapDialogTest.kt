package app.hibou.tracker.ui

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
import app.hibou.tracker.R
import app.hibou.tracker.Shortcut
import app.hibou.tracker.shortcutIntent
import app.hibou.tracker.ui.addiction.home.repeatTapText
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer

/** The second line of "Record a relapse now?" and the tile of taps, in a running app. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w600dp-h900dp")
class RepeatTapDialogTest {
    @get:Rule val noonZone = NoonZone()
    private lateinit var running: ActivityController<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<App>()

    @Before
    fun prepare() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        runBlocking { app.container.addictionRepository.addAddiction("Test", Instant.now() - Duration.ofDays(2)) }
    }

    @After
    fun close() {
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    private fun nodes() = WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
        .onEach { it.measureAndLayoutForTest() }
        .flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }

    private fun texts() = nodes().flatMap {
        it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } +
            it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }

    private fun idle(times: Int = 30) = repeat(times) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
        nodes()
    }

    private fun waitFor(text: String) {
        // Real time, which the database and a busy machine take.
        val deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos()
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            if (text in texts()) return
            Thread.sleep(10)
        }
        throw AssertionError("No \"$text\" in ${texts()}")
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
        idle()
    }

    private fun back() {
        running.get().onBackPressedDispatcher.onBackPressed()
        idle(60)
    }

    /** The relapse screen opens once the relapse is saved, and "Back" before that would leave the tab. */
    private fun recordAndReturn() {
        click("Record")
        waitFor("Skip")
        idle()
        back()
    }

    private fun addTap() = runBlocking {
        val id = app.container.addictionRepository.addictions.first().single().id
        app.container.addictionRepository.addRelapse(id, Instant.now())
    }

    private fun assertNoSecondLine() = assertTrue(texts().toString(), texts().none { "time today" in it })

    @Test
    fun englishOrdinalsUpToTwentyThree() {
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        val pattern = app.getString(R.string.relapse_repeat_today)
        val expected = "1st 2nd 3rd 4th 5th 6th 7th 8th 9th 10th 11th 12th 13th 14th 15th 16th 17th 18th 19th " +
            "20th 21st 22nd 23rd"

        assertEquals(
            expected.split(" ").map { "$it time today" },
            (1..23).map { repeatTapText(pattern, it, "en") },
        )
    }

    @Test
    fun theSecondTapOfTheDayIsNumberedFromTheButton() {
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Addiction")
        waitFor("Times per relapse day · 30d")
        click("Relapse")
        waitFor("Record a relapse now?")
        assertNoSecondLine()
        recordAndReturn()

        click("Relapse")
        waitFor("2nd time today")
        // Two relapses at one second are refused.
        Thread.sleep(1_100)
        recordAndReturn()

        click("Relapse")
        waitFor("3rd time today")
        click("Cancel")
        // One day with two taps.
        waitFor("2.0")
    }

    @Test
    fun theUrgeScreenAndTheUrgeRowNumberItToo() {
        addTap()
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Addiction")
        click("I feel an urge")
        // The urge row of the home screen has the same button.
        waitFor("Do a set and put the phone down")
        idle(60)
        click("I relapsed")
        waitFor("2nd time today")
        click("Cancel")
        back()

        waitFor("It passed")
        click("I relapsed")
        waitFor("2nd time today")
    }

    @Test
    fun theLauncherShortcutLeadsToTheSameQuestion() {
        addTap()
        running = Robolectric
            .buildActivity(MainActivity::class.java, app.shortcutIntent(Shortcut.URGE))
            .setup()
        // The urge row of the home screen has the same button, and is there before the timer opens.
        waitFor("Do a set and put the phone down")
        idle(60)
        click("I relapsed")
        waitFor("2nd time today")
    }

    @Test
    @Config(qualifiers = "uk-w600dp-h900dp")
    fun inUkrainian() {
        addTap()
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Залежність")
        waitFor("Разів за день зриву · 30д")
        waitFor("1,0")
        click("Зрив")
        waitFor("Уже 2-й раз сьогодні")
    }
}
