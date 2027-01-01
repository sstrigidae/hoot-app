package app.hibou.tracker.ui.sport.today

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.ui.common.NameWithSubtitle
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.sport.setValue
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The [date] with the parts of [skeleton], and with the year once it is not the current one. */
internal fun dateText(skeleton: String, date: LocalDate, locale: Locale, today: LocalDate): String {
    val parts = if (date.year == today.year) skeleton else skeleton + "yyyy"
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale).format(date)
}

/** "Tuesday 27 December". */
internal fun dayTitle(date: LocalDate, locale: Locale, today: LocalDate): String =
    dateText("EEEEdMMMM", date, locale, today).replaceFirstChar { it.titlecase(locale) }

/** A day in a feed of workouts: a date header and read-only rows. A tap anywhere opens the day. */
internal fun LazyListScope.workoutDay(day: WorkoutDay, locale: Locale, onDay: (LocalDate) -> Unit) {
    item {
        val duration = stringResource(R.string.minutes_value, day.minutes)
        Text(
            stringResource(R.string.date_with_duration, dayTitle(day.date, locale, LocalDate.now()), duration),
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { onDay(day.date) }
                .padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 8.dp)
                .semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
    }
    items(day.exercises.size) { index ->
        PastExerciseRow(
            day.exercises[index],
            locale,
            first = index == 0,
            last = index == day.exercises.lastIndex,
            onClick = { onDay(day.date) },
        )
    }
}

@Composable
private fun PastExerciseRow(
    group: TodayExercise,
    locale: Locale,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
) {
    val seconds = stringResource(R.string.seconds_value)
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (last) 0.dp else 3.dp)
            .shelf(groupShape(first, last), 2.dp)
            .semantics { role = Role.Button },
        shape = groupShape(first, last),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            NameWithSubtitle(
                AnnotatedString(group.exercise.name(locale.language)),
                group.exercise.englishSubtitle(locale.language)?.let(::AnnotatedString),
            )
            // One text for each set, so that a line never breaks inside a value.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                group.sets.forEach {
                    Text(
                        setValue(group.exercise.type, it, locale, seconds),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}
