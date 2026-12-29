package app.hibou.tracker.ui.addiction.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.ui.addiction.relapse.isSameMinute
import app.hibou.tracker.ui.addiction.relapse.relapseTimeErrorText
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.MomentRow
import app.hibou.tracker.ui.common.momentText
import java.time.Instant

/** A panel that changes or deletes one saved relapse. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RelapseSheet(
    entry: HistoryEntry.OfRelapse,
    triggers: List<Trigger>,
    viewModel: HistoryViewModel,
    onClose: () -> Unit,
) {
    val relapse = entry.relapse
    // Outside the sheet, so what is changed is saved together with the screen.
    var selected by key(relapse.id) { rememberSaveable { mutableStateOf(entry.triggerIds) } }
    var note by key(relapse.id) { rememberSaveable { mutableStateOf(relapse.note.orEmpty()) } }
    /** Null while the time is not changed. */
    var time by key(relapse.id) { rememberSaveable { mutableStateOf<Instant?>(null) } }
    var picking by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val error = viewModel.timeError(relapse, time)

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MomentRow(
                label = stringResource(R.string.relapse_time),
                value = momentText(LocalContext.current, time ?: relapse.at),
            ) {
                focusManager.clearFocus()
                picking = true
            }
            if (error != null) {
                Text(
                    relapseTimeErrorText(error),
                    Modifier.padding(horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // A hidden trigger is offered only where it was chosen before.
                triggers.filter { !it.hidden || it.id in entry.triggerIds }.forEach { trigger ->
                    val on = trigger.id in selected
                    FilterChip(
                        selected = on,
                        onClick = {
                            focusManager.clearFocus()
                            selected = if (on) selected - trigger.id else selected + trigger.id
                        },
                        label = { Text(triggerLabel(trigger)) },
                    )
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.relapse_note)) },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        Button(
            onClick = {
                viewModel.save(relapse, time, note, selected)
                onClose()
            },
            enabled = error == null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp)
                .heightIn(min = 72.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Text(stringResource(R.string.save), fontSize = 22.sp, textAlign = TextAlign.Center)
        }
        TextButton(
            onClick = { asking = true },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 4.dp)
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.delete))
        }
    }

    if (picking) {
        MomentPicker(
            initial = time ?: relapse.at,
            onPick = {
                picking = false
                if (!isSameMinute(it, time ?: relapse.at)) time = it.takeUnless { picked -> isSameMinute(picked, relapse.at) }
            },
            onDismiss = { picking = false },
        )
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.delete_relapse_question)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteRelapse(relapse)
                        onClose()
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** An urge can only be deleted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UrgeSheet(urge: Urge, onDelete: () -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = MaterialTheme.colorScheme.background) {
        Text(
            momentText(LocalContext.current, urge.at),
            Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        Button(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(min = 72.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Text(stringResource(R.string.delete), fontSize = 22.sp, textAlign = TextAlign.Center)
        }
    }
}
