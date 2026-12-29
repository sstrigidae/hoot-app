package app.hibou.tracker.ui.sport.figure

import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A closed shape. [points] holds x and y in turn. Without [verbs] it is a polygon,
 * otherwise each verb (M, L, C, Z) takes its own points.
 */
class Outline(val points: DoubleArray, val verbs: CharArray? = null) {
    /** Replaces what [path] holds with this shape, [k] times as large. */
    fun addTo(path: Path, k: Float = 1f) {
        path.rewind()
        var i = 0
        fun x(at: Int = 0) = points[i + at].toFloat() * k
        fun y(at: Int = 0) = points[i + at + 1].toFloat() * k
        if (verbs == null) {
            path.moveTo(x(), y())
            for (next in 2 until points.size step 2) {
                i = next
                path.lineTo(x(), y())
            }
            path.close()
            return
        }
        for (verb in verbs) {
            when (verb) {
                'M' -> path.moveTo(x(), y())
                'L' -> path.lineTo(x(), y())
                'C' -> path.cubicTo(x(), y(), x(2), y(2), x(4), y(4))
                else -> path.close()
            }
            i += when (verb) {
                'C' -> 6
                'Z' -> 0
                else -> 2
            }
        }
    }
}

/** Catmull-Rom through the keys, read at [x]; [col] picks the value. */
internal fun curve(keys: List<List<Double>>, col: Int, x: Double): Double {
    var i = 0
    while (i < keys.size - 2 && x > keys[i + 1][0]) i++
    fun at(j: Int) = keys[j.coerceIn(0, keys.size - 1)]
    val a = at(i)
    val b = at(i + 1)
    val h = b[0] - a[0]
    val t = ((x - a[0]) / h).coerceIn(0.0, 1.0)
    fun slope(u: List<Double>, v: List<Double>) =
        if (v[0] == u[0]) 0.0 else (v[col] - u[col]) / (v[0] - u[0])
    val m0 = if (i == 0) slope(a, b) else slope(at(i - 1), b)
    val m1 = if (i + 2 > keys.size - 1) slope(a, b) else slope(a, at(i + 2))
    val t2 = t * t
    val t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * a[col] + (t3 - 2 * t2 + t) * h * m0 + (3 * t2 - 2 * t3) * b[col] + (t3 - t2) * h * m1
}

/** A point of a chain and the normal to it. */
internal class OnChain(val c: V, val n: V)

internal fun interface Chain {
    fun at(b: Double): OnChain
}

/** A chain of three points with a rounded bend: 0 is the first joint, 1 the second, 2 the third. */
internal fun chain(p0: V, p1: V, p2: V, l1: Double, l2: Double, flip: Boolean, round: Double = 20.0): Chain {
    val length0 = (p1 - p0).length
    val length1 = (p2 - p1).length
    val d0 = (p1 - p0).unit()
    val d1 = (p2 - p1).unit()
    val r = min(round, min(length0 * 0.45, length1 * 0.45))
    return Chain { b ->
        val c: V
        val t: V
        if (b < 0) {
            c = p0 + d0 * (b * l1)
            t = d0
        } else if (b > 2) {
            c = p2 + d1 * ((b - 2) * l2)
            t = d1
        } else {
            val second = b >= 1
            val s = (b - 1) * if (second) length1 else length0
            if (abs(s) < r) {
                val u = (s + r) / (2 * r)
                val from = p1 + d0 * -r
                val to = p1 + d1 * r
                c = from * ((1 - u) * (1 - u)) + p1 * (2 * u * (1 - u)) + to * (u * u)
                t = (d0 * (1 - u) + d1 * u).unit()
            } else {
                t = if (second) d1 else d0
                c = p1 + t * s
            }
        }
        OnChain(c, if (flip) V(t.y, -t.x) else V(-t.y, t.x))
    }
}

/** Puts point [i] of one edge and the same point of the other, which runs backwards. */
private fun DoubleArray.pair(i: Int, one: V, other: V) {
    this[2 * i] = one.x
    this[2 * i + 1] = one.y
    this[size - 2 * i - 2] = other.x
    this[size - 2 * i - 1] = other.y
}

/** The outline of a limb. */
internal fun tubePath(chain: Chain, skin: List<List<Double>>): Outline {
    val n = 80
    val points = DoubleArray(4 * (n + 1))
    val a = skin.first()[0]
    val b = skin.last()[0]
    for (i in 0..n) {
        val share = i.toDouble() / n
        val x = lerp(a, b, lerp(share, (1 - cos(PI * share)) / 2, 0.8))
        val q = chain.at(x)
        points.pair(i, q.c + q.n * max(0.0, curve(skin, 1, x)), q.c + q.n * -max(0.0, curve(skin, 2, x)))
    }
    return Outline(points)
}

/** The outline of a muscle on a limb; its ends are rounded. */
internal fun zonePath(chain: Chain, skin: List<List<Double>>, keys: List<List<Double>>): Outline {
    val n = 28
    val last = keys.size - 1
    val points = DoubleArray(4 * (n + 1))
    val a = keys[0][0]
    val b = keys[last][0]
    fun wide(e: List<Double>, m: List<Double>) = listOf(e[0], lerp(e[1], m[1], 0.85), lerp(e[2], m[2], 0.85))
    val rounded = keys.mapIndexed { i, key ->
        when (i) {
            0 -> wide(key, keys[1])
            last -> wide(key, keys[last - 1])
            else -> key
        }
    }
    for (i in 0..n) {
        val t = (1 - cos(PI * i / n)) / 2
        val x = lerp(a, b, t)
        val q = chain.at(x)
        fun width(u: Double) = if (u > 0) u * curve(skin, 1, x) else u * curve(skin, 2, x)
        val u0 = width(curve(rounded, 1, x))
        val u1 = width(curve(rounded, 2, x))
        val m = (u0 + u1) / 2
        val h = (u1 - u0) / 2 * sqrt(1 - abs(2 * t - 1).pow(3.5))
        points.pair(i, q.c + q.n * (m + h), q.c + q.n * (m - h))
    }
    return Outline(points)
}

private val COMMAND = Regex("([MLCZ])([^MLCZ]*)")
private val NUMBER = Regex("-?[\\d.]+")

/** An SVG path of absolute M, L, C and Z. */
internal fun svgPath(d: String): Outline {
    val verbs = StringBuilder()
    val points = mutableListOf<Double>()
    COMMAND.findAll(d).forEach { command ->
        verbs.append(command.groupValues[1])
        NUMBER.findAll(command.groupValues[2]).forEach { points += it.value.toDouble() }
    }
    return Outline(points.toDoubleArray(), verbs.toString().toCharArray())
}

/** The shape between two paths with the same commands. */
internal fun morph(a: Outline, b: Outline, t: Double) =
    Outline(DoubleArray(a.points.size) { lerp(a.points[it], b.points[it], t) }, a.verbs)

/** Moves every point of a path by [move]. */
internal fun warp(path: Outline, move: (Double, Double) -> V): Outline {
    val out = DoubleArray(path.points.size)
    for (i in out.indices step 2) {
        val v = move(path.points[i], path.points[i + 1])
        out[i] = v.x
        out[i + 1] = v.y
    }
    return Outline(out, path.verbs)
}

/** Turns by [degrees] and moves to [o]. */
internal fun place(o: V, degrees: Double, flipX: Double = 1.0): (Double, Double) -> V {
    val c = cos(degrees * RAD)
    val s = sin(degrees * RAD)
    return { x, y -> V(o.x + x * flipX * c - y * s, o.y + x * flipX * s + y * c) }
}
