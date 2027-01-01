package app.hibou.tracker.ui.addiction.relapse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.repeatTapNumber
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.domain.sport.dayStart
import app.hibou.tracker.ui.addiction.TriggerChip
import app.hibou.tracker.ui.addiction.home.repeatTapText
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.MomentRow
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.bottomFade
import app.hibou.tracker.ui.common.changedMoment
import app.hibou.tracker.ui.common.momentText
import app.hibou.tracker.ui.common.shortMomentText
import app.hibou.tracker.ui.theme.LargeCardShape
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

@Composable
internal fun relapseTimeErrorText(error: RelapseTimeError): String = when (error) {
    RelapseTimeError.InFuture -> stringResource(R.string.time_in_future)
    RelapseTimeError.Taken -> stringResource(R.string.relapse_time_taken)
    is RelapseTimeError.NotAfterStart ->
        stringResource(R.string.must_be_after, shortMomentText(LocalContext.current, error.startAt))
}

@Composable
internal fun RelapseQuestion(
    /** Of the addiction asked about, to number a repeated tap of the day. */
    relapseTimes: List<Instant>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The tap is saved when confirmed, so the number has to move on when a new day starts.
    val tapNumber by produceState<Int?>(null, relapseTimes) {
        while (true) {
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            value = repeatTapNumber(relapseTimes, now, zone)
            // At most a minute, so that a change of the clock or of the zone is picked up.
            val nextDay = Duration.between(now, dayStart(dayOf(now, zone).plusDays(1), zone))
            delay(minOf(nextDay, Duration.ofMinutes(1)).toMillis())
        }
    }
    val language = LocalConfiguration.current.locales[0].language
    AlertDialog(
        shape = LargeCardShape,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.record_relapse_question)) },
        text = tapNumber?.let {
            { Text(repeatTapText(stringResource(R.string.relapse_repeat_today), it, language)) }
        },
        confirmButton = { AppTextButton(onClick = onConfirm) { Text(stringResource(R.string.record_relapse)) } },
        dismissButton = { AppTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun RelapseRefused(error: RelapseTimeError, onDismiss: () -> Unit) {
    AlertDialog(
        shape = LargeCardShape,
        onDismissRequest = onDismiss,
        text = { Text(relapseTimeErrorText(error)) },
        confirmButton = { AppTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) } },
    )
}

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
        BackBar(stringResource(R.string.triggers), onBack) {
            AppTextButton(onClick = onBack) { Text(stringResource(R.string.skip)) }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .bottomFade()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                form?.triggers?.forEach { trigger ->
                    val on = trigger.id in selected
                    TriggerChip(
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

        PrimaryButton(
            onClick = {
                focusManager.clearFocus()
                viewModel.save(time, note, selected)
            },
            enabled = error == null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Text(stringResource(R.string.done), textAlign = TextAlign.Center)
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
}
