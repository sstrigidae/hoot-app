package app.hibou.tracker.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.hibou.tracker.ui.theme.LargeCardShape
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/** A +/− button: its written step and what it does. [onStep] is false at a limit. */
class Step(val label: String, val onStep: () -> Boolean)

// In dp: the number is the largest thing on the screen already, so the system font size must not clip it.
private val NUMBER_SIZE = 80.dp

// The same for every number, so a card keeps its height when the number shrinks to fit.
private val NUMBER_HEIGHT = 84.dp

private const val MAX_LENGTH = 7

// How far a changing number slides.
private val SLIDE = 40.dp

// The most a number dragged past its limit gives way.
private val STRETCH = 48.dp

/** A step that changed the number: what was there before, and whether it went up. */
private class NumberChange(val old: String, val up: Boolean)

// How far the finger travels for one step of a dragged number.
private val DRAG_STEP = 16.dp

/** Turns the travel of a finger into steps. */
internal class DragSteps(private val size: Float) {
    private var rest = 0f

    // The direction that is at its limit, so that dragging on does not buzz on and on.
    private var limit = 0f

    /** How far the finger has gone past a limit, with the sign of its direction. */
    var over = 0f
        private set

    /** Calls [step], with true for up, for each whole step in [distance]; it returns false at a limit. */
    fun move(distance: Float, step: (up: Boolean) -> Boolean) {
        rest += distance
        while (abs(rest) >= size) {
            val direction = sign(rest)
            rest -= direction * size
            if (direction != limit) limit = if (step(direction > 0)) 0f else direction
        }
        over = limit * (over * limit + distance * limit).coerceAtLeast(0f)
    }
}

/**
 * How far a number moves when the finger is [over] past a limit: less and less, never [most].
 * The sign follows the finger.
 */
internal fun rubberBand(over: Float, most: Float): Float =
    sign(over) * most * (1 - 1 / (1 + 0.55f * abs(over) / most))

/** A card with a large number that can be typed or dragged sideways, and buttons that change it. */
@Composable
fun NumberField(
    state: TextFieldState,
    unit: String,
    placeholder: String,
    decimal: Boolean,
    less: Step,
    more: Step,
    fineLess: Step?,
    fineMore: Step?,
    error: String?,
) {
    val colors = MaterialTheme.colorScheme
    // Only the buttons and dragging slide the number; typing just shows what is typed.
    var change by remember { mutableStateOf<NumberChange?>(null) }
    // Spoken by a screen reader after a step, not while typing.
    var stepped by remember { mutableStateOf<String?>(null) }
    fun Step.sliding(up: Boolean) = Step(label) {
        val old = state.text.toString()
        val moved = onStep()
        if (state.text.toString() != old) {
            change = NumberChange(old, up)
            stepped = state.text.toString()
        }
        moved
    }
    val down = less.sliding(up = false)
    val up = more.sliding(up = true)
    val fineDown = fineLess?.sliding(up = false)
    val fineUp = fineMore?.sliding(up = true)
    Surface(
        modifier = Modifier.fillMaxWidth().shelf(LargeCardShape),
        shape = LargeCardShape,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
    ) {
        Column(
            // The number's line is taller than the buttons, which makes up the rest of the top padding.
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BigStepButton(down, round = true)
                Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    NumberInput(state, unit, placeholder, decimal, fineDown ?: down, fineUp ?: up, change)
                }
                BigStepButton(up, round = false)
            }
            // The small buttons sit under the big ones.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (fineDown != null) SmallStepButton(fineDown)
                val spoken = stepped?.let { "$it $unit" }
                Text(
                    unit,
                    Modifier.weight(1f).semantics {
                        liveRegion = LiveRegionMode.Polite
                        if (spoken != null) contentDescription = spoken
                    },
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (fineUp != null) SmallStepButton(fineUp)
            }
            if (error != null) {
                Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The number shrinks to fit, so a long one is never cut or wrapped. Dragging it steps by [less] and [more]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumberInput(
    state: TextFieldState,
    unit: String,
    placeholder: String,
    decimal: Boolean,
    less: Step,
    more: Step,
    change: NumberChange?,
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    // Closing the keyboard keeps the focus, and the next tap would then not select the number.
    val keyboardShown = WindowInsets.isImeVisible
    LaunchedEffect(keyboardShown) {
        if (!keyboardShown) focusManager.clearFocus()
    }
    // Typing replaces the old number instead of adding to it.
    LaunchedEffect(focused) {
        if (focused) state.edit { selection = TextRange(0, length) }
    }
    val density = LocalDensity.current
    val numberSize = with(density) { NUMBER_SIZE.toSp() }
    val style = MaterialTheme.typography.displayLarge.copy(
        fontSize = numberSize,
        // Not following the font size: a number that shrank to fit stays in the middle. The cursor is as
        // high as the line, so the line is not much higher than a digit.
        lineHeight = with(density) { (NUMBER_SIZE * 0.8f).toSp() },
        // Digits of their own widths, so a "1" leaves no gap.
        fontFeatureSettings = "pnum",
        letterSpacing = (-0.04).em,
        fontWeight = FontWeight.SemiBold,
        color = colors.onSurface,
        textAlign = TextAlign.Center,
    )
    val measurer = rememberTextMeasurer()
    // A text field is as tall as its font, so the box is fixed and the field is centred over it.
    // Sideways, because the screen and the edit panel already take up and down.
    // While the number is being typed, a drag is left to the cursor.
    var over by remember { mutableFloatStateOf(0f) }
    val currentLess by rememberUpdatedState(less)
    val currentMore by rememberUpdatedState(more)
    val drag = Modifier.dragSteps(Orientation.Horizontal, DRAG_STEP, enabled = !focused, onOver = { over = it }) {
        // Swiping left counts up.
        { right -> (if (right) currentLess else currentMore).onStep() }
    }
    // Follows the finger at once, and springs back when it is lifted.
    val stretch by animateFloatAsState(
        rubberBand(over, with(density) { STRETCH.toPx() }),
        if (over == 0f) spring(dampingRatio = 0.8f, stiffness = 440f) else snap(),
        label = "stretch",
    )
    // Made anew for each change, so the new number is never drawn in place first.
    val arrival = remember(change) { Animatable(if (change == null) 1f else 0f) }
    LaunchedEffect(arrival) { arrival.animateTo(1f, spring(stiffness = 900f)) }
    // Like a wheel under the finger: going up, the old number leaves to the left and the new one
    // comes from the right.
    val slide = with(density) { SLIDE.toPx() } * if (change?.up == true) -1 else 1
    BoxWithConstraints(Modifier.fillMaxWidth().height(NUMBER_HEIGHT).then(drag), contentAlignment = Alignment.Center) {
        val shown = state.text.toString().ifEmpty { placeholder }
        // Fitted as if all digits were as wide, so the size does not change from one step to the next.
        val width = measurer.measure(shown, style.copy(fontFeatureSettings = "tnum"), softWrap = false).size.width
        // A few pixels are left for the cursor.
        val room = constraints.maxWidth * 0.96f
        val fitted = if (width > room) {
            style.copy(fontSize = with(density) { (NUMBER_SIZE * (room / width)).toSp() })
        } else {
            style
        }
        // The dash of a missing value is small and dim, so it does not read as a minus.
        val placeholderStyle = if (placeholder.any { it.isDigit() }) {
            fitted
        } else {
            fitted.copy(
                fontSize = fitted.fontSize / 2,
                fontWeight = FontWeight.Normal,
                color = colors.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
        // Recomposes when the slide ends, not at every frame of it.
        val sliding by remember(arrival) { derivedStateOf { arrival.value < 1f } }
        if (change != null && sliding) {
            Text(
                change.old,
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(unbounded = true)
                    .graphicsLayer {
                        translationX = slide * arrival.value
                        alpha = (1 - arrival.value).coerceIn(0f, 1f)
                    }
                    .clearAndSetSemantics {},
                style = fitted,
                maxLines = 1,
                softWrap = false,
            )
        }
        BasicTextField(
            state = state,
            inputTransformation = InputTransformation.maxLength(MAX_LENGTH),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(unbounded = true)
                .graphicsLayer {
                    translationX = stretch - slide * (1 - arrival.value)
                    alpha = (0.3f + 0.7f * arrival.value).coerceIn(0f, 1f)
                }
                .semantics { contentDescription = unit },
            textStyle = fitted,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = { focusManager.clearFocus() },
            interactionSource = source,
            cursorBrush = SolidColor(colors.primary),
            decorator = { field ->
                Box(contentAlignment = Alignment.Center) {
                    if (state.text.isEmpty()) Text(placeholder, Modifier.fillMaxWidth(), style = placeholderStyle)
                    field()
                }
            },
        )
    }
}

/**
 * Whether a finger that went [along] the axis of a drag and [across] it is dragging. Null until it is
 * out of the [slop], false for a movement across, which is left to others.
 */
internal fun dragsAlong(along: Float, across: Float, slop: Float): Boolean? = when {
    abs(across) > slop && abs(across) >= abs(along) -> false
    abs(along) > slop && abs(along) > abs(across) -> true
    else -> null
}

/**
 * Steps for each [size] of a drag along [orientation]. [start] is called when a drag begins and gives what
 * takes its steps: true for one to the right or down, false back at a limit. A tap and a swipe across are
 * left alone.
 */
@Composable
internal fun Modifier.dragSteps(
    orientation: Orientation,
    size: Dp,
    enabled: Boolean = true,
    onOver: (Float) -> Unit,
    start: () -> (forward: Boolean) -> Boolean,
): Modifier {
    val isEnabled by rememberUpdatedState(enabled)
    val onStart by rememberUpdatedState(start)
    return pointerInput(Unit) {
        fun Offset.along() = if (orientation == Orientation.Horizontal) x else y
        fun Offset.across() = if (orientation == Orientation.Horizontal) y else x
        awaitEachGesture {
            // Seen before what is inside and the scrolling around, to take the drag from both.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!isEnabled) return@awaitEachGesture
            val steps = DragSteps(size.toPx())
            var step: ((Boolean) -> Boolean)? = null
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id } ?: break
                val taken = step
                if (taken == null) {
                    val moved = change.position - down.position
                    val dragging = dragsAlong(moved.along(), moved.across(), viewConfiguration.touchSlop)
                    if (dragging == false) break
                    if (dragging == true) step = onStart().also { steps.move(moved.along(), it) }
                } else {
                    steps.move((change.position - change.previousPosition).along(), taken)
                }
                onOver(steps.over)
                // Lifting the finger after a drag is consumed too, so it does not count as a tap.
                if (step != null) change.consume()
                if (!change.pressed) break
            }
            onOver(0f)
        }
    }
}

@Composable
private fun BigStepButton(step: Step, round: Boolean) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    // The round "−" stays round; the corners of "+" tighten under the finger.
    RepeatingButton(
        step,
        source,
        rememberPress(source),
        0.93f to 0.93f,
        Modifier.size(72.dp),
        if (round) CircleShape else RoundedCornerShape(20.dp),
        colors.secondaryContainer,
        colors.onSecondaryContainer,
        corner = if (round) Dp.Unspecified else 28.dp,
        pressedCorner = 20.dp,
    ) {
        Text(
            step.label,
            Modifier.padding(horizontal = 6.dp),
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 20.sp),
            maxLines = 1,
            softWrap = false,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SmallStepButton(step: Step) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    RepeatingButton(
        step,
        source,
        rememberPress(source),
        0.94f to 0.92f,
        Modifier.width(72.dp).heightIn(min = 52.dp),
        RoundedCornerShape(26.dp),
        colors.background,
        colors.onSurface,
        BorderStroke(1.5.dp, colors.secondaryContainer),
    ) {
        Text(step.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A tap steps once; holding repeats the step, faster and faster. */
@Composable
private fun RepeatingButton(
    step: Step,
    source: MutableInteractionSource,
    press: State<Float>,
    /** The width and height that are left while pressed. */
    squash: Pair<Float, Float>,
    modifier: Modifier,
    shape: Shape,
    color: Color,
    contentColor: Color,
    border: BorderStroke? = null,
    corner: Dp = Dp.Unspecified,
    pressedCorner: Dp = corner,
    content: @Composable () -> Unit,
) {
    var repeated by remember { mutableStateOf(false) }
    val onStep by rememberUpdatedState(step.onStep)
    LaunchedEffect(source) {
        source.interactions.filterIsInstance<PressInteraction>().collectLatest { press ->
            // A cancelled hold gets no click, so it has to be forgotten here.
            if (press is PressInteraction.Cancel) repeated = false
            if (press !is PressInteraction.Press) return@collectLatest
            repeated = false
            delay(500)
            var pause = 200L
            while (true) {
                repeated = true
                // Holding on at a limit would buzz on and on.
                if (!onStep()) break
                delay(pause)
                pause = (pause * 85 / 100).coerceAtLeast(40)
            }
        }
    }
    Surface(
        Modifier.squish(press, squash.first, squash.second, corner, pressedCorner),
        shape = shape,
        color = color,
        contentColor = contentColor,
        border = border,
    ) {
        Box(
            modifier = modifier
                .clip(shape)
                .clickable(source, ripple(), role = Role.Button) {
                    if (!repeated) onStep()
                    repeated = false
                },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
