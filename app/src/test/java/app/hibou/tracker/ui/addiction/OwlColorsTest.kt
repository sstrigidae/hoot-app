package app.hibou.tracker.ui.addiction

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OwlColorsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val themes = listOf("drawable" to false, "drawable-night" to true)

    private fun name(owl: Int) = context.resources.getResourceEntryName(owl)

    private fun hex(color: Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)

    /** Without the comment on the first line. */
    private fun drawable(directory: String, name: String) =
        File("src/main/res/$directory/$name.xml").readLines().drop(1).joinToString("\n")

    @Test
    fun aColouredOwlIsTheBrownOneWithAnotherBodyAndEdge() {
        for ((directory, dark) in themes) {
            val brown = owlBody(null, null, dark)
            val standard = drawable(directory, "owl")
            for (body in listOf(brown.first, brown.second)) {
                assertEquals(directory, 1, standard.split("fillColor=\"${hex(body)}\"").size - 1)
            }
            for (color in PaletteColor.entries) {
                val (body, edge) = owlBody(null, color, dark)
                val file = "owl_" + color.name.lowercase()

                assertEquals(file, name(addictionOwl(null, color)))
                assertEquals(
                    "$directory/$file",
                    standard.replace(hex(brown.first), hex(body)).replace(hex(brown.second), hex(edge)),
                    drawable(directory, file),
                )
            }
        }
    }

    @Test
    fun aPresetIgnoresTheColour() {
        for (preset in AddictionPreset.entries) {
            assertEquals(addictionOwl(preset, null), addictionOwl(preset, PaletteColor.RED))
            assertEquals(owlBody(preset, null, false), owlBody(preset, PaletteColor.RED, false))
        }
        assertEquals("owl", name(addictionOwl(null, null)))
    }

    @Test
    fun everyOwlHasADarkOne() {
        val (light, dark) = themes.map { (directory, _) ->
            File("src/main/res/$directory").list().orEmpty().filter { it.matches(Regex("owl.*\\.xml")) }.toSet()
        }

        assertEquals(light, dark)
    }
}
