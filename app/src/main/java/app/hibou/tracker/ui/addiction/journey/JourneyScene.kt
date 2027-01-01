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
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.hibou.tracker.domain.addiction.Journey
import app.hibou.tracker.domain.addiction.branchShape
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
)

/** The tree with the plant up to the level and the tag of the streak (design A8.2, A8.5). */
internal fun DrawScope.drawTree(
    tree: Journey,
    texts: SceneTexts,
    measurer: TextMeasurer,
    style: TextStyle,
    colors: ColorScheme,
    extra: ExtraColors,
) {
    val pad = topPad(tree)
    val level = levelY(tree.level, pad)
    val semiBold = style.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    // The middle or the left end of the text at x, its baseline at y, both in dp.
    fun text(text: TextLayoutResult, x: Float, y: Float, centred: Boolean) = drawText(
        text,
        topLeft = Offset(
            x * density - if (centred) text.size.width / 2f else 0f,
            y * density - text.firstBaseline,
        ),
    )

    inDp {
        drawTrunk(extra)
        drawVine(level, extra)
    }
    for (i in 1 until tree.marks.lastIndex) {
        val days = tree.marks[i]
        val y = levelY(i.toDouble() / tree.marks.lastIndex, pad)
        inDp {
            drawBranch(BRANCHES[branchShape(days)], y + 6, days <= (tree.reached ?: 0), colors.surfaceContainer, extra)
        }
        text(measurer.measure("$days", semiBold.copy(color = extra.onBark)), 12f, y + 10, centred = true)
    }
    inDp { drawCrown(extra) }

    // Lower under a record that peeks in.
    val top = if (tree.recordAbove == null) 24f else 36f
    val lines = listOfNotNull(
        measurer.measure(texts.top, semiBold.copy(color = colors.onSurface)),
        texts.record?.let { measurer.measure(it, style.copy(fontSize = 13.sp, color = colors.onSurfaceVariant)) },
    )
    lines.forEachIndexed { i, line -> text(line, TOP_LABEL_X, top + 16 * i, centred = false) }
    val first = lines.first()
    val last = lines.last()
    val label = Rect(
        left = TOP_LABEL_X,
        top = top - first.firstBaseline / density,
        right = TOP_LABEL_X + lines.maxOf { it.size.width } / density,
        bottom = top + 16 * lines.lastIndex + (last.size.height - last.firstBaseline) / density,
    )
    val tagY = tagY(level, label)

    inDp {
        drawRoundRect(colors.primary, Offset(130f, tagY - 12), Size(40f, 24f), CornerRadius(12f))
        drawLine(colors.primary, Offset(130f, tagY), Offset(122f, tagY), 2f, StrokeCap.Round)
    }
    val tag = measurer.measure(texts.tag, semiBold.copy(fontSize = 12.sp, color = colors.onPrimary))
    drawText(tag, topLeft = Offset(150 * density - tag.size.width / 2f, tagY * density - tag.size.height / 2f))
}

private fun DrawScope.inDp(draw: DrawScope.() -> Unit) = scale(density, pivot = Offset.Zero, block = draw)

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
    val bark = if (reached) extra.bark else mix(extra.bark, surface, 0.6f)
    val start = 24f
    val kink = Offset(start + branch.length * branch.kinkAt, y + 2 - branch.rise * branch.kinkAt + branch.bend)
    val tip = Offset(start + branch.length, y - branch.rise)
    drawLine(bark, Offset(start - 6, y + 3), kink, branch.width, StrokeCap.Round)
    drawLine(bark, kink, tip, branch.width - 2, StrokeCap.Round)
    var light = extra.clean
    var dark = mix(extra.clean, extra.bark, 0.35f)
    if (!reached) {
        light = mix(light, surface, 0.5f)
        dark = mix(dark, surface, 0.5f)
    }
    // The dark ones under the light ones.
    for (tuft in branch.tuft.sortedByDescending { it.dark }) {
        drawCircle(if (tuft.dark) dark else light, tuft.r, tip + Offset(tuft.dx, tuft.dy - 4))
    }
}

private fun DrawScope.drawCrown(extra: ExtraColors) {
    val dark = mix(extra.clean, extra.bark, 0.35f)
    drawCircle(dark, 20f, Offset(4f, 36f))
    drawCircle(extra.clean, 22f, Offset(8f, 26f))
    drawCircle(extra.clean, 18f, Offset(14f, 4f))
    drawCircle(extra.clean, 14f, Offset(34f, 22f))
    drawCircle(dark, 12f, Offset(28f, 40f))
    drawCircle(extra.clean, 11f, Offset(24f, 34f))
}
