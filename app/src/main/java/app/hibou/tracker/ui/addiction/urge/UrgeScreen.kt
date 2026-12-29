package app.hibou.tracker.ui.addiction.urge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.ui.addiction.relapse.RelapseQuestion
import app.hibou.tracker.ui.addiction.relapse.RelapseRefused
import app.hibou.tracker.ui.addiction.triggerLabel

/** [onDiscard] is "Back": the urge was recorded by mistake. */
@Composable
fun UrgeScreen(
    onDiscard: (urgeId: Long) -> Unit,
    onClose: () -> Unit,
    onAddSet: () -> Unit,
    onRelapse: (addictionId: Long, relapseId: Long) -> Unit,
    viewModel: UrgeViewModel = viewModel(factory = UrgeViewModel.Factory),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val urge = form?.urge
    val answered = form != null && (urge == null || urge.outcome != null)
    LaunchedEffect(answered, viewModel.relapsing, viewModel.relapseId) {
        val relapseId = viewModel.relapseId
        if (relapseId != null) {
            urge?.let { onRelapse(it.addictionId, relapseId) }
        } else if (answered && !viewModel.relapsing) {
            onClose()
        }
    }
    val discard = { urge?.let { onDiscard(it.id) } ?: Unit }
    BackHandler(enabled = urge != null, onBack = discard)

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = discard) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.urge),
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (urge == null) return@Column

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val style = MaterialTheme.typography.displayLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 1.1.em,
            )
            Text(
                timerText(form!!.remaining),
                modifier = Modifier.padding(top = 24.dp),
                style = style,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 112.sp),
                softWrap = false,
                maxLines = 1,
            )
            Text(
                stringResource(R.string.urge_hint),
                Modifier.padding(top = 4.dp, bottom = 24.dp),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                form?.triggers?.forEach { trigger ->
                    FilterChip(
                        selected = trigger.id == urge.triggerId,
                        onClick = { viewModel.toggleTrigger(trigger.id) },
                        label = { Text(triggerLabel(trigger)) },
                    )
                }
            }
        }

        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onAddSet,
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Text(stringResource(R.string.add_set), fontSize = 22.sp, textAlign = TextAlign.Center)
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                val button = Modifier.weight(1f).fillMaxHeight().heightIn(min = 72.dp)
                Button(onClick = viewModel::askRelapse, modifier = button, colors = colors) {
                    Text(stringResource(R.string.relapse), fontSize = 18.sp, textAlign = TextAlign.Center)
                }
                Button(onClick = viewModel::resist, modifier = button, colors = colors) {
                    Text(stringResource(R.string.urge_resisted), fontSize = 18.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }

    if (viewModel.asking) RelapseQuestion(viewModel::confirmRelapse, viewModel::cancelRelapse)
    viewModel.error?.let { RelapseRefused(it, viewModel::errorShown) }
}
