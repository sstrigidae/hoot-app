package app.hibou.tracker.ui.sport.addset

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.typedSet
import java.text.DecimalFormatSymbols

/** A panel that changes or deletes one saved set. */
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

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            inputs.forEach { (field, input) ->
                key(field) { SetInput(field, input, separator) }
            }
        }
        Button(
            onClick = {
                viewModel.save(exercise, set, texts)
                onClose()
            },
            enabled = typedSet(exercise, texts, set.at) != null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp)
                .heightIn(min = 72.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Text(stringResource(R.string.save), fontSize = 22.sp, textAlign = TextAlign.Center)
        }
        TextButton(
            onClick = {
                viewModel.delete(set)
                onClose()
            },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 4.dp)
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.delete))
        }
    }
}

/** Every way off the screen ends the undo; a rotation does not. */
@Composable
fun ForgetUndoOnLeave(viewModel: EditSetViewModel) {
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.forget()
        }
    }
}

/** Shown for a few seconds after a set is deleted. */
@Composable
fun UndoDelete(viewModel: EditSetViewModel, modifier: Modifier = Modifier) {
    if (viewModel.deleted == null) return
    val colors = MaterialTheme.colorScheme
    Snackbar(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(
                onClick = viewModel::undo,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.secondaryContainer),
            ) {
                Text(stringResource(R.string.undo))
            }
        },
        containerColor = colors.onSurface,
        contentColor = colors.surfaceContainer,
    ) {
        Text(stringResource(R.string.set_deleted))
    }
}
