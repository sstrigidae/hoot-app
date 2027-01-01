package app.hibou.tracker.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/** 1 while [source] is pressed, 0 at rest, a little below 0 as it springs back. */
@Composable
internal fun rememberPress(source: InteractionSource): State<Float> {
    val press = remember { Animatable(0f) }
    LaunchedEffect(source) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { press.follow(it) }
    }
    return press.asState()
}

private suspend fun Animatable<Float, AnimationVector1D>.follow(interaction: PressInteraction) {
    val down = spring<Float>(dampingRatio = 1f, stiffness = 1500f)
    if (interaction is PressInteraction.Press) {
        animateTo(1f, down)
    } else {
        // A quick tap is squeezed in full too, or it would not be seen.
        if (targetValue == 1f && value < 1f) animateTo(1f, down)
        animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 600f))
    }
}

/** The corner of a squished button on the way from [corner] to [pressedCorner]. */
internal fun squishCorner(corner: Dp, pressedCorner: Dp, press: Float): Dp = lerp(corner, pressedCorner, press.coerceIn(0f, 1f))

/**
 * Squeezed to [x] and [y] of the size while pressed. With a [corner], the corners also tighten to
 * [pressedCorner]; what is inside must then be drawn with [pressedCorner], and its [shadow] comes
 * from here. All of it is only drawn: nothing is recomposed and nothing around moves.
 */
internal fun Modifier.squish(
    press: State<Float>,
    x: Float,
    y: Float = x,
    corner: Dp = Dp.Unspecified,
    pressedCorner: Dp = corner,
    shadow: Dp = 0.dp,
) = graphicsLayer {
    scaleX = 1 - (1 - x) * press.value
    scaleY = 1 - (1 - y) * press.value
    if (corner != Dp.Unspecified) {
        shape = RoundedCornerShape(squishCorner(corner, pressedCorner, press.value))
        clip = true
        shadowElevation = shadow.toPx()
    }
}
