package app.hibou.tracker.ui.sport.addset

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.typedSet
import app.hibou.tracker.ui.common.AppSheet
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.MomentRow
import app.hibou.tracker.ui.common.NameWithSubtitle
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.SnackbarMotion
import app.hibou.tracker.ui.common.UndoSnackbar
import app.hibou.tracker.ui.common.changedMoment
import app.hibou.tracker.ui.common.momentText
import app.hibou.tracker.ui.common.rememberSheetClose
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.text.DecimalFormatSymbols
import java.time.Instant

/** A panel that changes the values and the time of one saved set, or deletes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSetSheet(
    exercise: Exercise,
    set: WorkoutSet,
    viewModel: EditSetViewModel,
    onClose: () -> Unit,
) {
    val separator = DecimalFormatSymbols.getInstance(LocalConfiguration.current.locales[0]).decimalSeparator
    // Outside the sheet, so what is typed is saved together with the screen.
    val inputs = key(set.id) { rememberSetInputs(exercise.type, set, separator) }
    val texts = inputs.mapValues { (_, input) -> input.text }
    /** Null while the time is not changed. */
    var time by key(set.id) { rememberSaveable { mutableStateOf<Instant?>(null) } }
    var picking by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val inFuture = viewModel.isInFuture(set, time ?: set.at)

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetClose(sheet)

    AppSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        containerColor = LocalExtraColors.current.sheet,
        footer = {
            PrimaryButton(
                onClick = {
                    viewModel.save(exercise, set, texts, time ?: set.at)
                    close(onClose)
                },
                enabled = !inFuture && typedSet(exercise, texts, set.at) != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
            ) {
                Text(stringResource(R.string.save), textAlign = TextAlign.Center)
            }
            AppTextButton(
                onClick = {
                    // Deleted once the panel is gone: without its set it would vanish at once.
                    close {
                        viewModel.delete(set)
                        onClose()
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 4.dp)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.delete))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            inputs.forEach { (field, input) ->
                key(field) { SetInput(field, input, separator) }
            }
            MomentRow(
                label = stringResource(R.string.set_time),
                value = momentText(LocalContext.current, time ?: set.at),
            ) {
                focusManager.clearFocus()
                picking = true
            }
            if (inFuture) {
                Text(
                    stringResource(R.string.time_in_future),
                    Modifier.padding(horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    if (picking) {
        MomentPicker(
            initial = time ?: set.at,
            onPick = {
                picking = false
                time = changedMoment(it, time, set.at)
            },
            onDismiss = { picking = false },
        )
    }
}

/** Every way off the screen ends the undo, unless it is to [keep]; a rotation does not. */
@Composable
fun ForgetUndoOnLeave(viewModel: EditSetViewModel, keep: () -> Boolean = { false }) {
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true && !keep()) viewModel.forget()
        }
    }
}

/** Shown for a few seconds after a set is deleted. */
@Composable
fun UndoDelete(viewModel: EditSetViewModel, modifier: Modifier = Modifier, offered: Boolean = true) {
    val count = viewModel.deleted.size
    // Kept for the message to fade out with.
    var shown by remember { mutableIntStateOf(count) }
    if (count > 0) shown = count
    SnackbarMotion(offered && count > 0, modifier) {
        UndoSnackbar(
            if (shown > 1) pluralStringResource(R.plurals.sets_deleted, shown, shown) else stringResource(R.string.set_deleted),
            viewModel::undo,
        )
    }
}

/** A panel that deletes all [sets] of an exercise of one day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoveExerciseSheet(
    exercise: Exercise,
    language: String,
    sets: List<WorkoutSet>,
    viewModel: EditSetViewModel,
    onClose: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetClose(sheet)
    AppSheet(onDismissRequest = onClose, sheetState = sheet, containerColor = LocalExtraColors.current.sheet) {
        NameWithSubtitle(
            AnnotatedString(exercise.name(language)),
            exercise.englishSubtitle(language)?.let(::AnnotatedString),
            Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        PrimaryButton(
            onClick = {
                // Deleted once the panel is gone: without its sets it would vanish at once.
                close {
                    viewModel.delete(sets)
                    onClose()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        ) {
            Text(
                pluralStringResource(R.plurals.delete_day_exercise, sets.size, sets.size),
                textAlign = TextAlign.Center,
            )
        }
    }
}
