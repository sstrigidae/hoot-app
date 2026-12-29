package app.hibou.tracker.ui.sport.figure

import app.hibou.tracker.domain.sport.MuscleZone
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

// The views from behind, from the front and from above (head up): all three share one silhouette.

internal fun Scene.back() {
    val bar = ex.bar
    if (ex.endBar) {
        pen.disc(V(0.0, -bar!![1]), 7.0, colors.gear2) // the bar runs away from the viewer: its end shows
    } else if (bar != null) {
        pen.line(V(-150.0, -bar[1]), V(150.0, -bar[1]), 8.0, colors.gear2)
    }
    val o = pr(j.p)
    val px = o.x
    val py = o.y
    val su = q.scap?.get(0) ?: 0.0
    val sz = q.scap?.get(2) ?: 0.0
    // Bending forward makes the trunk look shorter from the front or from behind.
    val k = if (ex.foreshorten) max(0.3, cos(j.a * RAD)) else 1.0
    fun lift(y: Double) = if (y < 225) (y - 225) * k else y - 225

    /** Half of the body: [m] is 1 for the right half and -1 for its mirror image. */
    fun half(m: Int): (Double, Double) -> V = { x, y ->
        val w = smooth(12.0, 46.0, x - 100) * smooth(185.0, 100.0, y)
        val near = if (ex.legsTogether) min(x - 100, 10 * smooth(240.0, 390.0, y)) else 0.0
        V(px + m * (x - 100 - near + w * sz), py + lift(y) - w * su)
    }
    fun side(m: Int, paint: () -> Unit) {
        dim = if (ex.weakSide == m) 0.25 else 1.0
        paint()
        dim = 1.0
    }
    fun trunk() {
        for (m in listOf(1, -1)) pen.fill(warp(parts.backSil, half(m)), colors.sil)
        val muscles = if (front || ex.face == "front") parts.front else parts.back
        for (m in listOf(1, -1)) {
            side(m) {
                muscles.forEach { (zone, path) ->
                    val own = ex.paths[zone]?.let(::svgPath) ?: path
                    muscle(warp(own, half(m)), zone)
                }
            }
        }
        // The obliques, drawn only when the core works.
        if (!front && ex.face != "front" && MuscleZone.CORE in zones) {
            for (m in listOf(1, -1)) side(m) { muscle(warp(parts.flank, half(m)), MuscleZone.CORE) }
        }
    }
    fun band(from: Double, to: Double, paint: () -> Unit) = pen.clipped(px - 400, from, 800.0, to - from, paint)
    fun arms() {
        arm(-1, false)
        arm(1, false)
        weight(-1)
        weight(1)
    }
    fun upper() {
        if (!ex.armsBehind) arms()
        if (ex.pads) {
            for (z in listOf(-1, 1)) {
                val e = pr(j.side(z).elbow)
                pen.disc(e, 15.0, colors.card)
                pen.disc(e, 13.0, colors.gear2)
            }
        }
        if (ex.rings) for (z in listOf(-1, 1)) ring(pr(j.side(z).hand))
        if (ex.gear == "barbell") {
            val a = pr(j.far.hand)
            val b = pr(j.near.hand)
            pen.line(V(a.x - 62, b.y), V(b.x + 62, b.y), 7.0, colors.steel)
            for (x in listOf(a.x - 58, b.x + 58)) pen.line(V(x, b.y - 26), V(x, b.y + 26), 12.0, colors.gear2)
        }
        for (m in listOf(1, -1)) {
            val head = warp(parts.backHead) { x, y ->
                V(px + m * (x - 100.2), py + lift(y) + if (y - 225 < 0) (y - 62) * (1 - k) else 0.0)
            }
            pen.fill(head, colors.sil)
        }
    }
    fun hips(y: Double, radiusY: Double) = pen.oval(V(px, y), 30.0, radiusY, colors.sil)

    if (ex.armsBehind) arms() // the arms are on the far side of the trunk
    if (ex.tubeLegs) { // legs from the real joints: a wide stance, a squat, sitting
        for (z in listOf(-1, 1)) {
            val s = j.side(z)
            val hip = pr(s.hp)
            val knee = pr(s.knee)
            val ankle = pr(s.ankle)
            pen.fill(warp(parts.foot, place(ankle, 0.0, z.toDouble())), colors.sil)
            tube(hip, knee, ankle, bone.thigh, bone.shin, MuscleZone.QUADS, TUBE_QUADS)
        }
        hips(py - 6, 22.0)
        band(py - 420, py + 4) { trunk() }
        upper()
        if (ex.cables.isNotEmpty()) cables()
        return
    }
    if (ex.seatLegs) { // sitting, seen from behind: the thighs run away from the viewer and spread
        for (m in listOf(-1, 1)) {
            val knee = V(px + m * (24 + 68 * q.open!!), py + 2)
            val ankle = V(knee.x + m * 6, -18.0)
            tube(V(px + m * 17, py - 4), knee, ankle, 48.0, 92.0, MuscleZone.CALVES, TUBE_CALVES)
            pen.fill(warp(parts.foot, place(ankle, 0.0, m.toDouble())), colors.sil)
            val x = knee.x + m * 22
            pen.line(V(x, knee.y - 24), V(x, knee.y + 24), 14.0, colors.gear2)
            pen.line(V(x, knee.y + 24), V(px + m * 40, py + 44), 8.0, colors.gear)
        }
        band(py - 420, py + 22) { trunk() }
        upper()
        return
    }
    fun turn(degrees: Double?, pivot: V, paint: () -> Unit) = pen.turned(degrees ?: 0.0, pivot, paint)
    turn(q.tilt, ex.pivot?.let { V(it[0], it[1]) } ?: V(px, py)) {
        if (q.lean == null && q.legs == null) {
            trunk()
            upper()
        } else {
            val waist = V(px, if (ex.foreshorten) py - 2 else py - 22)
            if (q.legs != null) hips(py - 4, 24.0)
            val low = {
                turn(q.legs, waist) {
                    band(if (ex.foreshorten) waist.y else waist.y - 6, waist.y + 420) { trunk() }
                }
            }
            if (!ex.legsFront) low()
            turn(q.lean, waist) {
                val to = if (q.legs == null) 6 else if (ex.foreshorten) 4 else 34
                band(waist.y - 420, waist.y + to) { trunk() }
                upper()
            }
            if (ex.legsFront) low()
        }
    }
}

private val TUBE_QUADS = listOf(
    listOf(0.1, -0.5, 0.5), listOf(0.3, -0.7, 0.7), listOf(0.65, -0.7, 0.7), listOf(0.9, -0.45, 0.45),
)
private val TUBE_CALVES = listOf(
    listOf(1.12, -0.6, 0.6), listOf(1.28, -0.8, 0.8), listOf(1.45, -0.8, 0.8), listOf(1.6, -0.4, 0.4),
)

/** A whole leg with one muscle. */
private fun Scene.tube(a: V, b: V, c: V, l1: Double, l2: Double, zone: MuscleZone, keys: List<List<Double>>) {
    val at = chain(a, b, c, l1, l2, true)
    val path = tubePath(at, skin.leg)
    pen.fill(path, sil(false))
    muscle(zonePath(at, skin.leg, keys), zone)
}
