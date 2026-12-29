package app.hibou.tracker.ui.sport.addset

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.MAX_VALUE
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.fields
import app.hibou.tracker.domain.sport.isError
import app.hibou.tracker.domain.sport.isTooBig
import app.hibou.tracker.domain.sport.stepped
import app.hibou.tracker.domain.sport.toFieldText
import app.hibou.tracker.domain.sport.typedSet
import app.hibou.tracker.domain.sport.valueOf
import app.hibou.tracker.ui.common.Haptic
import app.hibou.tracker.ui.common.NumberField
import app.hibou.tracker.ui.common.Step
import app.hibou.tracker.ui.common.perform
import app.hibou.tracker.ui.common.stepHaptic
import app.hibou.tracker.ui.sport.setValue
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.util.Date

@Composable
fun AddSetScreen(
    onBack: () -> Unit,
    onEdit: (exerciseId: String) -> Unit,
    onProgress: (exerciseId: String) -> Unit,
    viewModel: AddSetViewModel = viewModel(factory = AddSetViewModel.Factory),
    editViewModel: EditSetViewModel = viewModel(factory = EditSetViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val separator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    LifecycleStartEffect(viewModel) {
        viewModel.onStart()
        onStopOrDispose {}
    }
    LaunchedEffect(viewModel.missing) { if (viewModel.missing) onBack() }
    val view = LocalView.current
    LaunchedEffect(viewModel.haptic) {
        viewModel.haptic?.let {
            view.perform(it)
            viewModel.hapticDone()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            Text(
                data?.exercise?.name(locale.language).orEmpty(),
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            data?.let {
                IconButton(
                    onClick = {
                        editViewModel.forget()
                        onProgress(it.exercise.id)
                    },
                ) {
                    Icon(painterResource(R.drawable.ic_chart), stringResource(R.string.exercise_progress))
                }
            }
            data?.takeIf { it.editable }?.let {
                IconButton(
                    onClick = {
                        // A set brought back after the type is changed would not fit the exercise.
                        editViewModel.forget()
                        viewModel.edit()
                        onEdit(it.exercise.id)
                    },
                ) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_exercise))
                }
            }
        }

        val loaded = data ?: return@Column
        val exercise = loaded.exercise
        // Filled from the last set only once; what the user types is kept after that.
        val inputs = rememberSetInputs(exercise.type, loaded.last, separator)
        val texts = inputs.mapValues { (_, input) -> input.text }
        val focusManager = LocalFocusManager.current

        Box(Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                inputs.forEach { (field, input) ->
                    key(field) { SetInput(field, input, separator) }
                }
                TodaySets(loaded.today, viewModel.mark, onSet = { editedId = it.id }) {
                    setValue(exercise.type, it, locale, stringResource(R.string.seconds_value))
                }
            }
            UndoDelete(editViewModel, Modifier.align(Alignment.BottomCenter))
        }

        Button(
            onClick = {
                viewModel.add(exercise, texts)
                focusManager.clearFocus()
            },
            enabled = !viewModel.justAdded && typedSet(exercise, texts, Instant.EPOCH) != null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp)
                .heightIn(min = 88.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Text(stringResource(R.string.add_set), fontSize = 22.sp, textAlign = TextAlign.Center)
        }

        loaded.today.find { it.id == editedId }?.let { set ->
            EditSetSheet(
                exercise,
                set,
                editViewModel,
                onClose = {
                    viewModel.ignoreTaps()
                    editedId = null
                },
            )
        }
    }
}

/** The fields of a set, filled from [from] when first shown. */
@Composable
internal fun rememberSetInputs(type: ExerciseType, from: WorkoutSet?, separator: Char): Map<SetField, TextFieldState> =
    type.fields.associateWith { field ->
        key(field) {
            rememberTextFieldState(from?.let { field.valueOf(it) }?.toFieldText(separator).orEmpty())
        }
    }

@Composable
internal fun SetInput(field: SetField, input: TextFieldState, separator: Char) {
    // Read here, so that in the edit panel it is the panel's own window.
    val view = LocalView.current
    fun button(sign: String, delta: BigDecimal) = Step(sign + delta.abs().toFieldText(separator)) {
        val value = field.stepped(input.text, delta).toFieldText(separator)
        val haptic = stepHaptic(input.text, value)
        input.setTextAndPlaceCursorAtEnd(value)
        view.perform(haptic)
        haptic != Haptic.LIMIT
    }
    NumberField(
        state = input,
        unit = stringResource(field.unit),
        placeholder = if (field.optional) "0" else "–",
        decimal = !field.whole,
        less = button("−", field.step.negate()),
        more = button("+", field.step),
        fineLess = field.fineStep?.let { button("−", it.negate()) },
        fineMore = field.fineStep?.let { button("+", it) },
        error = when {
            !field.isError(input.text) -> null
            isTooBig(input.text) -> stringResource(R.string.error_too_big, MAX_VALUE.toInt())
            field.whole -> stringResource(R.string.error_from_one)
            else -> stringResource(R.string.error_not_below_zero)
        },
    )
}

@Composable
private fun TodaySets(
    sets: List<WorkoutSet>,
    mark: SetMark?,
    onSet: (WorkoutSet) -> Unit,
    value: @Composable (WorkoutSet) -> String,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val timeFormat = remember(context, LocalConfiguration.current) { DateFormat.getTimeFormat(context) }
    Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        sets.forEachIndexed { index, set ->
            val top = if (index == 0) 24.dp else 8.dp
            val bottom = if (index == sets.lastIndex) 24.dp else 8.dp
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                color = colors.surfaceContainer,
                contentColor = colors.onSurface,
            ) {
                Row(
                    modifier = Modifier
                        .clickable(role = Role.Button) { onSet(set) }
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The marks move under the value when they do not fit beside it.
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            value(set),
                            Modifier.align(Alignment.CenterVertically),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        mark?.takeIf { it.setId == set.id }?.let { Marks(it) }
                    }
                    Text(
                        timeFormat.format(Date.from(set.at)),
                        Modifier.padding(start = 12.dp),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Marks(mark: SetMark) {
    @Composable
    fun pill(text: String) = Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (mark.record) pill(stringResource(R.string.record))
        mark.milestone?.let { pill(pluralStringResource(R.plurals.days_value, it, it)) }
    }
}

@get:StringRes
private val SetField.unit: Int
    get() = when (this) {
        SetField.WEIGHT -> R.string.unit_kg
        SetField.ADDED_WEIGHT -> R.string.unit_added_kg
        SetField.REPS -> R.string.unit_reps
        SetField.SECONDS -> R.string.unit_seconds
    }
