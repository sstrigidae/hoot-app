package app.hibou.tracker.ui.sport.figure

import app.hibou.tracker.data.catalog.readCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class FigureDataTest {
    private val figures = readFigures(File("src/main/assets/figures.json").inputStream())
    private val catalog = readCatalog(File("src/main/assets/exercises.json").inputStream())

    @Test
    fun everyCatalogExerciseHasAFigureAndNothingElse() {
        assertEquals(186, figures.exercises.size)
        assertEquals(catalog.map { it.id }.toSet(), figures.exercises.keys)
    }

    @Test
    fun musclesOfEveryFigureAreTheZonesOfTheExercise() {
        assertEquals(
            catalog.associate { it.id to it.zones.keys },
            catalog.associate { it.id to figures.exercises.getValue(it.id).activation.keys },
        )
    }

    @Test
    fun closeUpsAndDrawingsOfEveryExerciseExist() {
        figures.exercises.forEach { (id, ex) ->
            assertEquals(id, emptyList<String>(), ex.detail.views.filterNot { it in figures.anatomy.views })
            assertEquals(id, emptyList<String>(), ex.detail.weights.keys.filterNot { it in figures.anatomy.names })
            assertEquals(id, emptyList<String>(), listOfNotNull(ex.hands, ex.feet).filterNot { it in figures.grips })
            assertEquals(id, true, ex.detail.text.uk.isNotBlank())
        }
    }

    @Test
    fun textFollowsTheLanguage() {
        assertEquals("Peak", LocalText("Пік", "Peak").get("en"))
        assertEquals("Peak", LocalText("Пік", "Peak").get("de"))
        assertEquals("Пік", LocalText("Пік", "Peak").get("uk"))
    }

    @Test
    fun everyTextHasAnEnglishVersion() {
        val anatomy = figures.anatomy
        val texts = anatomy.names.values +
            anatomy.views.values.flatMap { window -> window.marks.values.map { it.label } + window.tab } +
            figures.grips.values.flatMap { listOf(it.title, it.text, it.hint) } +
            figures.exercises.values.flatMap { it.phases + it.detail.text }
        val cyrillic = Regex("\\p{IsCyrillic}")
        assertEquals(emptyList<LocalText>(), texts.filter { it.en.isBlank() || cyrillic.containsMatchIn(it.en) })
    }

    @Test
    fun englishKeepsTheAnatomyOnlyCaveat() {
        val caveated = figures.exercises.filterValues { "вимірювань не знайдено" in it.detail.text.uk }
        assertEquals(
            emptySet<String>(),
            caveated.filterValues { "no measurements were found" !in it.detail.text.en }.keys,
        )
    }

    @Test
    fun everyLoopNamesExistingPosesAndHasItsPhases() {
        figures.exercises.forEach { (id, ex) ->
            assertEquals(id, emptyList<String>(), ex.loop.map { it.pose }.filterNot { it in ex.poses })
            assertEquals(id, ex.loop.size * 2, ex.phases.size)
            assertEquals(id, emptyList<LocalText>(), ex.phases.filter { it.uk.isBlank() })
        }
    }
}
