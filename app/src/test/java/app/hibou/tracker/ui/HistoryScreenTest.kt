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
import app.hibou.tracker.domain.sport.dayOf
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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

/** The rows of the history and the calendar of an addiction with two taps on one day, in a running app. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w600dp-h2000dp")
class HistoryScreenTest {
    @get:Rule val noonZone = NoonZone()
    private lateinit var running: ActivityController<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<App>()
    // Lazy, to be counted in the zone of the rule.
    private val yesterday by lazy { LocalDate.now().minusDays(1) }

    private fun at(day: LocalDate, hour: Int) = day.atTime(LocalTime.of(hour, 0)).atZone(ZoneId.systemDefault()).toInstant()

    @Before
    fun prepare() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        runBlocking {
            val repository = app.container.addictionRepository
            val id = checkNotNull(repository.addAddiction("Test", at(yesterday, 12) - Duration.ofDays(3)))
            repository.addRelapse(id, at(yesterday, 12))
            repository.addRelapse(id, at(yesterday, 13))
        }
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
        repeat(300) {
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

    private fun count(part: String) = texts().count { part in it }

    private fun openPanelOfLastTap() {
        click("Relapse")
        waitFor("Delete")
    }

    private fun deleteOpenedTap() {
        click("Delete")
        waitFor("Delete the relapse? The periods next to it will merge")
        click("Delete")
        idle(100)
    }

    private fun savedTaps() = runBlocking {
        val repository = app.container.addictionRepository
        repository.relapses(checkNotNull(repository.findAddiction("Test"))).first()
    }

    @Test
    fun tapsAreDeletedFromThePanelOfTheirDay() {
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Addiction")
        click("History")
        click("2 taps")
        idle(60)
        openPanelOfLastTap()
        deleteOpenedTap()

        assertEquals(1, savedTaps().size)
        assertEquals(texts().toString(), 0, texts().count { it == "2 taps" })
        // The row of the list and the one left in the panel of the day.
        assertEquals(texts().toString(), 2, texts().count { it == "Relapse" })

        openPanelOfLastTap()
        deleteOpenedTap()

        assertEquals(0, savedTaps().size)
        waitFor("No records")
        assertEquals(texts().toString(), 0, texts().count { it == "Relapse" })
        assertEquals(1, count("Counting started "))
    }

    @Test
    fun aTapMovedToAnotherDayLeavesThePanel() {
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Addiction")
        click("History")
        click("2 taps")
        idle(60)
        val tap = savedTaps().maxBy { it.at }
        runBlocking {
            app.container.addictionRepository.updateRelapse(tap.id, at(yesterday.minusDays(1), 13), null, emptySet())
        }
        idle(100)

        assertEquals(texts().toString(), 0, texts().count { it == "2 taps" })
        // Two rows of the list and the one left in the panel of the day.
        assertEquals(texts().toString(), 3, texts().count { it == "Relapse" })
        // 2 whole days to the moved tap, 23 hours from it to the next one.
        assertEquals(texts().toString(), 1, count("· 2d"))
        assertEquals(texts().toString(), 1, count("· 0d"))
    }

    @Test
    fun aDayHasOneRowThatOpensItsTaps() {
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Addiction")
        click("History")
        waitFor("2 taps")
        assertEquals(1, texts().count { it == "Relapse" })
        // The 3 whole days from the start to the first tap.
        assertEquals(texts().toString(), 1, count("· 3d"))
        assertEquals(1, count("Counting started "))

        click("2 taps")
        idle(60)
        // The row of the list and the two of the panel.
        assertEquals(texts().toString(), 3, texts().count { it == "Relapse" })
    }

    @Test
    fun theCalendarHasTheNumberOfTaps() {
        running = Robolectric.buildActivity(MainActivity::class.java).setup()
        click("Addiction")
        click("Charts")
        val day = DateTimeFormatter.ofPattern("MMMM d", Locale.US).format(yesterday)
        // It opens on the month of the current day, which yesterday may be before.
        val opened = dayOf(Instant.now(), ZoneId.systemDefault())
        if (YearMonth.from(yesterday) != YearMonth.from(opened)) click("Previous month")
        waitFor("$day, relapse, 2 taps")
    }
}
