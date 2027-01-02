package app.hibou.tracker.ui.addiction.stats

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Distributions
import app.hibou.tracker.domain.addiction.HOUR_BLOCK
import app.hibou.tracker.domain.addiction.insights
import app.hibou.tracker.domain.smoothedTrend
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.domain.straightTrend
import app.hibou.tracker.ui.addiction.home.decimalDays
import app.hibou.tracker.ui.addiction.home.tenthsOfDays
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.BarChart
import app.hibou.tracker.ui.common.ChartBar
import app.hibou.tracker.ui.common.MonthCalendar
import app.hibou.tracker.ui.common.TrendCaption
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.theme.LargeCardShape
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The conclusions and charts of one addiction. */
@Composable
fun AddictionChartsScreen(
    onBack: () -> Unit,
    viewModel: AddictionChartsViewModel = viewModel(factory = AddictionChartsViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(stringResource(R.string.charts), onBack)

        val loaded = data ?: return@Column
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Conclusions(loaded)
            RelapseCalendar(loaded, locale)
            Periods(loaded, locale)
            Hours(loaded)
            val weekdays = DayOfWeek.entries.map { day ->
                day.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
            }
            Rows(
                stringResource(R.string.chart_weekdays),
                weekdays.zip(loaded.byWeekday) { day, count -> ChartRow(day, count) },
                empty = stringResource(R.string.chart_needs_relapse).takeIf { loaded.relapses == 0 },
            )
            val percent = NumberFormat.getPercentInstance(locale)
            Rows(
                stringResource(R.string.triggers),
                loaded.triggers.map {
                    val share = percent.format(it.relapses.toDouble() / loaded.relapses)
                    ChartRow(triggerLabel(it.trigger), it.relapses, "${it.relapses} · $share")
                },
                empty = stringResource(R.string.chart_needs_trigger).takeIf { loaded.triggers.isEmpty() },
            )
            Rows(
                stringResource(R.string.chart_streak_days),
                loaded.byStreakDay.map { (day, count) ->
                    ChartRow(stringResource(R.string.days_short, day.toString()), count)
                },
                empty = stringResource(R.string.chart_needs_relapse).takeIf { loaded.relapses == 0 },
            )
            Rows(
                stringResource(R.string.chart_urges),
                listOf(
                    ChartRow(stringResource(R.string.urge_passed), loaded.urgesResisted),
                    ChartRow(stringResource(R.string.urge_relapsed), loaded.urgesRelapsed),
                ),
                empty = stringResource(R.string.chart_needs_urge).takeIf { loaded.urges == 0 },
            )
        }
    }
}

@Composable
private fun Conclusions(data: Distributions) {
    val found = insights(data)
    Card(stringResource(R.string.insights)) {
        if (found == null) {
            Line(stringResource(R.string.insights_after, data.relapses), muted = true)
            return@Card
        }
        found.trigger?.let {
            Line(stringResource(R.string.insight_trigger, triggerLabel(it.trigger), it.relapses, data.relapses))
        }
        val hours = hourRange(found.fromHour, HOUR_BLOCK)
        Line(
            stringResource(
                if (found.namesRisk) R.string.insight_risky_hours else R.string.insight_hours,
                hours,
                found.inHours,
                data.relapses,
            ),
        )
        val day = found.streakDay.toInt()
        val streak = if (day == 0) {
            stringResource(R.string.insight_first_day)
        } else {
            pluralStringResource(R.plurals.insight_after_days, day, day)
        }
        Line(
            stringResource(
                if (found.namesRisk) R.string.insight_risky_day else R.string.insight_day,
                streak,
                found.onStreakDay,
                data.relapses,
            ).replaceFirstChar { it.uppercase() },
        )
    }
}

private fun hourRange(from: Int, length: Int) = "%02d:00–%02d:00".format(Locale.ROOT, from, (from + length) % 24)

/** Opens on the month of the current day, which starts at 4:00. The days are only shown, not tapped. */
@Composable
private fun RelapseCalendar(data: Distributions, locale: Locale) {
    val current = YearMonth.from(dayOf(Instant.now(), ZoneId.systemDefault()))
    var month by rememberSaveable { mutableStateOf(current) }
    Card(stringResource(R.string.calendar)) {
        if (data.relapses == 0) {
            Line(stringResource(R.string.chart_needs_relapse), muted = true)
            return@Card
        }
        MonthCalendar(
            month = month,
            marked = emptySet(),
            dotted = emptySet(),
            counts = data.relapseDays,
            locale = locale,
            canGoNext = month < current,
            onPrevious = { month = month.minusMonths(1) },
            onNext = { month = month.plusMonths(1) },
            onDay = {},
        )
    }
}

/** A bar is as high as the tenth of a day written over it, so equal texts look equal. */
internal fun barDays(length: Duration): Float = (tenthsOfDays(length) / 10).toFloat()

/** The trends are counted from the exact length. */
internal fun trendDays(length: Duration): Double = length.toMillis().toDouble() / Duration.ofDays(1).toMillis()

/** How long each period lasted, the current one outlined. */
@Composable
private fun Periods(data: Distributions, locale: Locale) {
    val title = stringResource(R.string.chart_periods)
    if (data.relapses == 0) {
        Card(title) { Line(stringResource(R.string.chart_needs_relapse), muted = true) }
        return
    }
    val dates = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    val now = Instant.now()
    val current = stringResource(R.string.now)
    val bars = data.periods.map { period ->
        val length = period.duration(now)
        ChartBar(
            value = barDays(length),
            text = decimalDays(length, locale),
            label = period.end?.let { dates.format(it.atZone(ZoneId.systemDefault())) } ?: current,
            outlined = period.end == null,
        )
    }
    val days = data.periods.map { trendDays(it.duration(now)) }
    val longest = bars[days.indices.maxBy { days[it] }]
    val straight = straightTrend(days, bars.last().outlined)
    Card(title, stringResource(R.string.chart_most, longest.label, longest.text)) {
        BarChart(bars, straight = straight, smoothed = smoothedTrend(days, bars.last().outlined))
        TrendCaption(straight, R.string.trend_periods_up, R.string.trend_periods_down)
    }
}

/** All 24 hours side by side, so that the whole day is seen at once. */
@Composable
private fun Hours(data: Distributions) {
    val title = stringResource(R.string.chart_hours)
    val highest = data.byHour.max()
    if (highest == 0) {
        Card(title) { Line(stringResource(R.string.chart_needs_relapse), muted = true) }
        return
    }
    // Of equal hours the earliest one.
    val most = stringResource(R.string.chart_most, hourRange(data.byHour.indexOf(highest), 1), highest.toString())
    val bar = LocalExtraColors.current.bar
    val track = LocalExtraColors.current.track
    Card(title, most) {
        Line(most, muted = true)
        Canvas(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).height(96.dp)
                .clearAndSetSemantics {},
        ) {
            val slot = size.width / data.byHour.size
            val width = slot * 0.7f
            val stub = 3.dp.toPx()
            data.byHour.forEachIndexed { hour, count ->
                val height = if (count == 0) stub else (size.height * count / highest).coerceAtLeast(stub)
                drawRoundRect(
                    if (count == 0) track else bar,
                    Offset(hour * slot + (slot - width) / 2, size.height - height),
                    Size(width, height),
                    CornerRadius(width / 2),
                )
            }
        }
        Row(Modifier.padding(horizontal = 20.dp).clearAndSetSemantics {}) {
            listOf("00", "06", "12", "18").forEach {
                Text(
                    it,
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private class ChartRow(val label: String, val count: Int, val text: String = count.toString())

/** Counts as horizontal bars, the longest one full. */
@Composable
private fun Rows(title: String, rows: List<ChartRow>, empty: String?) {
    val most = rows.maxByOrNull { it.count }?.takeIf { empty == null && it.count > 0 }
    Card(title, most?.let { stringResource(R.string.chart_most, it.label, it.text) }) {
        if (empty != null) {
            Line(empty, muted = true)
            return@Card
        }
        rows.forEach { row ->
            Column(
                Modifier.semantics(mergeDescendants = true) {}.padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row {
                    Text(row.label, Modifier.weight(1f).padding(end = 12.dp))
                    Text(row.text)
                }
                Box(
                    Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                        .background(LocalExtraColors.current.track),
                ) {
                    if (row.count > 0) {
                        Box(
                            Modifier.fillMaxWidth(row.count / most!!.count.toFloat()).fillMaxHeight()
                                .background(LocalExtraColors.current.bar, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

/** [description] is what a screen reader hears after the title, for a chart its largest value. */
@Composable
private fun Card(title: String, description: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().shelf(LargeCardShape),
        shape = LargeCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(
                title,
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp).semantics {
                    heading()
                    if (description != null) contentDescription = "$title. $description"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}

@Composable
private fun Line(text: String, muted: Boolean = false) {
    Text(
        text,
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    )
}
