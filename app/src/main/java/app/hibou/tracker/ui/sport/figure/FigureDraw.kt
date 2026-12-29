package app.hibou.tracker.ui.sport.figure

import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Colours as ARGB. */
data class FigurePalette(
    /** The background, also the gap between parts of the body. */
    val card: Int,
    val sil: Int,
    val zone0: Int,
    val primary: Int,
    val secondary: Int,
    val minor: Int,
    val gear: Int,
    val gear2: Int,
    val steel: Int,
    val floor: Int,
) {
    fun level(level: Involvement) = when (level) {
        Involvement.PRIMARY -> primary
        Involvement.SECONDARY -> secondary
        Involvement.MINOR -> minor
    }

    fun named(name: String) = when (name) {
        "gear" -> gear
        "gear2" -> gear2
        "steel" -> steel
        else -> error(name)
    }
}

/** What the figure is drawn with, in the units of the figure. Strokes of shapes have round joins. */
interface Pen {
    fun fill(shape: Outline, color: Int)
    fun stroke(shape: Outline, color: Int, width: Double)
    fun line(a: V, b: V, width: Double, color: Int, round: Boolean = true)
    fun disc(center: V, radius: Double, color: Int)
    fun ring(center: V, radius: Double, width: Double, color: Int)
    fun oval(center: V, radiusX: Double, radiusY: Double, color: Int)

    /** Draws what [paint] draws turned by [degrees] around [pivot]. */
    fun turned(degrees: Double, pivot: V, paint: () -> Unit)

    /** Draws only the part of what [paint] draws that lies inside the rectangle. */
    fun clipped(left: Double, top: Double, width: Double, height: Double, paint: () -> Unit)
}

/** Mixes in sRGB, as the prototype does. */
internal fun blend(a: Int, b: Int, t: Double): Int {
    fun channel(shift: Int) = lerp(((a shr shift) and 0xFF).toDouble(), ((b shr shift) and 0xFF).toDouble(), t).roundToInt()
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

/** The weakest shade, so that primary and secondary stay apart even at rest. */
private const val SHADE_MIN = 0.25

/** The parsed rigid parts of the body. */
internal class Parts(figures: Figures) {
    private val rigid = figures.rigid
    val head = svgPath(rigid.head)
    val foot = svgPath(rigid.foot)
    val footPoint = svgPath(rigid.footPoint)
    val toes = svgPath(rigid.toes)
    val fist = svgPath(rigid.fist)
    val palm = svgPath(rigid.palm)
    val glute = svgPath(rigid.glute)
    val gluteZone = svgPath(rigid.gluteZone)
    val backSil = svgPath(figures.back.sil)
    val backHead = svgPath(figures.back.head)
    val flank = svgPath(figures.back.flank)
    val back = figures.back.zones.map { it.zone to svgPath(it.path) }
    val front = figures.front.map { it.zone to svgPath(it.path) }
}

/** Draws an exercise in one pose, from the side, from behind, from the front or from above. */
class FigureDrawer(private val figures: Figures) {
    private val parts = Parts(figures)

    fun draw(
        pen: Pen,
        ex: FigureExercise,
        zones: Map<MuscleZone, Involvement>,
        q: Pose,
        colors: FigurePalette,
        activation: Map<MuscleZone, Double>,
    ) {
        val scene = Scene(figures, parts, pen, ex, zones, q, colors, activation)
        if (ex.floor) {
            pen.line(V(ex.box[0] - 60, 1.5), V(ex.box[0] + ex.box[2] + 60, 1.5), 3.0, colors.floor, round = false)
        }
        scene.gear()
        if (ex.view == null) scene.side() else scene.back()
    }
}

/** One frame being drawn: the joints and the parts every view shares. */
internal class Scene(
    val figures: Figures,
    val parts: Parts,
    val pen: Pen,
    val ex: FigureExercise,
    val zones: Map<MuscleZone, Involvement>,
    val q: Pose,
    val colors: FigurePalette,
    val activation: Map<MuscleZone, Double>,
) {
    val bone = figures.bone
    val skin = figures.skin
    val j = solve(bone, ex, q)
    val top = ex.view == "top"
    val front = ex.view == "front"
    val back = front || top || ex.view == "back"
    private val yaw = ex.yaw * RAD

    /** Below 1 while the side that works less is drawn. */
    var dim = 1.0

    fun pr(p: V) = when {
        top -> V(p.z, -p.x)
        back -> V(p.z, -p.y)
        else -> V(p.x * cos(yaw) + p.z * sin(yaw), -p.y)
    }

    fun tone(zone: MuscleZone, far: Boolean): Int {
        val level = zones[zone]
        val color = if (level == null) {
            colors.zone0
        } else {
            blend(colors.zone0, colors.level(level), lerp(SHADE_MIN, 1.0, activation.getValue(zone)) * dim)
        }
        return if (far) blend(color, colors.card, 0.45) else color
    }
    fun sil(far: Boolean) = if (far) blend(colors.sil, colors.card, 0.45) else colors.sil
    fun gap(shape: Outline) = pen.stroke(shape, colors.card, 3.0)
    fun muscle(shape: Outline, zone: MuscleZone, far: Boolean = false) {
        pen.fill(shape, tone(zone, far))
        pen.stroke(shape, sil(far), 1.6)
    }
    fun degrees(a: V, b: V) = atan2(b.y - a.y, b.x - a.x) / RAD

    fun arm(z: Int, far: Boolean, cut: Boolean = false) {
        dim = if (ex.weakSide == z) 0.25 else 1.0
        val s = j.side(z)
        val a = pr(s.sh)
        val b = pr(s.elbow)
        val c = pr(s.wrist)
        val h = pr(s.hand)
        val d = degrees(b, c) - s.turn
        val hand = if (s.flat) {
            warp(parts.palm, place(c, if (ex.view == "top") -90.0 else 0.0))
        } else {
            warp(parts.fist, place(h, d))
        }
        val outlines = when {
            front || ex.face == "front" -> figures.zones.armFront
            back -> figures.zones.armBack
            else -> figures.zones.armSide
        }
        val muscles = outlines.map { ZoneShape(it.zone, ex.shapes[it.zone] ?: it.keys) }
        val flip = if (back) z > 0 else true
        if (ex.longHand != null) pen.line(c, h, 13.0, sil(far)) // the visible hand of wrist curls
        if (ex.foldArms == null) {
            val at = chain(a, b, c, bone.upper, bone.fore, flip)
            val path = tubePath(at, skin.arm)
            if (cut) {
                gap(path)
                gap(hand)
            }
            pen.fill(path, sil(far))
            pen.fill(hand, sil(far))
            muscles.forEach { muscle(zonePath(at, skin.arm, it.keys), it.zone, far) }
            return
        }
        // A sharply bent arm: the forearm is its own part over the upper arm.
        fun part(p: V, end: V, length: Double, i: Int) {
            val at = chain(p, p + (end - p) * 0.5, end, length / 2, length / 2, true)
            fun remap(keys: List<List<Double>>) = keys.map { (x, u, v) -> listOf((x - i) * 2, u, v) }
            val outline = if (i == 1) {
                listOf(listOf(-0.22, 0.0, 0.0), listOf(-0.2, 4.0, 4.0), listOf(-0.12, 7.0, 7.0)) +
                    remap(skin.arm.filter { it[0] > 1 })
            } else {
                remap(skin.arm.filter { it[0] < 1 }) + listOf(
                    listOf(2.0, 8.5, 8.5), listOf(2.16, 6.5, 6.5), listOf(2.24, 3.5, 3.5), listOf(2.26, 0.0, 0.0),
                )
            }
            val path = tubePath(at, outline)
            if (cut) {
                gap(path)
                if (i == 1) {
                    gap(hand)
                    pen.disc(p, 8.5, sil(far))
                }
            }
            pen.fill(path, sil(far))
            if (i == 1) pen.fill(hand, sil(far))
            muscles.filter { (it.keys[0][0] >= 1) == (i == 1) }
                .forEach { muscle(zonePath(at, outline, remap(it.keys)), it.zone, far) }
        }
        if (ex.foldArms == "upperOnTop") { // so the biceps does not hide behind the forearm
            part(b, c, bone.fore, 1)
            part(a, b, bone.upper, 0)
        } else {
            part(a, b, bone.upper, 0)
            part(b, c, bone.fore, 1)
        }
    }

    fun ring(o: V) = pen.ring(o, 12.0, 5.0, colors.steel)

    fun cables() {
        for (cable in ex.cables) {
            val a = pr(V(cable.x, cable.y, cable.z))
            val h = pr(j.side(cable.hand ?: if (cable.z > 0) 1 else -1).hand)
            pen.line(a, h, 3.5, colors.steel)
            pen.disc(a, 9.0, colors.gear2)
            if (ex.rings && !back && cable.z < 0) ring(h)
        }
    }

    fun prop(prop: Prop, round: Boolean) {
        val (x1, y1, x2, y2) = prop.at
        pen.line(V(x1, -y1), V(x2, -y2), prop.width, colors.named(prop.color), round)
    }

    // A point on the near side; front and rear are a roller before or behind the shin.
    private fun joint(name: String): V {
        val s = j.near
        if (name == "front" || name == "rear") {
            val k = pr(s.knee)
            val a = pr(s.ankle)
            val u = (a - k).unit()
            val m = if (name == "front") 1 else -1
            return V(a.x - u.x * 14 + u.y * 23 * m, a.y - u.y * 14 - u.x * 23 * m)
        }
        return pr(
            when (name) {
                "neck" -> j.n
                "hip" -> j.p
                "knee" -> s.knee
                "ankle" -> s.ankle
                else -> error(name)
            },
        )
    }

    private fun shifted(name: String, dx: Double, dy: Double) = joint(name).let { V(it.x + dx, it.y - dy) }

    /** What stands behind the body. */
    fun gear() {
        ex.props.forEach { prop(it, round = it.width <= 24) } // thick ones (a box) have straight edges
        if (!ex.tubeLegs) cables()
        ex.cable?.let { (x, y) ->
            val h = pr(if (ex.cableTo == "ankle") j.near.ankle else j.near.hand)
            pen.line(V(x, -y), h, 3.5, colors.steel)
            pen.disc(V(x, -y), 9.0, colors.gear2)
        }

        ex.backPad?.let { (offset, from, to) ->
            val u = V(sin(j.a * RAD), -cos(j.a * RAD))
            val f = V(cos(j.a * RAD), sin(j.a * RAD))
            val o = pr(j.p)
            fun at(k: Double) = V(o.x + u.x * k - f.x * offset, o.y + u.y * k - f.y * offset)
            pen.line(at(from), at(to), 16.0, colors.gear2)
        }
        for (rod in ex.rods) {
            val from = V(rod.x, -rod.y)
            val width = rod.width ?: 9.0
            pen.line(from, shifted(rod.joint, rod.dx, rod.dy), width, colors.gear)
            pen.disc(from, width * 0.8, colors.gear2)
        }
        if (ex.footPlate) {
            val d = j.near.foot * RAD
            val o = pr(j.near.ankle)
            fun at(k: Double) = V(o.x - sin(d) * 27 + cos(d) * k, o.y + cos(d) * 27 + sin(d) * k)
            pen.line(at(-38.0), at(58.0), 14.0, colors.gear2)
        }
        if (ex.sled) {
            val b = place(pr(j.near.ankle), j.near.foot)(27.0, 11.5)
            val u = (b - pr(j.near.hp)).unit()
            fun at(k: Double) = V(b.x + u.x * 14 - u.y * k, b.y + u.y * 14 + u.x * k)
            pen.line(at(-52.0), at(36.0), 14.0, colors.gear2)
        }
    }

    fun leg(z: Int, far: Boolean, cut: Boolean = false) {
        val s = j.side(z)
        val h = pr(s.hp)
        val k = pr(s.knee)
        val a = pr(s.ankle)
        val foot = warp(morph(parts.foot, parts.footPoint, s.point), place(a, s.foot))
        val pivot = place(a, s.foot)(27.0, 11.5)
        val turned = place(pivot, s.foot + (s.toe ?: ex.toe ?: 0.0))
        val toes = warp(parts.toes) { x, y -> turned(x - 27, y - 11.5) }
        if (s.point < 0.3) {
            pen.fill(toes, sil(far))
            pen.disc(pivot, 6.5, sil(far))
        }
        pen.fill(foot, sil(far))
        val thigh = degrees(h, k) - 90
        val glute = place(h, j.a + (((thigh - j.a + 540) % 360) - 180).coerceIn(-150.0, 30.0) * 0.5)
        if (!far) pen.fill(warp(parts.glute, glute), sil(far))
        val at = chain(h, k, a, bone.thigh, bone.shin, true)
        val path = tubePath(at, skin.leg)
        if (cut) gap(path)
        pen.fill(path, sil(far))
        if (!(far && ex.restFar)) {
            figures.zones.leg.forEach { muscle(zonePath(at, skin.leg, it.keys), it.zone, far) }
        }
        if (!far) {
            pen.fill(warp(parts.glute, glute), sil(far))
            muscle(warp(parts.gluteZone, glute), MuscleZone.GLUTES, far)
        }
    }

    fun plate(z: Int) {
        val o = pr(j.bar!! + V(0.0, 0.0, z * 96.0))
        val r = ex.plate ?: 50.0
        pen.disc(o, r, colors.gear)
        pen.disc(o, r * 0.82, colors.card)
        pen.disc(o, r * 0.79, colors.gear)
        pen.disc(o, r * 0.28, colors.gear2)
    }

    fun dumbbell(z: Int) {
        val s = j.side(z)
        val h = pr(s.hand)
        val color = if (z < 0) colors.gear else colors.gear2
        if (ex.gear == "dumbbell") {
            pen.disc(h, 21.0, colors.card)
            pen.disc(h, 19.0, color)
            pen.disc(h, 6.0, colors.steel)
            return
        }
        val hanging = ex.gear == "hanging"
        val d = (h - pr(s.elbow)).unit()
        val n = if (hanging) V(0.0, 1.0) else V(-d.y, d.x)
        fun at(k: Double) = h + n * k
        // A neutral dumbbell: its axis lies across the forearm.
        val from = if (hanging) -8.0 else -27.0
        val to = if (hanging) 40.0 else 27.0
        val size = if (hanging) 8.0 else 13.0
        val width = if (hanging) 30.0 else 28.0
        pen.line(at(from), at(to), 6.0, colors.steel)
        for (k in listOf(from, to - size)) pen.line(at(k), at(k + size), width, color, round = false)
    }

    // "hanging" is one dumbbell held by both hands.
    fun weight(z: Int) {
        if (ex.single && z < 0) return
        if (ex.gear == "dumbbell" || ex.gear == "hammer" || (ex.gear == "hanging" && z > 0)) dumbbell(z)
    }

    fun side() {
        if (ex.gear == "barbell") {
            plate(-1)
            pen.line(pr(j.bar!! + V(0.0, 0.0, -96.0)), pr(j.bar + V(0.0, 0.0, 96.0)), 7.0, colors.steel)
        }
        if (ex.gear == "post") {
            val o = pr(j.bar!!)
            pen.line(o, V(o.x, o.y - 200), 9.0, colors.gear, round = false)
            if (ex.anchor == null) {
                val half = ex.gripZ!! + 14
                pen.line(pr(j.bar + V(0.0, 0.0, -half)), pr(j.bar + V(0.0, 0.0, half)), 8.0, colors.gear2)
            }
        }
        arm(-1, far = true)
        weight(-1)
        leg(-1, far = true)
        ex.bench?.let { (x0, x1, y) ->
            fun line(ax: Double, ay: Double, bx: Double, by: Double, width: Double, color: Int, round: Boolean = true) =
                pen.line(V(ax, ay), V(bx, by), width, color, round)
            line(x0 + 26, -y + 14, x0 + 26, -3.0, 9.0, colors.gear, round = false)
            line(x1 - 22, -y + 14, x1 - 22, -3.0, 9.0, colors.gear, round = false)
            line(x0 + 12, -4.0, x0 + 40, -4.0, 8.0, colors.gear)
            line(x1 - 36, -4.0, x1 - 8, -4.0, 8.0, colors.gear)
            line(x0 + 8, -y + 8, x1 - 8, -y + 8, 16.0, colors.gear2)
        }
        val trunk = chain(pr(j.p), pr(j.s), pr(j.n), bone.pelvis, bone.chest, false, 28.0)
        pen.fill(warp(parts.head, place(pr(j.n), j.neck)), colors.sil)
        pen.fill(tubePath(trunk, skin.torso), colors.sil)
        figures.zones.torso.forEach { muscle(zonePath(trunk, skin.torso, it.keys), it.zone) }
        leg(1, far = false)
        ex.front.forEach { prop(it, round = true) } // before the trunk, under the arm
        arm(1, far = false, cut = true)
        weight(1)
        dim = 1.0
        if (ex.cableFront) {
            val h = pr(j.near.hand)
            val (x, y) = ex.cable!!
            pen.line(V(x, -y), h, 3.5, colors.steel)
            ring(h)
        }
        for (kit in ex.kit) {
            val o = shifted(kit.joint, kit.dx, kit.dy)
            pen.disc(o, kit.radius + 2, colors.card)
            pen.disc(o, kit.radius, colors.named(kit.color ?: "gear2"))
        }
        if (ex.gear == "kettlebell") {
            val h = pr(j.near.hand)
            val u = (h - pr(j.near.elbow)).unit()
            val o = h + u * 26.0
            pen.ring(h + u * 9.0, 11.0, 6.0, colors.steel)
            pen.disc(o, 22.0, colors.card)
            pen.disc(o, 20.0, colors.gear2)
        }
        if (ex.gear == "wheel") {
            val o = pr(j.near.hand)
            pen.disc(o, 23.0, colors.gear2)
            pen.disc(o, 15.0, colors.card)
            pen.disc(o, 13.0, colors.gear)
            pen.disc(o, 6.0, colors.steel)
        }
        if (ex.gear == "handle") {
            val o = pr(j.near.hand)
            pen.disc(o, 8.0, colors.card)
            pen.disc(o, 6.5, colors.steel)
        }
        if (ex.gear == "barbell" || ex.gear == "post") {
            val o = pr(j.bar!! + V(0.0, 0.0, if (ex.anchor == "grip") bone.shoulderZ else ex.gripZ!!))
            pen.disc(o, 6.5, colors.card)
            pen.disc(o, 5.0, colors.steel)
        }
    }
}
