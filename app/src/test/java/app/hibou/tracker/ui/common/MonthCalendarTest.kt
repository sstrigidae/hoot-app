package app.hibou.tracker.ui.common

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.children
import app.hibou.tracker.MainActivity
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer

@RunWith(RobolectricTestRunner::class)
class MonthCalendarTest {
    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    @Test
    fun aDayWithACountIsDescribedAsARelapseWithItsTaps() {
        // As the other tests of a running app do: otherwise the ones after this get no frames.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val running = Robolectric.buildActivity(MainActivity::class.java).setup()
        running.get().setContent {
            MonthCalendar(
                month = YearMonth.of(2020, 1),
                marked = emptySet(),
                dotted = emptySet(),
                locale = Locale.US,
                canGoNext = false,
                onPrevious = {},
                onNext = {},
                onDay = {},
                counts = mapOf(LocalDate.of(2020, 1, 3) to 2, LocalDate.of(2020, 1, 4) to 1),
            )
        }
        repeat(30) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)) }

        val descriptions = WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
            .onEach { it.measureAndLayoutForTest() }
            .flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }
            .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

        assertTrue(descriptions.toString(), "January 3, relapse, 2 taps" in descriptions)
        assertTrue(descriptions.toString(), "January 4, relapse" in descriptions)
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    @Test
    fun weeksStartOnMondayAndAreFullRows() {
        // 1 January 2020 was a Wednesday.
        val weeks = monthWeeks(YearMonth.of(2020, 1))

        assertEquals(listOf(null, null, 1, 2, 3, 4, 5), weeks.first().map { it?.dayOfMonth })
        assertEquals(listOf(27, 28, 29, 30, 31, null, null), weeks.last().map { it?.dayOfMonth })
        assertEquals(List(weeks.size) { 7 }, weeks.map { it.size })
    }

    @Test
    fun aMonthThatStartsOnMondayHasNoLeadingGap() {
        val weeks = monthWeeks(YearMonth.of(2021, 2))

        assertEquals(LocalDate.of(2021, 2, 1), weeks.first().first())
        assertEquals(4, weeks.size)
    }
}
