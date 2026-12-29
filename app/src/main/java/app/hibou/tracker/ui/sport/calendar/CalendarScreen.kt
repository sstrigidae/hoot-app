package app.hibou.tracker.ui.sport.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.MILESTONES
import app.hibou.tracker.domain.sport.nextMilestone
import app.hibou.tracker.ui.common.MonthCalendar
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import app.hibou.tracker.ui.sport.addset.UndoDelete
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
            ScreenHeader(stringResource(R.string.calendar), onBack)

            val loaded = data ?: return@Column
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (loaded.days.isNotEmpty()) Achievements(loaded.series, loaded.days.size)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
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
        if (data?.let { offersUndo(editViewModel.deleted, it.days, ZoneId.systemDefault()) } == true) {
            UndoDelete(editViewModel, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** The week series and the milestones of training days: reached filled, the next one with its count. */
@Composable
private fun Achievements(series: Int, days: Int) {
    val colors = MaterialTheme.colorScheme
    val next = nextMilestone(days)
    val reached = stringResource(R.string.milestone_reached)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                pluralStringResource(R.plurals.week_series, series, series),
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MILESTONES.forEach { milestone ->
                    val done = days >= milestone
                    val description = pluralStringResource(R.plurals.days_value, milestone, milestone)
                    Surface(
                        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
                            if (milestone != next) contentDescription = description
                            if (done) stateDescription = reached
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = when {
                            done -> colors.primary
                            milestone == next -> colors.secondaryContainer
                            else -> colors.background
                        },
                        contentColor = when {
                            done -> colors.onPrimary
                            milestone == next -> colors.onSecondaryContainer
                            else -> colors.onSurfaceVariant
                        },
                    ) {
                        Box(Modifier.heightIn(min = 48.dp).padding(4.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (milestone == next) "$days / $milestone" else "$milestone",
                                if (milestone == next) Modifier else Modifier.clearAndSetSemantics {},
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

/** "Back" and the title of a screen. */
@Composable
internal fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = 56.dp).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
        }
        Text(
            title,
            Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
    }
}
