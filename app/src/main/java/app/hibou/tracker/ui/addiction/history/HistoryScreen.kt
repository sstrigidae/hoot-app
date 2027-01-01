package app.hibou.tracker.ui.addiction.history

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.byMonth
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.AppSheet
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.SnackbarMotion
import app.hibou.tracker.ui.common.UndoSnackbar
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.common.shortMomentText
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    var openedRelapse by rememberSaveable { mutableStateOf<Long?>(null) }
    var openedUrge by rememberSaveable { mutableStateOf<Long?>(null) }
    /** The epoch day whose taps are listed. */
    var openedDay by rememberSaveable { mutableStateOf<Long?>(null) }
    // Every way off the screen ends the undo; a rotation does not.
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.forgetUrge()
        }
    }
    val entries = history?.entries.orEmpty()
    val triggers = history?.triggers.orEmpty()
    val zone = ZoneId.systemDefault()
    val taps = entries.filterIsInstance<HistoryEntry.OfRelapse>().groupBy { dayOf(it.at, zone) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(stringResource(R.string.history), onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val locale = LocalConfiguration.current.locales[0]
            val monthName = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                byMonth(oneRowADay(entries, zone), zone).forEach { (month, ofMonth) ->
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
                                is HistoryEntry.OfRelapse -> {
                                    val day = dayOf(entry.at, zone)
                                    val ofDay = taps.getValue(day)
                                    RelapseRow(entry, ofDay, triggers, shape) {
                                        if (ofDay.size > 1) {
                                            openedDay = day.toEpochDay()
                                        } else {
                                            openedRelapse = entry.relapse.id
                                        }
                                    }
                                }

                                is HistoryEntry.OfUrge ->
                                    UrgeRow(entry, triggers, shape) {
                                        openedUrge = entry.urge.id
                                    }
                            }
                        }
                    }
                }
                if (history != null && entries.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            stringResource(R.string.history_empty),
                            Modifier.animateItem().fillMaxWidth().padding(start = 8.dp, top = 20.dp, end = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                history?.let {
                    item(key = "start") {
                        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
                        Text(
                            stringResource(R.string.counting_started, date.format(it.startAt.atZone(zone))),
                            Modifier.animateItem().fillMaxWidth().padding(top = 12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            SnackbarMotion(viewModel.deletedUrge != null, Modifier.align(Alignment.BottomCenter)) {
                UndoSnackbar(R.string.urge_deleted, viewModel::restoreUrge)
            }
        }
    }

    // Under the panel of one relapse, so that closing that one comes back to the day.
    val date = openedDay?.let(LocalDate::ofEpochDay)
    val opened = date?.let { taps[it] }
    if (date != null && opened != null) {
        DaySheet(date, opened, triggers, onOpen = { openedRelapse = it }, onClose = { openedDay = null })
    }
    // Its last tap was deleted or moved to another day.
    val emptied = history != null && openedDay != null && opened == null
    LaunchedEffect(emptied) {
        if (emptied) openedDay = null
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

/** The row of a day: when it began, and what all its [taps] say. */
@Composable
private fun RelapseRow(
    first: HistoryEntry.OfRelapse,
    taps: List<HistoryEntry.OfRelapse>,
    triggers: List<Trigger>,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val clean = first.period?.let {
        val days = stringResource(R.string.days_short, it.duration(first.at).toDays().toString())
        "${dateRange(it.start, first.at, locale)} · $days"
    }
    EntryRow(
        icon = R.drawable.ic_relapse,
        at = first.at,
        type = stringResource(R.string.relapse),
        triggers = triggers.filter { trigger -> taps.any { trigger.id in it.triggerIds } }.map { triggerLabel(it) },
        note = taps.asReversed().mapNotNull { it.relapse.note }.joinToString("\n").ifEmpty { null },
        shape = shape,
        onClick = onClick,
        times = taps.size,
        clean = clean,
    )
}

/** "Mar 3 – 13", with the years if they differ. */
private fun dateRange(from: Instant, to: Instant, locale: Locale): String {
    val zone = ZoneId.systemDefault()
    val skeleton = if (from.atZone(zone).year == to.atZone(zone).year) "dMMM" else "yMMMd"
    return DateIntervalFormat.getInstance(skeleton, locale)
        .format(DateInterval(from.toEpochMilli(), to.toEpochMilli()))
}

/** The taps of one day, each opens its own panel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaySheet(
    day: LocalDate,
    taps: List<HistoryEntry.OfRelapse>,
    triggers: List<Trigger>,
    onOpen: (Long) -> Unit,
    onClose: () -> Unit,
) {
    AppSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalExtraColors.current.sheet,
    ) {
        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            val locale = LocalConfiguration.current.locales[0]
            Text(
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(day),
                Modifier.padding(start = 8.dp, bottom = 5.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            taps.forEachIndexed { index, tap ->
                EntryRow(
                    icon = R.drawable.ic_relapse,
                    at = tap.at,
                    type = stringResource(R.string.relapse),
                    triggers = triggers.filter { it.id in tap.triggerIds }.map { triggerLabel(it) },
                    note = tap.relapse.note,
                    shape = groupShape(first = index == 0, last = index == taps.lastIndex),
                    onClick = { onOpen(tap.relapse.id) },
                )
            }
        }
    }
}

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
    times: Int = 1,
    clean: String? = null,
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(shortMomentText(LocalContext.current, at), style = MaterialTheme.typography.titleMedium)
                    if (times > 1) TimesBadge(times)
                }
                Text(type, color = muted, style = MaterialTheme.typography.bodyMedium)
                if (clean != null) Text(clean, color = muted, style = MaterialTheme.typography.bodySmall)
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

@Composable
private fun TimesBadge(times: Int) {
    // A screen reader would read the sign.
    val label = pluralStringResource(R.plurals.taps, times, times)
    Surface(
        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Box(Modifier.heightIn(min = 24.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text("×$times", style = MaterialTheme.typography.bodySmall)
        }
    }
}
