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
    fun everyLoopNamesExistingPosesAndHasItsPhases() {
        figures.exercises.forEach { (id, ex) ->
            assertEquals(id, emptyList<String>(), ex.loop.map { it.pose }.filterNot { it in ex.poses })
            assertEquals(id, ex.loop.size * 2, ex.phases.size)
            assertEquals(id, emptyList<LocalText>(), ex.phases.filter { it.uk.isBlank() })
        }
    }
}
