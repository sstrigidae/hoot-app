package app.hibou.tracker.ui

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.MainActivity
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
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

/** The tabs as a whole, in a running app. */
@RunWith(RobolectricTestRunner::class)
// Native graphics, so that texts are as wide as on a phone.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class TabsScreenTest {
    @get:Rule val noonZone = NoonZone()
    private lateinit var running: ActivityController<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<App>()

    @Before
    fun prepare() {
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

    private fun described(description: String) = nodes().firstOrNull {
        it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(description) == true
    }

    @Test
    fun theMenuUnderTheNameExportsAndSwitches() {
        runBlocking {
            val repository = app.container.addictionRepository
            val first = repository.addAddiction("Example", Instant.EPOCH)!!
            repository.addAddiction("Another example", Instant.EPOCH)
            repository.addRelapse(first, Instant.parse("2020-01-02T08:00:00Z"))
            app.container.settings.setLastAddictionId(first)
        }
        start()
        click("Addiction")
        click("Example")
        waitFor("Another example")
        frames(30)

        // The button is the node with the click, and the description is on its icon.
        fun export(name: String) = generateSequence(described("Export CSV: $name")) { it.parent }
            .first { SemanticsActions.OnClick in it.config }
        assertFalse(SemanticsProperties.Disabled in export("Example").config)
        assertTrue(SemanticsProperties.Disabled in export("Another example").config)

        click("Another example")
        frames(60)

        assertTrue(find("Add addiction") == null)
        // The choice is stored and read back on other threads, which the frames do not wait for.
        waitFor("Another example")
    }

    /** Drags the text by [down] dp, or by [right] dp sideways. */
    private fun drag(text: String, down: Float, right: Float = 0f) {
        val from = find(text)!!.boundsInWindow.center
        val window = WindowInspector.getGlobalWindowViews().last()
        val density = app.resources.displayMetrics.density
        val start = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to 0f, MotionEvent.ACTION_MOVE to 1f, MotionEvent.ACTION_UP to 1f)
            .forEach { (action, part) ->
                val x = from.x + right * density * part
                val y = from.y + down * density * part
                val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0)
                window.dispatchTouchEvent(event)
                event.recycle()
                frames(1)
            }
        frames(60)
    }

    @Test
    fun draggingTheNameGoesThroughTheAddictionsAndStopsAtTheEnds() {
        runBlocking {
            val repository = app.container.addictionRepository
            val first = repository.addAddiction("First", Instant.EPOCH)!!
            repository.addAddiction("Second", Instant.EPOCH)
            repository.addAddiction("Third", Instant.EPOCH)
            app.container.settings.setLastAddictionId(first)
        }
        start()
        click("Addiction")
        waitFor("First")
        frames(90)

        // Already at the first one.
        drag("First", 50f)
        assertTrue(find("First") != null)
        // Far enough for more steps than there are addictions.
        drag("First", -200f)
        waitFor("Third")
        assertTrue(find("First") == null && find("Second") == null)
        drag("Third", 45f)
        waitFor("Second")
        // A drag is not a tap.
        assertTrue(find("Add addiction") == null)

        // Sideways is left to the tabs.
        drag("Second", down = 0f, right = 320f)
        waitFor("Add set")
    }

    @Test
    @Config(qualifiers = "uk-w320dp-h800dp-xhdpi")
    fun theMilestoneCounterStaysInOneLineAtTheLargestFont() {
        RuntimeEnvironment.setFontScale(2f)
        runBlocking {
            for (day in 1L..60L) {
                val at = Instant.now() - Duration.ofDays(day)
                app.container.sportRepository.addSet(WorkoutSet(exerciseId = "pull_up", at = at, reps = 8))
            }
        }
        start()
        waitFor("Додати\nпідхід")
        generateSequence(described("Календар")) { it.parent }.first { SemanticsActions.OnClick in it.config }
            .config[SemanticsActions.OnClick].action!!()
        waitFor("Днів тренувань")
        frames(90)

        // The texts of the pills are silent, so only their places are left to check.
        val heights = listOf("10 днів", "50 днів", "Днів тренувань: 60 з 100").map {
            val pill = described(it)!!
            assertTrue(it, pill.boundsInRoot.right <= app.resources.displayMetrics.widthPixels)
            nodes(pill).last().size.height
        }
        assertEquals("A counter in two lines: $heights", 1, heights.distinct().size)
    }

    /** The text is whole, in one line and beside the button that comes after it. */
    private fun assertFits(text: String, next: String) {
        val node = find(text)!!
        val layout = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!(layout)
        assertFalse(text, layout.single().hasVisualOverflow)
        assertEquals(text, 1, layout.single().lineCount)
        val button = nodes().first { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(next) == true }
        assertTrue(text, node.boundsInRoot.right <= button.boundsInRoot.left)
        assertTrue(text, button.boundsInRoot.width > 0)
    }

    @Test
    @Config(qualifiers = "uk-w360dp-h800dp-xhdpi")
    fun theTitlesBesideTheOwlsFitAtTheLargestFont() {
        RuntimeEnvironment.setFontScale(2f)
        runBlocking {
            app.container.sportRepository.addSet(WorkoutSet(exerciseId = "pull_up", at = Instant.now(), reps = 8))
            for (preset in AddictionPreset.entries) {
                app.container.addictionRepository.addAddiction(preset.nameEn, Instant.EPOCH)
            }
        }
        start()
        val today = app.getString(R.string.today_minutes, 3)
        waitFor(today)
        assertFits(today, "Календар")
        click("Залежність")
        for (preset in AddictionPreset.entries) {
            runBlocking {
                val id = app.container.addictionRepository.findAddiction(preset.nameEn)!!
                app.container.settings.setLastAddictionId(id)
            }
            waitFor(preset.nameUk)
            frames(60)
            assertFits(preset.nameUk, "Історія")
        }
    }
}
