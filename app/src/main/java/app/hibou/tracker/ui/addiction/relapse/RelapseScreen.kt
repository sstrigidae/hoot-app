package app.hibou.tracker.ui.addiction.relapse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.MomentRow
import app.hibou.tracker.ui.common.momentText
import app.hibou.tracker.ui.common.shortMomentText
import java.time.Instant
import java.time.temporal.ChronoUnit

@Composable
internal fun relapseTimeErrorText(error: RelapseTimeError): String = when (error) {
    RelapseTimeError.InFuture -> stringResource(R.string.time_in_future)
    RelapseTimeError.Taken -> stringResource(R.string.relapse_time_taken)
    is RelapseTimeError.NotAfterStart ->
        stringResource(R.string.must_be_after, shortMomentText(LocalContext.current, error.startAt))
}

@Composable
internal fun RelapseQuestion(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.record_relapse_question)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.record_relapse)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun RelapseRefused(error: RelapseTimeError, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(relapseTimeErrorText(error)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) } },
    )
}

/** The picker drops the seconds, so confirming it unchanged must not move the time. */
internal fun isSameMinute(picked: Instant, shown: Instant) = picked == shown.truncatedTo(ChronoUnit.MINUTES)

/** "Skip" and "Back" lose only what was entered here: the relapse is already saved. */
@Composable
fun RelapseScreen(
    onBack: () -> Unit,
    viewModel: RelapseViewModel = viewModel(factory = RelapseViewModel.Factory),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    /** Null while the choice is not changed. */
    var chosen by rememberSaveable { mutableStateOf<Set<Long>?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    /** Null while the time is not changed. */
    var time by rememberSaveable { mutableStateOf<Instant?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val missing = form != null && form?.relapse == null
    LaunchedEffect(viewModel.saved, missing) { if (viewModel.saved || missing) onBack() }
    val relapse = form?.relapse ?: return
    val error = viewModel.timeError(time)
    val selected = chosen ?: form?.marked.orEmpty()

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.triggers),
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(onClick = onBack) { Text(stringResource(R.string.skip)) }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                form?.triggers?.forEach { trigger ->
                    val on = trigger.id in selected
                    FilterChip(
                        selected = on,
                        onClick = {
                            focusManager.clearFocus()
                            chosen = if (on) selected - trigger.id else selected + trigger.id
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
        }

        Button(
            onClick = {
                focusManager.clearFocus()
                viewModel.save(time, note, selected)
            },
            enabled = error == null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp)
                .heightIn(min = 72.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Text(stringResource(R.string.done), fontSize = 22.sp, textAlign = TextAlign.Center)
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
}
