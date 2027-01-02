package app.hibou.tracker.ui.addiction.home

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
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
import app.hibou.tracker.domain.smoothedTrend
import app.hibou.tracker.ui.addiction.addictionName
import app.hibou.tracker.ui.addiction.addictionOwl
import app.hibou.tracker.ui.addiction.owlBody
import app.hibou.tracker.ui.addiction.journey.JourneyCard
import app.hibou.tracker.ui.addiction.journey.PATH_WIDTH
import app.hibou.tracker.ui.addiction.relapse.RelapseQuestion
import app.hibou.tracker.ui.addiction.relapse.RelapseRefused
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.OwlTitle
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.SnackbarMotion
import app.hibou.tracker.ui.common.UndoSnackbar
import app.hibou.tracker.ui.common.bottomFade
import app.hibou.tracker.ui.common.drawTrend
import app.hibou.tracker.ui.common.seam
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.common.timeText
import app.hibou.tracker.ui.settings.DataErrorDialog
import app.hibou.tracker.ui.settings.DataSnackbar
import app.hibou.tracker.ui.settings.DataViewModel
import app.hibou.tracker.ui.settings.rememberAddictionImport
import app.hibou.tracker.ui.theme.LargeCardShape
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    /** Height of the floating bar that covers the bottom of the screen. */
    bottomBar: Dp,
    /** Whether the screen stands still, not sliding with the tabs. The owl moves only then. */
    resting: Boolean,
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
                OwlTitle(addictionOwl(current?.addiction?.preset, current?.addiction?.owlColor)) {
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
                path = { modifier ->
                    val addiction = current.addiction
                    JourneyCard(
                        addiction.id,
                        current.stats.periodStart,
                        current.stats.currentStreak,
                        current.stats.record,
                        addictionOwl(addiction.preset, addiction.owlColor),
                        owlBody(addiction.preset, addiction.owlColor, isSystemInDarkTheme()),
                        resting,
                        current.journeyShown,
                        load = { viewModel.journeyShown(addiction.id) },
                        save = { viewModel.setJourneyShown(addiction.id, it) },
                        modifier,
                    )
                },
                current.urge,
                bottomBar,
                onRelapse = viewModel::askRelapse,
                onUrgePassed = viewModel::urgePassed,
                onCharts = { onCharts(current.addiction.id) },
            ) {
                SnackbarMotion(viewModel.discarded != null) {
                    UndoSnackbar(R.string.urge_not_recorded, viewModel::restoreUrge)
                }
                if (viewModel.discarded == null) DataSnackbar(dataViewModel)
            }
        }
    }

    if (viewModel.asking != null) {
        RelapseQuestion(current?.relapseTimes.orEmpty(), viewModel::confirmRelapse, viewModel::cancelRelapse)
    }
    viewModel.error?.let { RelapseRefused(it, viewModel::errorShown) }
    DataErrorDialog(dataViewModel)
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
    /** The owl's journey, as large as it is made. */
    path: @Composable (Modifier) -> Unit,
    /** The urge to ask about, if any. */
    urge: Urge?,
    bottomBar: Dp,
    /** With the urge it answers, if it is recorded from there. */
    onRelapse: (Urge?) -> Unit,
    onUrgePassed: (Urge) -> Unit,
    onCharts: () -> Unit,
    /** Shown over the list, just above the rows under it. */
    message: @Composable () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val average = stats.averagePeriod30Days
    val taps = stats.tapsPerRelapseDay

    @Composable
    fun days(duration: Duration?) =
        if (duration == null) NO_VALUE else stringResource(R.string.days_short, decimalDays(duration, locale))

    Column(Modifier.fillMaxSize().padding(bottom = bottomBar)) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier
                    .fillMaxSize()
                    .bottomFade()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StreakCard(stats, path, onCharts)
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
                    wide = StatValue(
                        stringResource(R.string.taps_per_relapse_day_30_days),
                        oneDecimal(taps.last, locale),
                        before = oneDecimal(taps.before, locale),
                        trend = trend(taps.last?.let(::tenths), taps.before?.let(::tenths), moreIsBetter = false),
                    ),
                )
            }
            message()
        }
        // The last urge is kept for the row to fade out with.
        var shown by remember { mutableStateOf(urge) }
        if (urge != null) shown = urge
        AnimatedVisibility(urge != null) {
            shown?.let { UrgeRow(it.at, onPassed = { onUrgePassed(it) }, onRelapse = { onRelapse(it) }) }
        }
        PrimaryButton(
            onClick = { onRelapse(null) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            secondary = true,
        ) {
            Text(stringResource(R.string.relapse), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun UrgeRow(at: Instant, onPassed: () -> Unit, onRelapse: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 12.dp, top = 8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.urge_question, timeText(LocalContext.current, at)),
            Modifier.weight(1f).widthIn(min = 128.dp).padding(end = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Together, so that both go under the text when they do not fit next to it.
        FlowRow {
            AppTextButton(onClick = onPassed) { Text(stringResource(R.string.urge_passed)) }
            AppTextButton(onClick = onRelapse) { Text(stringResource(R.string.urge_relapsed)) }
        }
    }
}

/** The owl's journey at the left, the numbers and the last periods at the right (design A7.2). */
@Composable
private fun StreakCard(stats: Stats, path: @Composable (Modifier) -> Unit, onCharts: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().shelf(LargeCardShape),
        shape = LargeCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(Modifier.seam()) {
            path(Modifier.matchParentSize())
            // At least 290 dp together with the padding.
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = (PATH_WIDTH + 6).dp, top = 18.dp, end = 16.dp, bottom = 18.dp)
                    .heightIn(min = 254.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                StreakNumbers(stats)
                RecentPeriods(stats.recentPeriods, onCharts)
            }
        }
    }
}

@Composable
private fun StreakNumbers(stats: Stats) {
    val colors = MaterialTheme.colorScheme
    val current = stats.currentStreak.toDays().toInt()
    val best = stats.bestStreak.toDays().toInt()
    val description = stringResource(
        R.string.streak_description,
        pluralStringResource(R.plurals.days_value, current, current),
        pluralStringResource(R.plurals.days_value, best, best),
    )
    val label = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp, color = colors.onSurfaceVariant)
    val newRecord = stats.record != null && stats.currentStreak > stats.record
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.End,
    ) {
        Text(stringResource(R.string.without_relapse), style = label, textAlign = TextAlign.End)
        val unit = stringResource(R.string.days_unit)
        BigNumber(
            buildAnnotatedString {
                append(current.toString())
                withStyle(SpanStyle(fontSize = (32f / 104).em, letterSpacing = 0.em)) { append(unit) }
            },
            104.sp,
            // A line height has no effect on a single line, and the one of the font would push the numbers
            // apart. It is cut to 0.9 of the size the text has shrunk to, the font's own being 1.28.
            modifier = Modifier.layout { measurable, constraints ->
                val text = measurable.measure(constraints)
                val height = (text.height * 0.9f / 1.28f).roundToInt()
                layout(text.width, height) { text.place(0, (height - text.height) / 2) }
            },
        )
        BigNumber(
            buildAnnotatedString { append(hoursMinutes(stats.currentStreak)) },
            30.sp,
            weight = FontWeight.Normal,
        )
        // Two texts, so that a large font breaks the line between the words only.
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        ) {
            val days = stringResource(R.string.journey_days, best)
            Text(
                stringResource(R.string.best_streak),
                style = label,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 14.sp),
                softWrap = false,
                maxLines = 1,
            )
            Text(if (newRecord) stringResource(R.string.best_streak_new, days) else days, style = label)
        }
    }
}

/**
 * The lengths of the last periods as bars, the one going on at the right in the strong colour, a dot
 * over the longest of them and a smoothed trend. Places for periods that are not there yet hold a short stub.
 */
@Composable
private fun RecentPeriods(periods: List<Duration>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalExtraColors.current
    val values = periods.map { stringResource(R.string.days_short, it.toDays().toString()) }
    val longest = periods.indices.maxBy { periods[it] }
    val description = stringResource(R.string.recent_periods_description, values.joinToString(), values[longest])
    val trend = smoothedTrend(periods.map { it.toMillis().toDouble() }, lastUnfinished = true)
    val label = stringResource(R.string.charts)
    Column(
        // The padding of the touch target sticks out, so the chart stays in line with the numbers.
        modifier
            .offset(x = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.End,
    ) {
        // Bars 6 dp wide every 11 dp, up to 70 dp high, with room for the dot above.
        Canvas(Modifier.size((RECENT_PERIODS * 11 - 5).dp, 80.dp)) {
            val slot = 11.dp.toPx()
            val width = 6.dp.toPx()
            val dot = 2.5.dp.toPx()
            val room = 70.dp.toPx()
            val highest = periods.max().toMillis().coerceAtLeast(1)
            val first = RECENT_PERIODS - periods.size
            repeat(RECENT_PERIODS) { place ->
                val index = place - first
                val height = if (index < 0) width else (room * periods[index].toMillis() / highest).coerceAtLeast(width)
                val left = place * slot
                drawRoundRect(
                    when {
                        index < 0 -> colors.background
                        index == periods.lastIndex -> extra.fill
                        else -> colors.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    Offset(left, size.height - height),
                    Size(width, height),
                    CornerRadius(width / 2),
                )
                if (index == longest) {
                    drawCircle(colors.onSurface, dot, Offset(left + width / 2, size.height - height - dot - 4.dp.toPx()))
                }
            }
            trend?.let {
                drawTrend(it, colors.onSurface, dashed = false) { index, value ->
                    Offset((first + index) * slot + width / 2, size.height - room * value / highest)
                }
            }
        }
        // Spoken as a part of the description. A text for each word, which shrinks rather than breaks.
        FlowRow(
            Modifier.padding(top = 4.dp).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        ) {
            val style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp, color = colors.onSurfaceVariant)
            stringResource(R.string.recent_periods).split(' ').forEach {
                Text(
                    it,
                    style = style,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 14.sp),
                    softWrap = false,
                    maxLines = 1,
                )
            }
        }
    }
}

/** One line that shrinks to fit the width. */
@Composable
private fun BigNumber(
    text: AnnotatedString,
    size: TextUnit,
    modifier: Modifier = Modifier,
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
        modifier,
        style = style,
        autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = size),
        softWrap = false,
        maxLines = 1,
    )
}

/** [before] is the value for the same number of days earlier. */
private class StatValue(val label: String, val value: String, val before: String? = null, val trend: Trend? = null)

/**
 * Equal tiles, two in a row; with a large font one, as two would not hold the words. The [wide] one is
 * under them on a row of its own.
 */
@Composable
private fun StatGrid(stats: List<StatValue>, wide: StatValue) {
    val columns = if (LocalDensity.current.fontScale > 1.3f) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { StatTile(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        StatTile(wide, Modifier.fillMaxWidth())
    }
}

@Composable
private fun StatTile(stat: StatValue, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {}.shelf(MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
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
        false -> extra.warn to extra.onWarn
        null -> extra.surface2 to colors.onSurfaceVariant
    }
    val description = stringResource(R.string.value_before, before)
    Row(
        modifier = Modifier
            .padding(top = 4.dp)
            .heightIn(min = 26.dp)
            .background(background, RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp)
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
        Text(before, color = ink, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp))
    }
}
