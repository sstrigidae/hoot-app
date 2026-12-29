package app.hibou.tracker.ui.sport.figure

import kotlin.math.cos
import kotlin.math.sin

// The geometry of the close-up windows, a port of the prototype's anatomy.js. A window is 320 x 270.

/** One muscle of a window, already placed in it. [fibres] are the ends of its lines. */
class CloseShape(val muscle: String, val mirrored: Boolean, val outline: Outline, val fibres: List<Pair<V, V>>)

class CloseDrawing(val skin: List<Outline>, val muscles: List<CloseShape>)

/** A label: its words one under another at [textX], and the line to the muscle at [point]. */
class Callout(
    val muscle: String,
    val words: List<String>,
    val side: Int,
    val textX: Double,
    val top: Double,
    val lineX: Double,
    val point: V,
)

/** A point of the drawing as a point of the window. */
internal fun toWindow(window: MuscleWindow, x: Double, y: Double): V {
    val c = cos(window.rot * RAD)
    val s = sin(window.rot * RAD)
    val dx = x - window.c[0]
    val dy = y - window.c[1]
    return V(160 + window.s[0] * (dx * c - dy * s), 135 + window.s[1] * (dx * s + dy * c))
}

private val ARM_MUSCLES = Regex("DELT|REAR|^TRICEPS|^BIC|BRACHI|FLEXORS|EXTENSORS")

fun closeDrawing(anatomy: Anatomy, name: String): CloseDrawing {
    val window = anatomy.views.getValue(name)
    val solo = name == "arm" || name == "tri" // one arm only, without the trunk
    val half = when {
        window.side.startsWith("legs") -> anatomy.legs
        solo -> anatomy.armSkin
        else -> anatomy.half
    }
    fun placed(outline: Outline, mirrored: Boolean) =
        warp(outline) { x, y -> toWindow(window, if (mirrored) 240 - x else x, y) }

    val skin = svgPath(half)
    val muscles = anatomy.muscles.getValue(window.side)
        .filter { !solo || ARM_MUSCLES.containsMatchIn(it.muscle) }
        .flatMap { muscle ->
            val outline = svgPath(muscle.path)
            val f = muscle.fibres
            val sides = (if (solo) listOf(-1) else listOf(-1, 1)).filter { muscle.side == 0 || muscle.side == it }
            sides.map { side ->
                val mirrored = side > 0
                fun point(x: Double, y: Double) = toWindow(window, if (mirrored) 240 - x else x, y)
                val fibres = (1..5).map {
                    val t = it / 6.0
                    point(lerp(f[0], f[2], t), lerp(f[1], f[3], t)) to point(lerp(f[4], f[6], t), lerp(f[5], f[7], t))
                }
                CloseShape(muscle.muscle, mirrored, placed(outline, mirrored), fibres)
            }
        }
    return CloseDrawing(listOfNotNull(placed(skin, false), if (solo) null else placed(skin, true)), muscles)
}

private val WORDS = Regex(" |(?<=-)")

/** The labels of the [picked] muscle, or of the four that matter most in this window. */
fun callouts(window: MuscleWindow, weights: Map<String, Double>, picked: String?, language: String): List<Callout> {
    val list = if (picked != null) {
        listOf(picked).filter { it in window.marks }
    } else {
        window.marks.keys.filter { it in weights }.sortedByDescending { weights.getValue(it) }.take(4)
    }
    return listOf(-1, 1).flatMap { side ->
        var free = 12.0
        list.filter { window.marks.getValue(it).side == side }
            .map { muscle -> muscle to window.marks.getValue(muscle).at.let { toWindow(window, it[0], it[1]) } }
            .sortedBy { it.second.y }
            .map { (muscle, point) ->
                val words = window.marks.getValue(muscle).label.get(language).split(WORDS)
                val top = maxOf(free, minOf(point.y - 8, 240.0))
                val textX = if (side < 0) 2.0 else 318.0
                free = top + 34
                val wide = words.maxOf { it.length } * 6.4
                Callout(muscle, words, side, textX, top, if (side < 0) textX + wide else textX - wide, point)
            }
    }
}

/** 0 works hard, 1 moderately, 2 lightly. */
fun tierOf(weight: Double) = if (weight >= 0.8) 0 else if (weight >= 0.6) 1 else 2
