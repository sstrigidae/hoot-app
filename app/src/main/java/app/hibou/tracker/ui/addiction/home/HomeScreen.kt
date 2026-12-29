package app.hibou.tracker.ui.addiction.home

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Compared
import app.hibou.tracker.domain.addiction.RECENT_PERIODS
import app.hibou.tracker.domain.addiction.Stats
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.ui.addiction.addictionName
import app.hibou.tracker.ui.addiction.addictionOwl
import app.hibou.tracker.ui.addiction.relapse.RelapseQuestion
import app.hibou.tracker.ui.addiction.relapse.RelapseRefused
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.OwlTitle
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.SnackbarMotion
import app.hibou.tracker.ui.common.UndoSnackbar
import app.hibou.tracker.ui.common.bottomFade
import app.hibou.tracker.ui.common.isSameMinute
import app.hibou.tracker.ui.common.timeText
import app.hibou.tracker.ui.settings.DataErrorDialog
import app.hibou.tracker.ui.settings.DataSnackbar
import app.hibou.tracker.ui.settings.DataViewModel
import app.hibou.tracker.ui.settings.rememberAddictionImport
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.time.Duration
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    /** Height of the floating bar that covers the bottom of the screen. */
    bottomBar: Dp,
    onAdd: () -> Unit,
    onRelapse: (addictionId: Long, relapseId: Long) -> Unit,
    onUrge: (addictionId: Long, urgeId: Long) -> Unit,
    onHistory: (addictionId: Long) -> Unit,
    onCharts: (addictionId: Long) -> Unit,
    actions: @Composable () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    dataViewModel: DataViewModel = viewModel(factory = DataViewModel.Factory),
) {
    val home by viewModel.home.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val current = home?.current
    val importCsv = rememberAddictionImport(dataViewModel)
    LaunchedEffect(viewModel.recorded) {
        viewModel.recorded?.let {
            onRelapse(it.addictionId, it.relapseId)
            viewModel.recordedShown()
        }
    }

    LaunchedEffect(viewModel.openUrge) {
        viewModel.openUrge?.let {
            onUrge(it.addictionId, it.urgeId)
            viewModel.urgeOpened()
        }
    }
    // Every way off the screen ends the undo; a rotation does not.
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.forgetUrge()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        TopAppBar(
            title = {
                OwlTitle(addictionOwl(current?.addiction?.preset)) {
                    if (current == null) {
                        Text(stringResource(R.string.tab_addiction), Modifier.padding(start = 8.dp))
                    } else {
                        AddictionMenu(home!!, viewModel::select, onAdd)
                    }
                }
            },
            actions = {
                if (current != null) {
                    IconButton(onClick = { onHistory(current.addiction.id) }) {
                        Icon(painterResource(R.drawable.ic_history), stringResource(R.string.history))
                    }
                    IconButton(onClick = { onCharts(current.addiction.id) }) {
                        Icon(painterResource(R.drawable.ic_chart), stringResource(R.string.charts))
                    }
                }
                actions()
            },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top),
        )
        when {
            home == null -> Unit
            current == null -> NoAddictions(
                bottomBar,
                onImport = importCsv.takeIf { dataViewModel.running == null },
            ) {
                DataSnackbar(dataViewModel)
            }
            else -> Counter(
                current.stats,
                current.urge,
                bottomBar,
                onRelapse = viewModel::askRelapse,
                onRelapseAfterUrge = viewModel::askWhen,
                onCharts = { onCharts(current.addiction.id) },
            ) {
                SnackbarMotion(viewModel.discarded != null) {
                    UndoSnackbar(R.string.urge_not_recorded, viewModel::restoreUrge)
                }
                if (viewModel.discarded == null) DataSnackbar(dataViewModel)
            }
        }
    }

    if (viewModel.asking != null) RelapseQuestion(viewModel::confirmRelapse, viewModel::cancelRelapse)
    viewModel.askingWhen?.let { urge ->
        var picking by rememberSaveable { mutableStateOf(false) }
        if (picking) {
            MomentPicker(
                initial = urge.at,
                onPick = {
                    viewModel.recordRelapseOfUrge(if (isSameMinute(it, urge.at)) urge.at else it)
                },
                onDismiss = viewModel::cancelWhen,
            )
        } else {
            WhenQuestion(
                urge.at,
                onThen = { viewModel.recordRelapseOfUrge(urge.at) },
                onNow = { viewModel.recordRelapseOfUrge(null) },
                onOther = { picking = true },
                onDismiss = viewModel::cancelWhen,
            )
        }
    }
    viewModel.error?.let { RelapseRefused(it, viewModel::errorShown) }
    DataErrorDialog(dataViewModel)
}

@Composable
private fun WhenQuestion(
    urgeAt: Instant,
    onThen: () -> Unit,
    onNow: () -> Unit,
    onOther: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.relapse_when_question)) },
        text = {
            Column {
                val button = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                AppTextButton(onThen, button) {
                    Text(stringResource(R.string.relapse_then, timeText(LocalContext.current, urgeAt)))
                }
                AppTextButton(onNow, button) { Text(stringResource(R.string.now)) }
                AppTextButton(onOther, button) { Text(stringResource(R.string.other_time)) }
            }
        },
        confirmButton = {},
        dismissButton = { AppTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AddictionMenu(home: Home, onSelect: (Long) -> Unit, onAdd: () -> Unit) {
    val selected = home.current?.addiction ?: return
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .clickable(role = Role.DropdownList) { open = true }
                .heightIn(min = 48.dp)
                .padding(start = 8.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isPreset = selected.preset != null
            Text(
                addictionName(selected),
                Modifier.weight(1f, fill = false),
                // The names of the presets are short enough to shrink to one line; a custom one may take two.
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = LocalTextStyle.current.fontSize)
                    .takeIf { isPreset },
                softWrap = !isPreset,
                maxLines = if (isPreset) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(painterResource(R.drawable.ic_expand), contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            home.addictions.forEach { addiction ->
                val on = addiction.id == selected.id
                DropdownMenuItem(
                    text = { Text(addictionName(addiction), fontWeight = if (on) FontWeight.SemiBold else null) },
                    onClick = {
                        open = false
                        onSelect(addiction.id)
                    },
                    modifier = Modifier.semantics { this.selected = on },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_addiction)) },
                onClick = {
                    open = false
                    onAdd()
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
            )
        }
    }
}

@Composable
private fun NoAddictions(
    bottomBar: Dp,
    /** Null while a file is being imported. */
    onImport: (() -> Unit)?,
    /** Shown just above the link. */
    message: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(bottom = bottomBar)) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.no_addictions),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        message()
        AppTextButton(
            onClick = { onImport?.invoke() },
            enabled = onImport != null,
            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.import_csv), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Counter(
    stats: Stats,
    /** The urge to ask about, if any. */
    urge: Urge?,
    bottomBar: Dp,
    onRelapse: () -> Unit,
    onRelapseAfterUrge: () -> Unit,
    onCharts: () -> Unit,
    /** Shown over the list, just above the rows under it. */
    message: @Composable () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val noValue = "–"
    val average = stats.averagePeriod30Days

    @Composable
    fun days(duration: Duration?) =
        if (duration == null) noValue else stringResource(R.string.days_short, decimalDays(duration, locale))

    Column(Modifier.fillMaxSize().padding(bottom = bottomBar)) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier
                    .fillMaxSize()
                    .bottomFade()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StreakCard(stats, onCharts)
                fun count(value: Compared<Int>) =
                    trend(value.last.toDouble(), value.before.toDouble(), moreIsBetter = false)
                StatGrid(
                    listOf(
                        StatValue(
                            stringResource(R.string.total_clean),
                            stringResource(R.string.days_short, stats.cleanDays.toString()),
                        ),
                        StatValue(
                            stringResource(R.string.relapses_7_days),
                            stats.relapses7Days.last.toString(),
                            before = stats.relapses7Days.before.toString(),
                            trend = count(stats.relapses7Days),
                        ),
                        StatValue(
                            stringResource(R.string.relapses_30_days),
                            stats.relapses30Days.last.toString(),
                            before = stats.relapses30Days.before.toString(),
                            trend = count(stats.relapses30Days),
                        ),
                        StatValue(
                            stringResource(R.string.average_period_30_days),
                            days(average.last),
                            before = days(average.before),
                            trend = trend(
                                average.last?.let(::tenthsOfDays),
                                average.before?.let(::tenthsOfDays),
                                moreIsBetter = true,
                            ),
                        ),
                    ),
                )
            }
            message()
        }
        // The last urge is kept for the row to fade out with.
        var shown by remember { mutableStateOf(urge) }
        if (urge != null) shown = urge
        AnimatedVisibility(urge != null) {
            shown?.let { UrgeRow(it.at, onRelapseAfterUrge) }
        }
        PrimaryButton(
            onClick = onRelapse,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            secondary = true,
            minHeight = 48.dp,
        ) {
            Text(stringResource(R.string.relapse), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun UrgeRow(at: Instant, onRelapse: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 12.dp, top = 8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.urge_at, timeText(LocalContext.current, at)),
            Modifier.weight(1f).widthIn(min = 128.dp).padding(end = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppTextButton(onClick = onRelapse) { Text(stringResource(R.string.had_relapse)) }
    }
}

@Composable
private fun StreakCard(stats: Stats, onCharts: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // With a large font the chart goes under the numbers, which need the whole width then.
    val below = LocalDensity.current.fontScale > 1.3f
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainer,
    ) {
        Box(Modifier.padding(16.dp)) {
            // The flask is as tall as the texts next to it.
            Box(Modifier.matchParentSize()) {
                Flask(flaskLevel(stats.currentStreak, stats.bestStreak))
            }
            val beside = Modifier.fillMaxWidth().padding(start = 68.dp).heightIn(min = 200.dp)
            if (below) {
                Column(beside, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    StreakNumbers(stats, Modifier.fillMaxWidth())
                    RecentPeriods(stats.recentPeriods, onCharts, Modifier.fillMaxWidth().height(160.dp))
                }
            } else {
                Row(
                    beside,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StreakNumbers(stats, Modifier.weight(1.2f))
                    RecentPeriods(stats.recentPeriods, onCharts, Modifier.weight(1f).height(200.dp))
                }
            }
        }
    }
}

@Composable
private fun StreakNumbers(stats: Stats, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val unit = stringResource(R.string.days_unit)
            BigNumber(
                buildAnnotatedString {
                    append(stats.currentStreak.toDays().toString())
                    withStyle(SpanStyle(fontSize = 0.3.em, letterSpacing = 0.em)) { append(unit) }
                },
                96.sp,
            )
            BigNumber(
                buildAnnotatedString { append(hoursMinutes(stats.currentStreak)) },
                36.sp,
                FontWeight.Normal,
            )
        }
        Column(
            Modifier.padding(top = 8.dp).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.best_streak), color = colors.onSurfaceVariant)
            Text(
                stringResource(R.string.days_short, stats.bestStreak.toDays().toString()),
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

/**
 * The lengths of the last periods as bars, the one going on at the right in the strong colour, a dot
 * over the longest of them. Places for periods that are not there yet hold a short stub.
 */
@Composable
private fun RecentPeriods(periods: List<Duration>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val current = LocalExtraColors.current.progress
    val values = periods.map { stringResource(R.string.days_short, it.toDays().toString()) }
    val longest = periods.indices.maxBy { periods[it] }
    val description = stringResource(R.string.recent_periods_description, values.joinToString(), values[longest])
    val label = stringResource(R.string.charts)
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 4.dp)) {
            val slot = size.width / RECENT_PERIODS
            val width = (slot * 0.6f).coerceAtMost(12.dp.toPx())
            val dot = 3.dp.toPx()
            val top = dot * 2 + 6.dp.toPx()
            val room = size.height - top
            val highest = periods.max().toMillis().coerceAtLeast(1)
            val first = RECENT_PERIODS - periods.size
            repeat(RECENT_PERIODS) { place ->
                val index = place - first
                val height = if (index < 0) width else (room * periods[index].toMillis() / highest).coerceAtLeast(width)
                val left = place * slot + (slot - width) / 2
                drawRoundRect(
                    when {
                        index < 0 -> colors.background
                        index == periods.lastIndex -> current
                        else -> colors.secondaryContainer
                    },
                    Offset(left, size.height - height),
                    Size(width, height),
                    CornerRadius(width / 2),
                )
                if (index == longest) {
                    drawCircle(colors.onSurface, dot, Offset(left + width / 2, size.height - height - dot - 4.dp.toPx()))
                }
            }
        }
        // Spoken as a part of the description.
        Text(
            stringResource(R.string.recent_periods),
            Modifier.padding(top = 6.dp).clearAndSetSemantics {},
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

/** One line that shrinks to fit the width. */
@Composable
private fun BigNumber(
    text: AnnotatedString,
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
) {
    val style = MaterialTheme.typography.displayLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = weight,
        lineHeight = 1.1.em,
        letterSpacing = (-0.04).em,
    )
    Text(
        text,
        style = style,
        autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = size),
        softWrap = false,
        maxLines = 1,
    )
}

/** Decoration only: the streak and the best one are written next to it. */
@Composable
private fun Flask(level: Float) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .width(56.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(level).background(LocalExtraColors.current.progress, shape))
    }
}

/** [before] is the value for the same number of days earlier. */
private class StatValue(val label: String, val value: String, val before: String? = null, val trend: Trend? = null)

/** Equal tiles, two in a row; with a large font one, as two would not hold the words. */
@Composable
private fun StatGrid(stats: List<StatValue>) {
    val columns = if (LocalDensity.current.fontScale > 1.3f) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { StatTile(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun StatTile(stat: StatValue, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(stat.label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text(
                stat.value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            stat.before?.let { TrendBadge(it, stat.trend) }
        }
    }
}

/** The arrow shows where the value went, the colour whether that is good, so it reads without colour. */
@Composable
private fun TrendBadge(before: String, trend: Trend?) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalExtraColors.current
    val (background, ink) = when (trend?.good) {
        true -> extra.good to extra.onGood
        false -> colors.secondaryContainer to colors.onSecondaryContainer
        null -> colors.background to colors.onSurfaceVariant
    }
    val description = stringResource(R.string.value_before, before)
    Row(
        modifier = Modifier
            .padding(top = 4.dp)
            .background(background, CircleShape)
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (trend != null) {
            Icon(
                painterResource(if (trend.up) R.drawable.ic_trend_up else R.drawable.ic_trend_down),
                contentDescription = null,
                Modifier.size(16.dp),
                tint = ink,
            )
        }
        Text(before, color = ink, style = MaterialTheme.typography.bodyMedium)
    }
}
