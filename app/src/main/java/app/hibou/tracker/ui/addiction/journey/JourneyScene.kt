package app.hibou.tracker.ui.addiction.journey

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import app.hibou.tracker.domain.addiction.Journey
import app.hibou.tracker.domain.addiction.Planet
import app.hibou.tracker.domain.addiction.Scene
import app.hibou.tracker.domain.addiction.branchShape
import app.hibou.tracker.domain.addiction.planet
import app.hibou.tracker.ui.theme.ExtraColors

/** [a] with the share [t] of [b] in it. */
internal fun mix(a: Color, b: Color, t: Float): Color =
    Color(lerp(a.red, b.red, t), lerp(a.green, b.green, t), lerp(a.blue, b.blue, t))

/** What is written in a scene. */
internal class SceneTexts(
    /** The days of the top and what they are, if they are a record. */
    val top: String,
    val record: String?,
    /** The current streak. */
    val tag: String,
    /** A record of a later scene, null if there is none. */
    val recordAbove: String?,
)

private class Pens(
    val measurer: TextMeasurer,
    val style: TextStyle,
    val colors: ColorScheme,
    val extra: ExtraColors,
    /** Painted behind the words, so that no still star of space shows through them. */
    val backing: Color,
    val tagWidth: Float,
) {
    val semiBold = style.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
}

/**
 * The scene where the owl is, with the tag of the streak, at the bottom of the canvas, which may be higher than
 * the path. A later record peeks in at the top of the canvas (design A7.2, A8).
 */
internal fun DrawScope.drawJourney(
    journey: Journey,
    texts: SceneTexts,
    measurer: TextMeasurer,
    style: TextStyle,
    colors: ColorScheme,
    extra: ExtraColors,
    /** The centres and radii of the stars that flash over the scene. */
    stars: List<Pair<Offset, Float>> = emptyList(),
) {
    val backing = if (journey.scene == Scene.SPACE) colors.surfaceContainer else Color.Transparent
    val tagStyle = style.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onPrimary)
    val tag = measurer.measure(texts.tag, tagStyle)
    val width = tagWidth(tag.size.width / density)
    val left = PATH_WIDTH - width
    val pens = Pens(measurer, style, colors, extra, backing, tagWidth = width)
    // The room of the card over the path, in dp.
    val above = size.height / density - PATH_HEIGHT
    translate(top = above * density) {
        val level = levelY(journey.level, topPad(journey))
        val label = when (journey.scene) {
            Scene.TREE -> drawTree(journey, texts, pens)
            Scene.SKY -> drawSky(journey, texts, pens)
            Scene.SPACE -> drawSpace(journey, texts, pens, above)
        }
        val y = tagY(level, label, width)
        inDp {
            drawRoundRect(colors.primary, Offset(left, y - 12), Size(width, 24f), CornerRadius(12f))
            drawLine(colors.primary, Offset(left, y), Offset(left - 8, y), 2f, StrokeCap.Round)
        }
        drawText(tag, topLeft = Offset((left + width / 2) * density - tag.size.width / 2f, y * density - tag.size.height / 2f))
        inDp { for ((centre, r) in stars) drawSparkle(centre, r * 3, r * 0.7f, extra.fill) }
    }
    texts.recordAbove?.let { drawPeek(journey.scene, it, pens) }
}

/** The middle or the left end of the text at x, its first baseline at y, both in dp. Returns where it is. */
private fun DrawScope.write(
    text: TextLayoutResult,
    x: Float,
    y: Float,
    centred: Boolean = false,
    backing: Color = Color.Transparent,
): Rect {
    val left = if (centred) x - text.size.width / density / 2 else x
    val top = y - text.firstBaseline / density
    val topLeft = Offset(left * density, top * density)
    drawRect(backing, topLeft, text.size.toSize())
    drawText(text, topLeft = topLeft)
    return Rect(left, top, left + text.size.width / density, top + text.size.height / density)
}

/**
 * The days of the top and under them that they are a record, no wider than [maxWidth]. Words that wrap lift the
 * whole label by a line, to stay clear of the owl on the planet under it.
 */
private fun DrawScope.writeTop(texts: SceneTexts, x: Float, y: Float, pens: Pens, maxWidth: Float = PATH_WIDTH): Rect {
    val under = texts.record?.let {
        pens.measurer.measure(
            it,
            pens.style.copy(fontSize = 13.sp, color = pens.colors.onSurfaceVariant),
            constraints = Constraints(maxWidth = (maxWidth * density).toInt()),
        )
    }
    val first = if (under != null && under.lineCount > 1) y - 16 else y
    val days = write(pens.measurer.measure(texts.top, pens.semiBold), x, first, backing = pens.backing)
    if (under == null) return days
    val second = write(under, x, first + 16, backing = pens.backing)
    return Rect(x, days.top, maxOf(days.right, second.right), second.bottom)
}

/** The number of a mark by its platform, out of the way of the tag at [tagY], see [markX]. */
private fun DrawScope.writeMark(
    days: Long,
    x: Float,
    baseline: Float,
    tagY: Float,
    centre: Float,
    half: Float,
    pens: Pens,
) {
    val text = pens.measurer.measure("$days", pens.semiBold)
    val left = markX(x, text.size.width / density, baseline, tagY, PATH_WIDTH - pens.tagWidth - 8, centre, half)
    write(text, left, baseline, backing = pens.backing)
}

/** The trunk with the plant up to the level, branches and the crown (design A8.2). Returns the top label. */
private fun DrawScope.drawTree(tree: Journey, texts: SceneTexts, pens: Pens): Rect {
    val extra = pens.extra
    val pad = topPad(tree)
    inDp {
        drawTrunk(extra)
        drawVine(levelY(tree.level, pad), extra)
    }
    for (i in 1 until tree.marks.lastIndex) {
        val days = tree.marks[i]
        val y = levelY(i.toDouble() / tree.marks.lastIndex, pad)
        inDp {
            val reached = days <= (tree.reached ?: 0)
            drawBranch(BRANCHES[branchShape(days)], y + 6, reached, pens.colors.surfaceContainer, extra)
        }
        write(pens.measurer.measure("$days", pens.semiBold.copy(color = extra.onBark)), 12f, y + 10, centred = true)
    }
    inDp { drawCrown(extra) }
    // Lower under a record that peeks in.
    return writeTop(texts, TOP_LABEL_X, if (tree.recordAbove == null) 24f else 36f, pens)
}

/** The top of the tree in a low cloud, the clouds of the marks and a dotted flight path (design A8.3). */
private fun DrawScope.drawSky(sky: Journey, texts: SceneTexts, pens: Pens): Rect {
    val extra = pens.extra
    val pad = topPad(sky)
    val level = levelY(sky.level, pad)
    inDp {
        // The same tree, smaller: its crown on a piece of the trunk, behind the cloud.
        drawRect(extra.bark, Offset(0f, 232f), Size(19f, PATH_HEIGHT - 232))
        translate(top = SKY_CROWN_TOP) { scale(SKY_CROWN_SCALE, pivot = Offset.Zero) { drawCrown(extra) } }
        drawCloud(50f, 264f, 70f, pens, reached = true)
        var y = PATH_HEIGHT - 30
        while (y > level + 6) {
            drawCircle(extra.fill, 2.2f, Offset(14f, y))
            // The dot is as light as the leaves, so a ring sets it off from them.
            if (overSkyCrown(14f, y, 2.2f)) {
                drawCircle(pens.colors.surfaceContainer, 3.2f, Offset(14f, y), style = Stroke(2f))
            }
            y -= 11
        }
        drawCircle(extra.fill, 5f, Offset(14f, level))
        drawCircle(pens.colors.surfaceContainer, 5f, Offset(14f, level), style = Stroke(2f))
    }
    var label = Rect.Zero
    // From the top, as the label there can move the tag, which the numbers keep clear of.
    for (i in sky.marks.lastIndex downTo 1) {
        val days = sky.marks[i]
        val y = levelY(i.toDouble() / sky.marks.lastIndex, pad)
        val top = i == sky.marks.lastIndex
        val x = cloudX(days)
        val width = if (top) 76f else 58f
        inDp { drawCloud(x, y, width, pens, reached = top || days <= (sky.reached ?: 0)) }
        val right = x + width / 2 + 6
        if (!top || sky.recordAbove != null) {
            writeMark(days, right, y + 8, tagY(level, label, pens.tagWidth), x, width / 2, pens)
        } else if (days <= (sky.reached ?: 0)) {
            // The owl is on the top cloud, so the label is next to it.
            label = writeTop(texts, right, y + 8, pens, maxWidth = PATH_WIDTH - right)
        } else {
            // One line, as two do not fit above the cloud.
            label = write(pens.measurer.measure(texts.top, pens.semiBold), x - width / 2 + 2, 15f)
            texts.record?.let {
                val style = pens.style.copy(fontSize = 13.sp, color = pens.colors.onSurfaceVariant)
                val record = write(pens.measurer.measure(it, style), label.right + 4, 15f)
                label = Rect(label.left, label.top, record.right, label.bottom)
            }
        }
    }
    return label
}

/** Stars, the base, the planets of the years and a constellation up to the level (design A8.4). */
private fun DrawScope.drawSpace(space: Journey, texts: SceneTexts, pens: Pens, above: Float): Rect {
    val extra = pens.extra
    val colors = pens.colors
    val pad = topPad(space)
    val level = levelY(space.level, pad)
    inDp {
        for ((x, y, r) in STARS) {
            drawSparkle(Offset(x, y), r * 3, r * 0.7f, colors.onSurfaceVariant.copy(alpha = 0.55f))
        }
        val base = space.marks[0]
        if (base <= 180) {
            drawCloud(50f, 264f, 70f, pens, reached = true)
        } else {
            drawPlanet(planet(base), Offset(50f, 292f), 30f, 0f, colors.surfaceContainer, extra)
        }

        val dots = generateSequence(PATH_HEIGHT - 34) { it - 16 }.takeWhile { it > 30 - above }.toList()
        dots.lastOrNull { it >= level }?.let { highest ->
            drawLine(extra.fill.copy(alpha = 0.7f), Offset(14f, dots.first()), Offset(14f, highest), 1.5f)
            drawLine(extra.fill.copy(alpha = 0.7f), Offset(14f, highest), Offset(14f, level), 1.5f)
        }
        for (y in dots) {
            if (y >= level) {
                drawCircle(extra.fill, 2.4f, Offset(14f, y))
            } else {
                drawCircle(colors.onSurfaceVariant.copy(alpha = 0.5f), 1.6f, Offset(14f, y))
            }
        }
        drawSparkle(Offset(14f, level), 7f, 2f, extra.fill)
    }
    var label = Rect.Zero
    // From the top, as in the sky.
    for (i in space.marks.lastIndex downTo 1) {
        val days = space.marks[i]
        val y = levelY(i.toDouble() / space.marks.lastIndex, pad)
        val top = i == space.marks.lastIndex
        val x = planetX(days)
        val r = if (top) 16f else 12f
        val muted = if (top || days <= (space.reached ?: 0)) 0f else 0.45f
        val kind = planet(days)
        inDp { drawPlanet(kind, Offset(x, y + r), r, muted, colors.surfaceContainer, extra) }
        if (top) {
            // Right of the ring, but leaving room for the words, which wrap if need be.
            val left = minOf(x + r * 1.7f + 6, PATH_WIDTH - 62)
            label = writeTop(texts, left, y + 8, pens, maxWidth = PATH_WIDTH - left)
        } else {
            writeMark(days, x + r + 10, y + 14, tagY(level, label, pens.tagWidth), x, planetHalf(kind, r), pens)
        }
    }
    return label
}

/** The record of a later scene: a cloud over the tree or a ringed planet over the sky (design A8.5). */
private fun DrawScope.drawPeek(scene: Scene, record: String, pens: Pens) {
    val tree = scene == Scene.TREE
    inDp {
        if (tree) {
            drawCloud(124f, 6f, 64f, pens, reached = true)
        } else {
            drawCircle(mix(pens.extra.clean, pens.extra.bark, 0.3f), 34f, Offset(128f, -10f))
            // Low enough to be seen.
            drawOval(pens.extra.sap, Offset(76f, 5f), Size(104f, 18f), style = Stroke(2.5f))
        }
    }
    val text = pens.measurer.measure(record, pens.semiBold)
    // Under the planet and its ring, which are too strong to write on.
    write(text, 166 - text.size.width / density, if (tree) 27f else 40f)
}

/** A cloud with its flat top at [y], muted until its mark is reached. */
private fun DrawScope.drawCloud(x: Float, y: Float, width: Float, pens: Pens, reached: Boolean) {
    val surface = pens.colors.surfaceContainer
    val dark = surface.luminance() < 0.5f
    var fill = mix(pens.extra.surface2, pens.colors.onSurface, if (dark) 0.14f else 0.05f)
    val edge = mix(pens.extra.surface2, pens.colors.onSurface, if (dark) 0.25f else 0.16f)
    if (!reached) fill = mix(fill, surface, 0.5f)
    val height = width * 0.34f
    val capsule = Offset(x - width / 2, y - 2)
    drawRoundRect(fill, capsule, Size(width, height), CornerRadius(height / 2))
    drawRoundRect(edge, capsule, Size(width, height), CornerRadius(height / 2), Stroke(1.5f))
    drawCircle(fill, height * 0.62f, Offset(x - width * 0.16f, y + 1))
    drawCircle(fill, height * 0.72f, Offset(x + width * 0.14f, y))
    // Hides the edge of the capsule inside the cloud.
    drawRoundRect(
        fill,
        Offset(x - width / 2 + 1.5f, y + height * 0.3f),
        Size(width - 3, height * 0.6f),
        CornerRadius(height * 0.3f),
    )
}

/** [muted] is the share of the [surface] mixed into a planet that is not reached yet. */
private fun DrawScope.drawPlanet(kind: Planet, centre: Offset, r: Float, muted: Float, surface: Color, extra: ExtraColors) {
    fun dim(color: Color) = mix(color, surface, muted)
    when (kind) {
        Planet.MOON -> {
            drawCircle(dim(mix(extra.sap, surface, 0.35f)), r, centre)
            val crater = dim(extra.sap).copy(alpha = 0.6f)
            drawCircle(crater, r * 0.22f, centre + Offset(-r * 0.35f, r * 0.2f))
            drawCircle(crater, r * 0.14f, centre + Offset(r * 0.3f, r * 0.4f))
        }

        Planet.RINGED -> {
            drawCircle(dim(extra.clean), r, centre)
            drawOval(
                dim(extra.sap),
                centre + Offset(-r * 1.7f, 2 - r * 0.42f),
                Size(r * 3.4f, r * 0.84f),
                style = Stroke(2.5f),
            )
        }

        Planet.CLAY -> {
            drawCircle(dim(extra.relapse), r, centre)
            val arc = Path().apply {
                moveTo(centre.x - r * 0.8f, centre.y + r * 0.25f)
                quadraticTo(centre.x, centre.y - r * 0.1f, centre.x + r * 0.85f, centre.y + r * 0.3f)
            }
            drawPath(arc, dim(extra.bark).copy(alpha = 0.5f), style = Stroke(2f))
        }

        Planet.OLIVE -> {
            drawCircle(dim(mix(extra.clean, extra.bark, 0.3f)), r, centre)
            drawCircle(dim(extra.clean), r * 0.25f, centre + Offset(r * 0.3f, -r * 0.3f))
        }
    }
}

/** A star with four rays up to [outer] and the corners between them at [inner] on both axes. */
private fun DrawScope.drawSparkle(centre: Offset, outer: Float, inner: Float, color: Color) {
    val path = Path().apply {
        moveTo(centre.x, centre.y - outer)
        lineTo(centre.x + inner, centre.y - inner)
        lineTo(centre.x + outer, centre.y)
        lineTo(centre.x + inner, centre.y + inner)
        lineTo(centre.x, centre.y + outer)
        lineTo(centre.x - inner, centre.y + inner)
        lineTo(centre.x - outer, centre.y)
        lineTo(centre.x - inner, centre.y - inner)
        close()
    }
    drawPath(path, color)
}

/** The still stars of space: x, y and radius. */
private val STARS = listOf(
    Triple(30f, 30f, 1.4f), Triple(120f, 60f, 1.1f), Triple(60f, 110f, 1.6f), Triple(140f, 150f, 1.2f),
    Triple(96f, 200f, 1.3f), Triple(40f, 240f, 1.1f), Triple(130f, 250f, 1.5f), Triple(80f, 20f, 1f),
)

private fun DrawScope.inDp(draw: DrawScope.() -> Unit) = scale(density, pivot = Offset.Zero, block = draw)

/** The trunk ends inside the crown, also when the card goes on above the path. */
private fun DrawScope.drawTrunk(extra: ExtraColors) {
    val trunk = Path().apply {
        moveTo(0f, PATH_HEIGHT)
        lineTo(32f, PATH_HEIGHT)
        cubicTo(28f, 171.6f, 24f, 85.8f, 22f, 0f)
        lineTo(0f, 0f)
        close()
    }
    drawPath(trunk, extra.bark)
    val ridge = extra.onBark.copy(alpha = 0.18f)
    for ((x, y, height) in listOf(Triple(7f, 60f, 14f), Triple(15f, 120f, 10f), Triple(6f, 176f, 16f), Triple(16f, 238f, 12f))) {
        val path = Path().apply {
            moveTo(x, y)
            relativeQuadraticTo(1.5f, height / 2, 0f, height)
        }
        drawPath(path, ridge, style = Stroke(1.6f, cap = StrokeCap.Round))
    }
}

/** A wave up the trunk to [level] with leaves on both sides and a knot at the end. */
private fun DrawScope.drawVine(level: Float, extra: ExtraColors) {
    val x = 25f
    val wave = Path().apply {
        moveTo(x, PATH_HEIGHT)
        var y = PATH_HEIGHT
        var side = 1
        while (y - 16 > level) {
            quadraticTo(x + side * 4, y - 8, x, y - 16)
            y -= 16
            side = -side
        }
        lineTo(x, level)
    }
    drawPath(wave, extra.vine, style = Stroke(2.5f, cap = StrokeCap.Round))
    var y = PATH_HEIGHT - 12
    var side = 1
    while (y > level + 8) {
        val centre = Offset(x + 2 + (side + 1) * 2.5f, y)
        rotate(-30f * side, centre) {
            drawOval(extra.vine, centre - Offset(4.5f, 2.6f), Size(9f, 5.2f))
        }
        y -= 22
        side = -side
    }
    drawCircle(extra.sap, 4.5f, Offset(x, level))
    drawCircle(extra.vine, 4.5f, Offset(x, level), style = Stroke(2f))
}

/** A branch from the trunk at height [y], muted until its mark is reached. */
private fun DrawScope.drawBranch(branch: Branch, y: Float, reached: Boolean, surface: Color, extra: ExtraColors) {
    // Less muted in the dark, where more of the surface would hide the branch.
    val darkTheme = surface.luminance() < 0.5f
    val bark = if (reached) extra.bark else mix(extra.bark, surface, if (darkTheme) 0.35f else 0.6f)
    val start = 24f
    val kink = Offset(start + branch.length * branch.kinkAt, y + 2 - branch.rise * branch.kinkAt + branch.bend)
    val tip = Offset(start + branch.length, y - branch.rise)
    drawLine(bark, Offset(start - 6, y + 3), kink, branch.width, StrokeCap.Round)
    drawLine(bark, kink, tip, branch.width - 2, StrokeCap.Round)
    var light = extra.clean
    var dark = mix(extra.clean, extra.bark, 0.35f)
    if (!reached) {
        val share = if (darkTheme) 0.3f else 0.5f
        light = mix(light, surface, share)
        dark = mix(dark, surface, share)
    }
    // The dark ones under the light ones.
    for (tuft in branch.tuft.sortedByDescending { it.dark }) {
        drawCircle(if (tuft.dark) dark else light, tuft.r, tip + Offset(tuft.dx, tuft.dy - 4))
    }
}

private fun DrawScope.drawCrown(extra: ExtraColors) {
    val dark = mix(extra.clean, extra.bark, 0.35f)
    for (tuft in CROWN) drawCircle(if (tuft.dark) dark else extra.clean, tuft.r, Offset(tuft.dx, tuft.dy))
}
