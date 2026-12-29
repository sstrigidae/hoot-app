package app.hibou.tracker.ui.sport.figure

import app.hibou.tracker.domain.sport.MuscleZone
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

// A port of the maths of the prototype's rig.js, checked against numbers that file itself computed.
// World: x forward, y up, z towards the viewer (the right side of the body). Angles are in degrees.

internal const val RAD = PI / 180

/** A point or a direction; flat drawing leaves z at 0. */
data class V(val x: Double, val y: Double, val z: Double = 0.0) {
    operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Double) = V(x * k, y * k, z * k)
    fun dot(o: V) = x * o.x + y * o.y + z * o.z
    val length get() = sqrt(dot(this))
    fun unit(): V {
        val l = length
        return if (l == 0.0) this else times(1 / l)
    }
}

internal fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t

internal fun smooth(a: Double, b: Double, v: Double): Double {
    val t = ((v - a) / (b - a)).coerceIn(0.0, 1.0)
    return t * t * (3 - 2 * t)
}

/** A spring with no bounce: a quick start and a soft landing. */
private fun spring(t: Double) = 1 - (1 + 7 * t) * exp(-7 * t)

private fun ease(t: Double) = spring(t) / spring(1.0)

private class Bend(val mid: V, val end: V, val miss: Double)

/** An elbow or a knee: two joints are known, the third goes towards [pole]. */
private fun ik(a: V, target: V, l1: Double, l2: Double, pole: V): Bend {
    val v = target - a
    val d = v.length.coerceIn(1.0, (l1 + l2) * 0.9995)
    val n = v.unit()
    val x = (l1 * l1 - l2 * l2 + d * d) / (2 * d)
    val h = sqrt(max(0.0, l1 * l1 - x * x))
    val p = (pole - n * pole.dot(n)).unit()
    return Bend(a + n * x + p * h, a + n * d, v.length - d)
}

class Side(
    val sh: V,
    val elbow: V,
    val wrist: V,
    val hand: V,
    val hp: V,
    val knee: V,
    val ankle: V,
    val foot: Double,
    /** How far the foot points down, 0 to 1. */
    val point: Double,
    val flat: Boolean,
    val miss: Double,
    val turn: Double,
    val toe: Double?,
)

class Joints(
    val p: V,
    val s: V,
    val n: V,
    val a: Double,
    val neck: Double,
    val bar: V?,
    val near: Side,
    val far: Side,
) {
    /** [z] is 1 for the near side and -1 for the far one. */
    fun side(z: Int) = if (z > 0) near else far
}

private fun Pose.withFar(o: Pose) = copy(
    hip = o.hip ?: hip, scap = o.scap ?: scap, knee = o.knee ?: knee, elbow = o.elbow ?: elbow,
    arm = o.arm ?: arm, flex = o.flex ?: flex, point = o.point ?: point, fk = o.fk ?: fk,
    palm = o.palm ?: palm, dx = o.dx ?: dx, dz = o.dz ?: dz, gripZ = o.gripZ ?: gripZ, splay = o.splay ?: splay,
    ankle = o.ankle ?: ankle, stance = o.stance ?: stance, foot = o.foot ?: foot, toe = o.toe ?: toe,
    wrist = o.wrist ?: wrist, grip = o.grip ?: grip, open = o.open ?: open, tilt = o.tilt ?: tilt,
    lean = o.lean ?: lean, legs = o.legs ?: legs,
)

/** Turns a pose into joints in three dimensions. */
fun solve(bone: Bone, ex: FigureExercise, q: Pose): Joints {
    val p0 = q.hip?.let { V(it[0], it[1]) } ?: V(0.0, 0.0)
    var a = q.trunk
    if (ex.barX != null) { // the bar stays over the middle of the foot
        var lo = -10.0
        var hi = 80.0
        repeat(24) {
            a = (lo + hi) / 2
            if (p0.x + sin(a * RAD) * 139 - cos(a * RAD) * 22 < ex.barX) lo = a else hi = a
        }
    }
    val up = V(sin(a * RAD), cos(a * RAD))
    val fr = V(up.y, -up.x)
    val bend = q.spine
    val upC = V(sin((a + bend) * RAD), cos((a + bend) * RAD))
    val frC = V(upC.y, -upC.x)
    val su = q.scap?.get(0) ?: 0.0
    val sf = q.scap?.get(1) ?: 0.0
    val sz = q.scap?.get(2) ?: 0.0
    fun shoulderOffset(z: Int) = V(0.0, 0.0, z * (bone.shoulderZ + sz)) + up * bone.pelvis +
        (upC * (bone.chest - bone.shoulderDrop + su) + frC * sf)

    var p = p0
    ex.kneeAt?.let { p = V(it[0], it[1]) + up * bone.thigh } // the knee stays, hip and trunk fall together
    if (ex.anchor == "grip") {
        val l = bone.upper + bone.grip - 0.1
        val arm = q.arm!! * RAD
        p = V(ex.bar!![0] - sin(arm) * l, ex.bar[1] - cos(arm) * l) - shoulderOffset(0)
    }
    if (ex.anchor == "toe") p = V(ex.ankle!![0], ex.ankle[1]) + up * ((bone.thigh + bone.shin) * 0.998)
    q.shift?.let { p += V(0.0, 0.0, it) } // weight on the near arm

    val s = p + up * bone.pelvis
    val n = s + upC * bone.chest
    val at = if (ex.barOnBack) listOf(-14.0, -22.0) else ex.barAt // held at the trunk: [along, forward] from the neck
    var bar = when {
        at != null -> n + upC * at[0] + frC * at[1]
        q.grip != null -> V(q.grip[0], q.grip[1])
        ex.bar != null -> V(ex.bar[0], ex.bar[1])
        else -> null
    }

    fun side(z: Int): Side {
        val sh = p + shoulderOffset(z)
        val hp = p + V(0.0, 0.0, z * bone.hipZ)
        val pose = if (z < 0 && q.far != null) q.withFar(q.far) else q
        val flat = ex.palm != null
        val elbow: V
        val end: V
        var miss = 0.0
        val fk = pose.fk
        if (fk != null) { // upper arm and forearm by given angles
            val out = fk[2]
            val out2 = fk.getOrElse(3) { out }
            fun direction(d: Double, o: Double) = V(
                sin(d * RAD) * cos(o * RAD),
                -cos(d * RAD) * cos(o * RAD),
                z * sin(o * RAD),
            )
            elbow = sh + direction(fk[0], out) * bone.upper
            end = elbow + direction(fk[1], out2) * bone.grip
        } else {
            val palm = pose.palm ?: ex.palm
            val gz = z * (if (ex.anchor == "grip") bone.shoulderZ + sz else pose.gripZ ?: ex.gripZ ?: Double.NaN) +
                (pose.dz ?: 0.0)
            val target = if (flat) V(palm!![0], palm[1], gz) else V(bar!!.x + z * (pose.dx ?: 0.0), bar!!.y, gz)
            val pole = pose.elbow!!
            val arm = ik(sh, target, bone.upper, if (flat) bone.fore else bone.grip, V(pole[0], pole[1], pole[2] * z))
            elbow = arm.mid
            end = arm.end
            miss = arm.miss
        }
        val wrist = if (flat) end else elbow + (end - elbow) * (bone.fore / bone.grip)

        val knee: V
        val ankle: V
        val foot: Double
        var legMiss = 0.0
        val flex = pose.flex
        if (flex != null) { // hip and knee by angles against the trunk
            val splay = (pose.splay ?: 0.0) * RAD
            fun direction(f: Double): V {
                val v = up * -cos(f * RAD) + fr * sin(f * RAD)
                return V(v.x * cos(splay), v.y * cos(splay), z * sin(splay))
            }
            knee = hp + direction(flex[0]) * bone.thigh
            ankle = knee + direction(flex[0] - flex[1]) * bone.shin
            val d = direction(flex[0] - flex[1] + 90 - (pose.point ?: 0.0))
            foot = atan2(-d.y, d.x) / RAD
        } else {
            val target = pose.ankle ?: ex.ankle!!
            val pole = pose.knee!!
            val leg = ik(
                hp, V(target[0], target[1], z * (pose.stance ?: ex.stance!!)),
                bone.thigh, bone.shin, V(pole[0], pole[1], pole[2] * z),
            )
            knee = leg.mid
            ankle = leg.end
            foot = pose.foot ?: ex.foot ?: 0.0
            legMiss = if (ex.view != null) 0.0 else leg.miss
        }

        var hand = end
        pose.wrist?.let { degrees ->
            val k = ex.longHand ?: 1.0
            val x = (hand.x - wrist.x) * k
            val y = (hand.y - wrist.y) * k
            val c = cos(degrees * RAD)
            val sn = sin(degrees * RAD)
            hand = V(wrist.x + x * c - y * sn, wrist.y + x * sn + y * c, hand.z)
        }
        return Side(
            sh, elbow, wrist, hand, hp, knee, ankle, foot,
            point = ((pose.point ?: 0.0) / 65).coerceIn(0.0, 1.0),
            flat = flat, miss = max(miss, legMiss), turn = pose.wrist ?: 0.0, toe = pose.toe,
        )
    }

    val near = side(1)
    val far = side(-1)
    if (q.fk != null) bar = V(near.hand.x, near.hand.y)
    return Joints(p, s, n, a, a + bend + q.neck, bar, near, far)
}

private fun mix(a: Double?, b: Double?, t: Double) = if (a == null || b == null) null else lerp(a, b, t)

private fun mix(a: List<Double>?, b: List<Double>?, t: Double) =
    if (a == null || b == null) null else List(a.size) { lerp(a[it], b[it], t) }

private fun mix(a: Pose, b: Pose, t: Double): Pose = Pose(
    hip = mix(a.hip, b.hip, t),
    trunk = lerp(a.trunk, b.trunk, t),
    spine = lerp(a.spine, b.spine, t),
    neck = lerp(a.neck, b.neck, t),
    scap = mix(a.scap, b.scap, t),
    knee = mix(a.knee, b.knee, t),
    elbow = mix(a.elbow, b.elbow, t),
    arm = mix(a.arm, b.arm, t),
    flex = mix(a.flex, b.flex, t),
    point = mix(a.point, b.point, t),
    fk = mix(a.fk, b.fk, t),
    shift = mix(a.shift, b.shift, t),
    far = if (a.far == null || b.far == null) null else mix(a.far, b.far, t),
    palm = mix(a.palm, b.palm, t),
    dx = mix(a.dx, b.dx, t),
    dz = mix(a.dz, b.dz, t),
    gripZ = mix(a.gripZ, b.gripZ, t),
    splay = mix(a.splay, b.splay, t),
    ankle = mix(a.ankle, b.ankle, t),
    stance = mix(a.stance, b.stance, t),
    foot = mix(a.foot, b.foot, t),
    toe = mix(a.toe, b.toe, t),
    wrist = mix(a.wrist, b.wrist, t),
    grip = mix(a.grip, b.grip, t),
    open = mix(a.open, b.open, t),
    tilt = mix(a.tilt, b.tilt, t),
    lean = mix(a.lean, b.lean, t),
    legs = mix(a.legs, b.legs, t),
)

val FigureExercise.duration get() = loop.sumOf { it.move + it.hold }

/** The pose at a moment: the way between two keys speeds up and slows down softly. */
fun poseAt(ex: FigureExercise, time: Double): Pose {
    var t = time % ex.duration
    for ((i, step) in ex.loop.withIndex()) {
        val previous = ex.poses.getValue(ex.loop[(i + ex.loop.size - 1) % ex.loop.size].pose)
        val current = ex.poses.getValue(step.pose)
        if (t < step.move) return mix(previous, current, ease(t / step.move))
        t -= step.move
        if (t < step.hold) {
            val sway = ex.sway
            if (sway == null || step.hold <= 1) return current
            val e = sin(t / step.hold * PI) * sin(t * 3.6)
            return current.copy(trunk = current.trunk + e * sway, arm = current.arm?.plus(e * sway * 0.5))
        }
        t -= step.hold
    }
    return ex.poses.getValue(ex.loop.last().pose)
}

/** The number of the phase plus the share of its time that has passed. */
fun positionAt(ex: FigureExercise, time: Double): Double {
    var t = time % ex.duration
    var i = 0
    fun part(index: Int) = ex.loop[index / 2].let { if (index % 2 == 0) it.move else it.hold }
    while (i < ex.loop.size * 2 - 1 && t >= part(i)) t -= part(i++)
    return i + (t / part(i)).coerceIn(0.0, 0.999)
}

/** How hard each muscle works, 0 to 1. Soft between the keys, the last one runs into the first. */
fun activationAt(ex: FigureExercise, position: Double): Map<MuscleZone, Double> {
    val size = ex.loop.size * 2.0
    return ex.activation.mapValues { (_, keys) ->
        val i = keys.indexOfFirst { it[0] > position }.let { if (it < 0) keys.size else it }
        val a = keys[(i + keys.size - 1) % keys.size]
        val b = keys[i % keys.size]
        val span = (b[0] - a[0] + size) % size
        lerp(a[1], b[1], smooth(0.0, 1.0, ((position - a[0] + size) % size) / if (span == 0.0) size else span))
    }
}
