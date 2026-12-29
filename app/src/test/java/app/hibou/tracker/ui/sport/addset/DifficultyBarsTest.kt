package app.hibou.tracker.ui.sport.addset

import android.content.ComponentName
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.ui.theme.AppTheme
import app.hibou.tracker.ui.theme.DarkColors
import app.hibou.tracker.ui.theme.DarkExtraColors
import app.hibou.tracker.ui.theme.LightColors
import app.hibou.tracker.ui.theme.LightExtraColors
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

private const val NAME = "Підтягування широким хватом"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "uk-w360dp-h800dp-xhdpi")
class DifficultyBarsTest {
    private val app = ApplicationProvider.getApplicationContext<App>()

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    @Test
    fun onlyExercisesWithoutWeightsHaveADifficulty() {
        val exercises = runBlocking { app.container.sportRepository.exercises.first() }

        exercises.forEach {
            assertEquals(it.id, if (it.type == ExerciseType.WEIGHT_REPS) null else it.level, it.difficulty)
        }
        assertEquals(setOf(1, 2, 3, 4), exercises.mapNotNull { it.difficulty }.toSet())
    }

    @Test
    fun theColoursStandOutFromTheRows() {
        fun contrast(a: Color, b: Color): Float {
            val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
            return (light + 0.05f) / (dark + 0.05f)
        }
        LightExtraColors.difficulty.forEach { assertTrue(contrast(it, LightColors.surfaceContainer) >= 3) }
        DarkExtraColors.difficulty.forEach { assertTrue(contrast(it, DarkColors.surfaceContainer) >= 3) }
    }

    private fun checkRow(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        running.get().setContent {
            AppTheme {
                Column(Modifier.padding(horizontal = 12.dp)) {
                    for (level in 1..4) {
                        ExerciseRow(
                            AnnotatedString(NAME),
                            "10 кг × 8".takeIf { level > 2 },
                            RoundedCornerShape(8.dp),
                            {},
                            {},
                            difficulty = level,
                        ) { Spacer(Modifier.size(46.dp)) }
                    }
                }
            }
        }
        val decor = running.get().window.decorView
        repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16)) }
        val all = views(decor).filterIsInstance<RootForTest>()
            .onEach { it.measureAndLayoutForTest() }
            .flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }

        assertEquals(
            listOf("легкий", "середній", "важкий", "екстремальний").map { "Складність: $it" },
            all.flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() },
        )
        val names = all.filter { it.config.getOrNull(SemanticsProperties.Text)?.first()?.text == NAME }
        assertEquals(4, names.size)
        names.forEach { name ->
            val layout = mutableListOf<TextLayoutResult>()
            assertTrue(name.config[SemanticsActions.GetTextLayoutResult].action!!(layout))
            // Lines end only between words.
            for (line in 0 until layout.single().lineCount - 1) {
                assertEquals(' ', NAME[layout.single().getLineEnd(line) - 1])
            }
        }
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    @Test
    fun longNamesKeepTheirWordsWhole() = checkRow(1f)

    @Test
    fun longNamesKeepTheirWordsWholeAtALargeFont() = checkRow(2f)
}
