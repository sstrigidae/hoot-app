package app.hibou.tracker.ui.addiction.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.ui.addiction.TriggerChip
import app.hibou.tracker.ui.addiction.relapse.relapseTimeErrorText
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.AppSheet
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.MomentRow
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.changedMoment
import app.hibou.tracker.ui.common.momentText
import app.hibou.tracker.ui.common.rememberSheetClose
import app.hibou.tracker.ui.theme.LargeCardShape
import app.hibou.tracker.ui.theme.LocalExtraColors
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

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetClose(sheet)

    AppSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        containerColor = LocalExtraColors.current.sheet,
        footer = {
            PrimaryButton(
                onClick = {
                    viewModel.save(relapse, time, note, selected)
                    close(onClose)
                },
                enabled = error == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
            ) {
                Text(stringResource(R.string.save), textAlign = TextAlign.Center)
            }
            AppTextButton(
                onClick = { asking = true },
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
            TriggerChoice(triggers, entry.triggerIds, selected) { selected = it }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.relapse_note)) },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }

    if (picking) {
        MomentPicker(
            initial = time ?: relapse.at,
            onPick = {
                picking = false
                time = changedMoment(it, time, relapse.at)
            },
            onDismiss = { picking = false },
        )
    }
    if (asking) {
        AlertDialog(
            shape = LargeCardShape,
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.delete_relapse_question)) },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        // The dialog goes first, then the panel slides away.
                        asking = false
                        close {
                            viewModel.deleteRelapse(relapse)
                            onClose()
                        }
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = { AppTextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The triggers to choose from; a hidden one is offered only where it was chosen before. */
@Composable
private fun TriggerChoice(triggers: List<Trigger>, saved: Set<Long>, selected: Set<Long>, onChange: (Set<Long>) -> Unit) {
    val focusManager = LocalFocusManager.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        triggers.filter { !it.hidden || it.id in saved }.forEach { trigger ->
            val on = trigger.id in selected
            TriggerChip(
                selected = on,
                onClick = {
                    focusManager.clearFocus()
                    onChange(if (on) selected - trigger.id else selected + trigger.id)
                },
                label = { Text(triggerLabel(trigger)) },
            )
        }
    }
}

/** Choosing the chosen answer again takes it back. */
@Composable
private fun OutcomeChoice(selected: UrgeOutcome?, onChange: (UrgeOutcome?) -> Unit) {
    Column {
        Text(
            stringResource(R.string.urge_outcome),
            Modifier.padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                UrgeOutcome.RESISTED to R.string.urge_passed,
                UrgeOutcome.RELAPSED to R.string.urge_relapsed,
            ).forEach { (outcome, label) ->
                val on = outcome == selected
                TriggerChip(
                    selected = on,
                    onClick = { onChange(if (on) null else outcome) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
    }
}

/** A panel that changes or deletes one saved urge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UrgeSheet(
    urge: Urge,
    triggers: List<Trigger>,
    viewModel: HistoryViewModel,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    // Outside the sheet, so what is changed is saved together with the screen.
    var selected by key(urge.id) { rememberSaveable { mutableStateOf(urge.triggerIds) } }
    var outcome by key(urge.id) { rememberSaveable { mutableStateOf(urge.outcome) } }
    /** Null while the time is not changed. */
    var time by key(urge.id) { rememberSaveable { mutableStateOf<Instant?>(null) } }
    var picking by rememberSaveable { mutableStateOf(false) }
    val error = viewModel.urgeTimeError(time)

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetClose(sheet)

    AppSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        containerColor = LocalExtraColors.current.sheet,
        footer = {
            PrimaryButton(
                onClick = {
                    viewModel.saveUrge(urge, time, outcome, selected)
                    close(onClose)
                },
                enabled = error == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
            ) {
                Text(stringResource(R.string.save), textAlign = TextAlign.Center)
            }
            AppTextButton(
                onClick = { close(onDelete) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MomentRow(
                label = stringResource(R.string.urge_time),
                value = momentText(LocalContext.current, time ?: urge.at),
            ) { picking = true }
            if (error != null) {
                Text(
                    relapseTimeErrorText(error),
                    Modifier.padding(horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutcomeChoice(outcome) { outcome = it }
            TriggerChoice(triggers, urge.triggerIds, selected) { selected = it }
        }
    }

    if (picking) {
        MomentPicker(
            initial = time ?: urge.at,
            onPick = {
                picking = false
                time = changedMoment(it, time, urge.at)
            },
            onDismiss = { picking = false },
        )
    }
}
