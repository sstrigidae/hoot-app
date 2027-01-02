package app.hibou.tracker.ui.sport.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.MILESTONES
import app.hibou.tracker.domain.sport.nextMilestone
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.MonthCalendar
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import app.hibou.tracker.ui.sport.addset.UndoDelete
import app.hibou.tracker.ui.theme.LargeCardShape
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.time.LocalDate
import java.time.ZoneId

/** The month grid with the training days. */
@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onDay: (LocalDate) -> Unit,
    viewModel: CalendarViewModel = viewModel(factory = CalendarViewModel.Factory),
    /** Shared with the day screen, which leaves its undo here. Ends with this screen. */
    editViewModel: EditSetViewModel = viewModel(factory = EditSetViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            BackBar(stringResource(R.string.calendar), onBack)

            val loaded = data ?: return@Column
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (loaded.days.isNotEmpty()) Achievements(loaded.series, loaded.days.size)
                Surface(
                    modifier = Modifier.fillMaxWidth().shelf(LargeCardShape),
                    shape = LargeCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    MonthCalendar(
                        month = loaded.month,
                        marked = loaded.days,
                        dotted = loaded.relapseDays,
                        locale = locale,
                        canGoNext = loaded.canGoNext,
                        onPrevious = { viewModel.shiftMonth(-1) },
                        onNext = { viewModel.shiftMonth(1) },
                        onDay = { date ->
                            editViewModel.forget()
                            onDay(date)
                        },
                    )
                }
                if (loaded.days.isEmpty()) {
                    Text(
                        stringResource(R.string.calendar_empty),
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        UndoDelete(
            editViewModel,
            Modifier.align(Alignment.BottomCenter),
            offered = data?.let { offersUndo(editViewModel.deleted, it.days, ZoneId.systemDefault()) } == true,
        )
    }
}

/** The week series and the milestones of training days: reached filled, the next one outlined with its count. */
@Composable
private fun Achievements(series: Int, days: Int) {
    val colors = MaterialTheme.colorScheme
    val next = nextMilestone(days)
    val extra = LocalExtraColors.current
    val reached = stringResource(R.string.milestone_reached)
    val count = next?.let { stringResource(R.string.milestone_count, days, it) }.orEmpty()
    // No pill is narrower than the counter, so at a large font they move to more rows instead of breaking it.
    val countStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val countWidth = with(LocalDensity.current) { measurer.measure(count, countStyle).size.width.toDp() } + 8.dp
    Surface(
        modifier = Modifier.fillMaxWidth().shelf(LargeCardShape),
        shape = LargeCardShape,
        color = colors.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                pluralStringResource(R.plurals.week_series, series, series),
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.training_days),
                    Modifier.padding(horizontal = 4.dp),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MILESTONES.forEach { milestone ->
                        val done = days >= milestone
                        val description = if (milestone == next) {
                            stringResource(R.string.training_days_count, count)
                        } else {
                            pluralStringResource(R.plurals.days_value, milestone, milestone)
                        }
                        Surface(
                            modifier = Modifier.weight(1f).widthIn(min = countWidth).semantics(mergeDescendants = true) {
                                contentDescription = description
                                if (done) stateDescription = reached
                            },
                            shape = RoundedCornerShape(24.dp),
                            color = when {
                                done -> colors.secondaryContainer
                                milestone == next -> Color.Transparent
                                else -> extra.surface2
                            },
                            contentColor = when {
                                done -> colors.onSecondaryContainer
                                milestone == next -> colors.onSurface
                                else -> colors.onSurfaceVariant
                            },
                            border = BorderStroke(2.dp, extra.fill).takeIf { milestone == next },
                        ) {
                            Box(Modifier.heightIn(min = 48.dp).padding(4.dp), contentAlignment = Alignment.Center) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (done) {
                                        Icon(
                                            painterResource(R.drawable.ic_check),
                                            contentDescription = null,
                                            Modifier.size(14.dp),
                                        )
                                    }
                                    Text(
                                        if (milestone == next) count else "$milestone",
                                        Modifier.clearAndSetSemantics {},
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
