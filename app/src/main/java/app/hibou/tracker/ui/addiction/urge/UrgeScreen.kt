package app.hibou.tracker.ui.addiction.urge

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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

/** [onClose] keeps the urge, [onDiscard] is for one recorded by mistake. */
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
    val gone = form != null && urge == null
    LaunchedEffect(gone, viewModel.relapseId) {
        val relapseId = viewModel.relapseId
        if (relapseId != null) {
            urge?.let { onRelapse(it.addictionId, relapseId) }
        } else if (gone) {
            onClose()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.urge),
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            if (urge != null) {
                TextButton(onClick = { onDiscard(urge.id) }) { Text(stringResource(R.string.urge_by_mistake)) }
            }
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
                modifier = Modifier.padding(top = 12.dp),
                style = style,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 80.sp),
                softWrap = false,
                maxLines = 1,
            )
            Text(
                stringResource(R.string.urge_hint),
                Modifier.padding(bottom = 16.dp),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                form?.triggers?.forEach { trigger ->
                    FilterChip(
                        selected = trigger.id == urge.triggerId,
                        onClick = { viewModel.toggleTrigger(trigger.id) },
                        label = {
                            Text(
                                triggerLabel(trigger),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            )
                        },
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
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Text(stringResource(R.string.add_set), fontSize = 18.sp, textAlign = TextAlign.Center)
            }
            Button(
                onClick = viewModel::askRelapse,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Text(stringResource(R.string.had_relapse), textAlign = TextAlign.Center)
            }
        }
    }

    if (viewModel.asking) RelapseQuestion(viewModel::confirmRelapse, viewModel::cancelRelapse)
    viewModel.error?.let { RelapseRefused(it, viewModel::errorShown) }
}
