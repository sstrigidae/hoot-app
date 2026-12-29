package app.hibou.tracker.ui.sport.today

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.core.view.children
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.ui.theme.AppTheme
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The grid of sets on a narrow screen with the largest font; real text sizes need native graphics. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 2f)
class ExerciseCardTest {
    private val exercise = Exercise("row", "Ряд", "Barbell row", ExerciseType.WEIGHT_REPS, emptyMap())

    private fun sets(count: Int) = List(count) {
        WorkoutSet(id = it + 1L, exerciseId = "row", at = Instant.EPOCH, weightKg = 102.5, reps = 12)
    }

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    private fun card(
        sets: List<WorkoutSet>,
        onRemove: (String) -> Unit = {},
        locale: Locale = Locale.UK,
        exercise: Exercise = this.exercise,
    ): List<SemanticsNode> {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val workout = TodayWorkout(1, 5, listOf(TodayExercise(exercise, sets)))
        activity.setContent {
            AppTheme {
                LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp)) {
                    workoutList(listOf(workout), locale, onExercise = {}, onSet = {}, onRemove = onRemove)
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        val root = views(activity.window.decorView).filterIsInstance<RootForTest>().single()
        root.measureAndLayoutForTest()
        return nodes(root.semanticsOwner.unmergedRootSemanticsNode)
    }

    private fun List<SemanticsNode>.chips() = filter { node ->
        SemanticsActions.OnClick in node.config && node.children.any { "102.5 × 12" in it.texts() }
    }

    private fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun SemanticsNode.lines(): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().lineCount
    }

    @Test
    fun `sets form a left aligned grid of equally wide touch targets`() {
        val nodes = card(sets(5))
        val chips: List<Rect> = nodes.chips().map { it.touchBoundsInRoot }
        val px = { dp: Int -> dp * 2f }

        assertEquals(5, chips.size)
        assertEquals(1, chips.map { it.width }.distinct().size)
        assertTrue(chips.all { it.height >= px(48) && it.width >= px(48) })
        assertTrue(chips.all { it.left >= 0 && it.right <= px(360) })
        // Several rows, each starting at the same left edge.
        val rows = chips.groupBy { it.top }.values
        assertTrue(rows.size > 1)
        assertEquals(1, rows.map { row -> row.minOf { it.left } }.distinct().size)
        // No value is broken into two lines.
        assertTrue(nodes.filter { "102.5 × 12" in it.texts() }.all { it.lines() == 1 })
    }

    @Test
    fun `the grid is under the name`() {
        val nodes = card(sets(2))
        val name = nodes.first { "Barbell row" in it.texts() }.boundsInRoot

        assertTrue(nodes.chips().all { it.boundsInRoot.top >= name.bottom })
    }

    @Test
    fun `in Ukrainian the English name is under the name`() {
        val nodes = card(sets(1), locale = Locale.forLanguageTag("uk"))
        val name = nodes.first { "Ряд" in it.texts() }.boundsInRoot
        val english = nodes.first { "Barbell row" in it.texts() }.boundsInRoot

        assertTrue(english.top >= name.bottom)
    }

    @Test
    fun `an English screen and an exercise with one name have no second line`() {
        assertTrue(card(sets(1)).none { "Ряд" in it.texts() })

        val own = exercise.copy(nameUk = "Моя вправа", nameEn = "Моя вправа")
        val nodes = card(sets(1), locale = Locale.forLanguageTag("uk"), exercise = own)

        assertEquals(1, nodes.count { "Моя вправа" in it.texts() })
    }

    @Test
    fun `a long press on the name or a set asks to remove the exercise`() {
        val removed = mutableListOf<String>()
        val nodes = card(sets(2), onRemove = { removed += it })
        val pressable = nodes.filter { SemanticsActions.OnLongClick in it.config }

        pressable.forEach { it.config[SemanticsActions.OnLongClick].action!!() }

        // The name and both chips.
        assertEquals(listOf("row", "row", "row"), removed)
    }
}
