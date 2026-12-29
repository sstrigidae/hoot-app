package app.hibou.tracker.ui.sport.figure

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.data.catalog.readCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CloseUpDataTest {
    private val closeUps = readCloseUps(File("src/main/assets/closeups.json").inputStream())
    private val catalog = readCatalog(File("src/main/assets/exercises.json").inputStream())
    private val languages = listOf("uk", "en")
    private val density = Density(1f)
    private val measurer = TextMeasurer(
        createFontFamilyResolver(ApplicationProvider.getApplicationContext<App>()),
        density,
        LayoutDirection.Ltr,
    )

    private val allOps = closeUps.parts.values.flatten() + closeUps.drawings.values.flatMap { it.ops }

    @Test
    fun everyExerciseThatShowsHandsOrFeetHasADrawing() {
        val uses = closeUps.exercises.values
        assertEquals(67, uses.count { it.hands != null })
        assertEquals(30, uses.count { it.feet != null })
        assertEquals(emptySet<String>(), closeUps.exercises.keys - catalog.map { it.id }.toSet())
        assertEquals(closeUps.drawings.keys, uses.flatMap { listOfNotNull(it.hands, it.feet) }.toSet())
    }

    @Test
    fun everyKeyPartAndColourResolves() {
        val keys = closeUps.drawings.values.flatMap { listOf(it.title, it.text, it.hint) } + allOps.mapNotNull { it.t }
        assertEquals(emptyList<String>(), keys.filterNot { it in closeUps.strings })
        assertEquals(emptyList<String>(), allOps.mapNotNull { it.use }.filterNot { it in closeUps.parts })
        val tokens = allOps.flatMap { listOfNotNull(it.f, it.s, it.c) }.toSet()
        assertEquals(emptySet<String>(), tokens - closeUps.colors.keys - setOf("ink", "muted", "accent"))
        assertTrue(closeUps.colors.values.all { it.size == 2 })
    }

    @Test
    fun everyTextHasBothLanguages() {
        val cyrillic = Regex("\\p{IsCyrillic}")
        val wrong = closeUps.strings.values.filter {
            it.uk.isBlank() || it.en.isBlank() || cyrillic.containsMatchIn(it.en)
        }
        assertEquals(emptyList<LocalText>(), wrong)
    }

    @Test
    fun everyDrawingIsDrawnInBothLanguages() {
        val (width, height) = closeUps.viewBox
        val bitmap = ImageBitmap(width.toInt(), height.toInt())
        closeUps.drawings.values.forEach { drawing ->
            val paths = closeUps.paths(drawing)
            languages.forEach { language ->
                CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap), Size(width, height)) {
                    drawCloseUp(closeUps, drawing, paths, language, measurer) { Color.Black }
                }
            }
        }
    }

    @Test
    fun textsInsideTheDrawingsStayApartAndInside() {
        val (width, height) = closeUps.viewBox
        val wrong = mutableListOf<String>()
        closeUps.drawings.forEach { (id, drawing) ->
            languages.forEach { language ->
                val boxes = drawing.ops.filter { it.t != null }.map { op ->
                    val words = closeUps.strings.getValue(op.t!!).get(language)
                    val (result, topLeft) = density.placeText(measurer, op, words, Color.Black)
                    words to Rect(topLeft, result.size.toSize())
                }
                boxes.forEachIndexed { i, (words, box) ->
                    if (box.left < 0 || box.top < -1 || box.right > width || box.bottom > height + 1) {
                        wrong += "$id $language: \"$words\" leaves the drawing: $box"
                    }
                    // Lines of one note stand close: a unit of their boxes may be shared.
                    boxes.drop(i + 1).filter { box.deflate(1f).overlaps(it.second.deflate(1f)) }.forEach {
                        wrong += "$id $language: \"$words\" covers \"${it.first}\""
                    }
                }
            }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }
}
