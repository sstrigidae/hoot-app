package app.hibou.tracker.ui.addiction.urge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.ui.addiction.TriggerChip
import app.hibou.tracker.ui.addiction.relapse.RelapseQuestion
import app.hibou.tracker.ui.addiction.relapse.RelapseRefused
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.bottomFade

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
    val over = form != null && (urge == null || urge.outcome == UrgeOutcome.RESISTED)
    LaunchedEffect(over, viewModel.relapseId) {
        val relapseId = viewModel.relapseId
        if (relapseId != null) {
            urge?.let { onRelapse(it.addictionId, relapseId) }
        } else if (over) {
            onClose()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(stringResource(R.string.urge), onClose) {
            if (urge != null) {
                AppTextButton(onClick = { onDiscard(urge.id) }, muted = true) {
                    Text(stringResource(R.string.urge_by_mistake))
                }
            }
        }
        if (urge == null) return@Column

        Column(
            modifier = Modifier
                .weight(1f)
                .bottomFade()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val style = MaterialTheme.typography.displayLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 1.1.em,
                fontFeatureSettings = "tnum",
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
                    TriggerChip(
                        selected = trigger.id in urge.triggerIds,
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
            Spacer(Modifier.height(24.dp))
        }

        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton(onClick = onAddSet, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_set), textAlign = TextAlign.Center)
            }
            // With a large font they go one under the other.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrimaryButton(onClick = viewModel::passed, modifier = Modifier.weight(1f), secondary = true) {
                    Text(stringResource(R.string.urge_passed), textAlign = TextAlign.Center)
                }
                PrimaryButton(onClick = viewModel::askRelapse, modifier = Modifier.weight(1f), secondary = true) {
                    Text(stringResource(R.string.urge_relapsed), textAlign = TextAlign.Center)
                }
            }
        }
    }

    if (viewModel.asking) {
        RelapseQuestion(form?.relapseTimes.orEmpty(), viewModel::confirmRelapse, viewModel::cancelRelapse)
    }
    viewModel.error?.let { RelapseRefused(it, viewModel::errorShown) }
}
