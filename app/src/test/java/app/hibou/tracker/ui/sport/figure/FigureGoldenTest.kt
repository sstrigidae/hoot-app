package app.hibou.tracker.ui.sport.figure

import app.hibou.tracker.data.catalog.readCatalog
import java.io.File
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** Compares the port with values the prototype's own rig.js computed (figures-golden.json). */
class FigureGoldenTest {
    private val figures = readFigures(File("src/main/assets/figures.json").inputStream())
    private val zones = readCatalog(File("src/main/assets/exercises.json").inputStream()).associate { it.id to it.zones }
    private val golden = Json.parseToJsonElement(File("src/test/resources/figures-golden.json").readText()).jsonObject
    private val drawer = FigureDrawer(figures)

    private val theme = golden.getValue("theme").jsonObject.mapValues {
        (0xFF000000 or it.value.jsonPrimitive.content.removePrefix("#").toLong(16)).toInt()
    }
    private val palette = FigurePalette(
        card = theme.getValue("card"),
        sil = theme.getValue("sil"),
        zone0 = theme.getValue("zone0"),
        primary = theme.getValue("PRIMARY"),
        secondary = theme.getValue("SECONDARY"),
        minor = theme.getValue("MINOR"),
        gear = theme.getValue("gear"),
        gear2 = theme.getValue("gear2"),
        steel = theme.getValue("steel"),
        floor = theme.getValue("floor"),
    )

    private fun JsonElement.number() = jsonPrimitive.double

    @Test
    fun jointsAndActivationOfEveryExercise() {
        val expected = golden.getValue("joints").jsonObject
        assertEquals(figures.exercises.keys, expected.keys)
        expected.forEach { (id, samples) ->
            val ex = figures.exercises.getValue(id)
            samples.jsonArray.map { it.jsonObject }.forEach { sample ->
                val time = sample.getValue("time").number()
                val j = solve(figures.bone, ex, poseAt(ex, time))
                val numbers = mutableListOf<Double>()
                fun add(vararg points: V) = points.forEach { numbers += listOf(it.x, it.y, it.z) }
                add(j.p, j.s, j.n)
                numbers += listOf(j.a, j.neck)
                j.bar?.let { add(it) }
                for (s in listOf(j.near, j.far)) {
                    add(s.sh, s.elbow, s.wrist, s.hand, s.hp, s.knee, s.ankle)
                    numbers += listOf(s.foot, s.point, s.miss, s.turn, s.toe ?: 0.0)
                }
                val wanted = sample.getValue("joints").jsonArray
                assertEquals(id, wanted.size, numbers.size)
                wanted.forEachIndexed { i, value ->
                    // Null is a number rig.js leaves undefined in a view that does not draw it.
                    if (value != JsonNull) assertEquals("$id at $time, number $i", value.number(), numbers[i], 0.1)
                }

                val position = positionAt(ex, time)
                assertEquals(id, sample.getValue("position").number(), position, 0.01)
                val activation = activationAt(ex, position).mapKeys { it.key.name }
                val wantedActivation = sample.getValue("activation").jsonObject
                assertEquals(id, wantedActivation.keys, activation.keys)
                wantedActivation.forEach { (zone, value) ->
                    assertEquals("$id $zone at $time", value.number(), activation.getValue(zone), 0.01)
                }
            }
        }
    }

    private class Op(val kind: String, val color: Int, val width: Double, val numbers: DoubleArray)

    private class Recorder(private val full: Boolean) : Pen {
        val ops = mutableListOf<Op>()

        private fun path(kind: String, color: Int, width: Double, points: DoubleArray) {
            val xs = points.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = points.filterIndexed { i, _ -> i % 2 == 1 }
            val numbers = if (full) {
                points
            } else {
                doubleArrayOf(points.size.toDouble(), xs.average(), ys.average(), xs.min(), ys.min(), xs.max(), ys.max())
            }
            ops += Op(kind, color, width, numbers)
        }

        override fun fill(shape: Outline, color: Int) = path("fill", color, 0.0, shape.points)

        override fun stroke(shape: Outline, color: Int, width: Double) = path("stroke", color, width, shape.points)

        override fun line(a: V, b: V, width: Double, color: Int, round: Boolean) =
            path(if (round) "round" else "butt", color, width, doubleArrayOf(a.x, a.y, b.x, b.y))

        override fun disc(center: V, radius: Double, color: Int) {
            ops += Op("disc", color, 0.0, doubleArrayOf(center.x, center.y, radius))
        }

        override fun ring(center: V, radius: Double, width: Double, color: Int) {
            ops += Op("ring", color, width, doubleArrayOf(center.x, center.y, radius))
        }
    }

    /** The same shapes in the same order and colours as the prototype draws them. */
    private fun assertDrawing(id: String, time: Double, expected: JsonElement, full: Boolean) {
        val ex = figures.exercises.getValue(id)
        val pen = Recorder(full)
        drawer.draw(pen, ex, zones.getValue(id), poseAt(ex, time), palette, activationAt(ex, positionAt(ex, time)))
        val wanted = expected.jsonArray.map { it.jsonArray }
        assertEquals(id, wanted.map { it[0].jsonPrimitive.content }, pen.ops.map { it.kind })
        wanted.zip(pen.ops).forEachIndexed { index, (want, op) ->
            val name = "$id, shape $index"
            val color = (0xFF000000 or want[1].jsonPrimitive.content.removePrefix("#").toLong(16)).toInt()
            assertEquals(name, Integer.toHexString(color), Integer.toHexString(op.color))
            if (op.kind != "fill" && op.kind != "disc") assertEquals(name, want[2].number(), op.width, 0.01)
            val numbers = want[3].jsonArray.map { it.number() }
            assertEquals(name, numbers.size, op.numbers.size)
            numbers.forEachIndexed { i, value ->
                if (abs(value - op.numbers[i]) > 0.1) assertEquals("$name, number $i", value, op.numbers[i], 0.1)
            }
        }
    }

    @Test
    fun drawingOfEverySideViewExercise() {
        val expected = golden.getValue("drawings").jsonObject
        assertEquals(figures.exercises.filterValues { it.view == null }.keys, expected.keys)
        expected.forEach { (id, ops) ->
            assertDrawing(id, 0.41 * figures.exercises.getValue(id).duration, ops, full = false)
        }
    }

    @Test
    fun contoursOfSelectedExercises() {
        golden.getValue("contours").jsonObject.forEach { (id, samples) ->
            samples.jsonArray.map { it.jsonObject }.forEach {
                assertDrawing(id, it.getValue("time").number(), it.getValue("ops"), full = true)
            }
        }
    }
}
