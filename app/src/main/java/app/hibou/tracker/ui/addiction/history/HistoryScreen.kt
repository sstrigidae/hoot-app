package app.hibou.tracker.ui.addiction.history

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.byMonth
import app.hibou.tracker.ui.addiction.home.hoursMinutes
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.SnackbarMotion
import app.hibou.tracker.ui.common.UndoSnackbar
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.common.shortMomentText
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    var openedRelapse by rememberSaveable { mutableStateOf<Long?>(null) }
    var openedUrge by rememberSaveable { mutableStateOf<Long?>(null) }
    // Every way off the screen ends the undo; a rotation does not.
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.forgetUrge()
        }
    }
    val entries = history?.entries.orEmpty()
    val triggers = history?.triggers.orEmpty()

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(stringResource(R.string.history), onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (history != null && entries.isEmpty()) {
                Text(
                    stringResource(R.string.history_empty),
                    Modifier.align(Alignment.TopCenter).padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            val locale = LocalConfiguration.current.locales[0]
            val monthName = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                byMonth(entries, ZoneId.systemDefault()).forEach { (month, ofMonth) ->
                    item(key = month.toString()) {
                        Text(
                            monthName.format(month).replaceFirstChar { it.titlecase(locale) },
                            Modifier
                                .animateItem()
                                .padding(start = 8.dp, top = 12.dp, bottom = 5.dp)
                                .semantics { heading() },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    itemsIndexed(
                        ofMonth,
                        // The ids of relapses and urges are counted separately.
                        key = { _, entry ->
                            when (entry) {
                                is HistoryEntry.OfRelapse -> "relapse ${entry.relapse.id}"
                                is HistoryEntry.OfUrge -> "urge ${entry.urge.id}"
                            }
                        },
                    ) { index, entry ->
                        val shape = groupShape(first = index == 0, last = index == ofMonth.lastIndex)
                        // The rows around a deleted or restored one slide, not jump.
                        Box(Modifier.animateItem()) {
                            when (entry) {
                                is HistoryEntry.OfRelapse ->
                                    RelapseRow(entry, triggers, shape) { openedRelapse = entry.relapse.id }

                                is HistoryEntry.OfUrge ->
                                    UrgeRow(entry, triggers, shape) {
                                        openedUrge = entry.urge.id
                                    }
                            }
                        }
                    }
                }
            }
            SnackbarMotion(viewModel.deletedUrge != null, Modifier.align(Alignment.BottomCenter)) {
                UndoSnackbar(R.string.urge_deleted, viewModel::restoreUrge)
            }
        }
    }

    entries.filterIsInstance<HistoryEntry.OfRelapse>().find { it.relapse.id == openedRelapse }?.let {
        RelapseSheet(it, triggers, viewModel, onClose = { openedRelapse = null })
    }
    entries.filterIsInstance<HistoryEntry.OfUrge>().find { it.urge.id == openedUrge }?.let {
        UrgeSheet(
            it.urge,
            triggers,
            viewModel,
            onDelete = {
                openedUrge = null
                viewModel.deleteUrge(it.urge)
            },
            onClose = { openedUrge = null },
        )
    }
}

@Composable
private fun RelapseRow(
    entry: HistoryEntry.OfRelapse,
    triggers: List<Trigger>,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val period = entry.period?.let { stringResource(R.string.period_length, periodText(it.duration(entry.at))) }
    EntryRow(
        icon = R.drawable.ic_relapse,
        at = entry.at,
        type = listOfNotNull(stringResource(R.string.relapse), period).joinToString(" · "),
        triggers = triggers.filter { it.id in entry.triggerIds }.map { triggerLabel(it) },
        note = entry.relapse.note,
        shape = shape,
        onClick = onClick,
    )
}

/** "4d 07:32", like the counter. */
@Composable
private fun periodText(period: Duration): String =
    "${stringResource(R.string.days_short, period.toDays().toString())} ${hoursMinutes(period)}"

@Composable
private fun UrgeRow(
    entry: HistoryEntry.OfUrge,
    triggers: List<Trigger>,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val urge = stringResource(R.string.urge_entry)
    val result = when (entry.urge.outcome) {
        UrgeOutcome.RESISTED -> stringResource(R.string.urge_passed)
        UrgeOutcome.RELAPSED -> stringResource(R.string.urge_relapsed)
        null -> stringResource(R.string.urge_no_answer)
    }
    EntryRow(
        icon = R.drawable.ic_clock,
        at = entry.at,
        type = "$urge · $result",
        triggers = triggers.filter { it.id in entry.urge.triggerIds }.map { triggerLabel(it) },
        note = null,
        shape = shape,
        onClick = onClick,
    )
}

/** When it was, then what it was, why and the note; all entries are laid out alike. */
@Composable
private fun EntryRow(
    @DrawableRes icon: Int,
    at: Instant,
    type: String,
    triggers: List<String>,
    note: String?,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().shelf(shape, 2.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = muted)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(shortMomentText(LocalContext.current, at), style = MaterialTheme.typography.titleMedium)
                Text(type, color = muted, style = MaterialTheme.typography.bodyMedium)
                if (triggers.isNotEmpty()) {
                    Text(triggers.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
                }
                if (note != null) {
                    Text(
                        note,
                        color = muted,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
