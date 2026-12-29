package app.hibou.tracker.ui.common

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The weeks of a month from Monday to Sunday, with null for the days of other months. */
fun monthWeeks(month: YearMonth): List<List<LocalDate?>> {
    val before = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
    val days = List(before) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    return days.chunked(7).map { week -> week + List(7 - week.size) { null } }
}

/** One month with the [marked] days filled, only they can be tapped, and a dot on the [dotted] days. */
@Composable
fun MonthCalendar(
    month: YearMonth,
    marked: Set<LocalDate>,
    dotted: Set<LocalDate>,
    locale: Locale,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    fun formatter(skeleton: String) =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    val title = formatter("LLLLy").format(month).replaceFirstChar { it.titlecase(locale) }
    val dayDescription = formatter("dMMMM")

    // No room at the sides: the seven days need their 48 dp each.
    Column(modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.previous_month))
            }
            Text(
                title,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = onNext, enabled = canGoNext) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.next_month), Modifier.rotate(180f))
            }
        }
        Row(Modifier.padding(vertical = 8.dp).clearAndSetSemantics {}) {
            DayOfWeek.entries.forEach { day ->
                Text(
                    day.getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                    Modifier.weight(1f),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 8.sp,
                        maxFontSize = MaterialTheme.typography.bodySmall.fontSize,
                    ),
                    softWrap = false,
                    maxLines = 1,
                )
            }
        }
        monthWeeks(month).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f).height(52.dp), contentAlignment = Alignment.Center) {
                        if (date == null) return@Box
                        val on = date in marked
                        val dot = date in dotted
                        val day = dayDescription.format(date)
                        val description = if (dot) stringResource(R.string.calendar_relapse_day, day) else day
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .then(
                                    if (on) {
                                        Modifier
                                            .background(colors.primary)
                                            .clickable(role = Role.Button) { onDay(date) }
                                            .semantics { contentDescription = description }
                                    } else if (dot) {
                                        Modifier.semantics(mergeDescendants = true) { contentDescription = description }
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                date.dayOfMonth.toString(),
                                color = if (on) colors.onPrimary else colors.onSurface,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            )
                            if (dot) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 6.dp)
                                        .size(6.dp)
                                        .background(if (on) colors.onPrimary else colors.onSurfaceVariant, CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
