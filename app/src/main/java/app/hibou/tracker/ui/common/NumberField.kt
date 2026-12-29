package app.hibou.tracker.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/** A +/− button: its written step and what it does. [onStep] is false at a limit. */
class Step(val label: String, val onStep: () -> Boolean)

// In dp: the number is the largest thing on the screen already, so the system font size must not clip it.
private val NUMBER_SIZE = 100.dp

// The same for every number, so a card keeps its height when the number shrinks to fit.
private val NUMBER_HEIGHT = 100.dp

private const val MAX_LENGTH = 7

// How far the finger travels for one step of a dragged number.
private val DRAG_STEP = 16.dp

/** Turns the travel of a finger into steps. */
internal class DragSteps(private val size: Float) {
    private var rest = 0f

    // The direction that is at its limit, so that dragging on does not buzz on and on.
    private var limit = 0f

    /** Calls [step], with true for up, for each whole step in [distance]; it returns false at a limit. */
    fun move(distance: Float, step: (up: Boolean) -> Boolean) {
        rest += distance
        while (abs(rest) >= size) {
            val direction = sign(rest)
            rest -= direction * size
            if (direction != limit) limit = if (step(direction > 0)) 0f else direction
        }
    }
}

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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
    ) {
        Column(
            // The number's line is taller than the buttons, which makes up the rest of the top padding.
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BigStepButton(less, CircleShape)
                Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    NumberInput(state, unit, placeholder, decimal, fineLess ?: less, fineMore ?: more)
                }
                BigStepButton(more, RoundedCornerShape(28.dp))
            }
            // The small buttons sit under the big ones.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (fineLess != null) SmallStepButton(fineLess)
                Text(
                    unit,
                    Modifier.weight(1f),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (fineMore != null) SmallStepButton(fineMore)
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
        // Not following the font size: a number that shrank to fit stays in the middle.
        lineHeight = with(density) { (NUMBER_SIZE * 1.3f).toSp() },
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
    val drag = Modifier.dragSideways(enabled = !focused) { up -> (if (up) more else less).onStep() }
    BoxWithConstraints(Modifier.fillMaxWidth().height(NUMBER_HEIGHT).then(drag)) {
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
        BasicTextField(
            state = state,
            inputTransformation = InputTransformation.maxLength(MAX_LENGTH),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(unbounded = true)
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

/** Right steps up, left steps down. A tap and an up or down swipe are left alone. */
@Composable
private fun Modifier.dragSideways(enabled: Boolean, step: (up: Boolean) -> Boolean): Modifier {
    val isEnabled by rememberUpdatedState(enabled)
    val onStep by rememberUpdatedState(step)
    return pointerInput(Unit) {
        awaitEachGesture {
            // Seen before the text field and the scrolling around, to take the drag from both.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!isEnabled) return@awaitEachGesture
            val steps = DragSteps(DRAG_STEP.toPx())
            var dragging = false
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id } ?: break
                val moved = change.position - down.position
                if (!dragging) {
                    val slop = viewConfiguration.touchSlop
                    if (abs(moved.y) > slop && abs(moved.y) >= abs(moved.x)) break
                    dragging = abs(moved.x) > slop && abs(moved.x) > abs(moved.y)
                    if (dragging) steps.move(moved.x, onStep)
                } else {
                    steps.move(change.position.x - change.previousPosition.x, onStep)
                }
                // Lifting the finger after a drag is consumed too, so it does not count as a tap.
                if (dragging) change.consume()
                if (!change.pressed) break
            }
        }
    }
}

@Composable
private fun BigStepButton(step: Step, shape: Shape) {
    val colors = MaterialTheme.colorScheme
    RepeatingButton(step, Modifier.size(84.dp), shape, colors.secondaryContainer, colors.onSecondaryContainer) {
        Text(
            step.label,
            Modifier.padding(horizontal = 6.dp),
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 24.sp),
            maxLines = 1,
            softWrap = false,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SmallStepButton(step: Step) {
    val colors = MaterialTheme.colorScheme
    RepeatingButton(
        step,
        Modifier.width(84.dp).heightIn(min = 48.dp),
        RoundedCornerShape(24.dp),
        colors.background,
        colors.onSurface,
        BorderStroke(1.5.dp, colors.secondaryContainer),
    ) {
        Text(step.label, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A tap steps once; holding repeats the step, faster and faster. */
@Composable
private fun RepeatingButton(
    step: Step,
    modifier: Modifier,
    shape: Shape,
    color: Color,
    contentColor: Color,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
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
    Surface(shape = shape, color = color, contentColor = contentColor, border = border) {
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
