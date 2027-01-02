package app.hibou.tracker.ui.common

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.ui.theme.LargeCardShape
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Date

/** The date with the year and the time, in 12 or 24 hours as the phone is set. */
internal fun momentText(context: Context, moment: Instant): String {
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(context.resources.configuration.locales[0])
    return "${date.format(moment.atZone(ZoneId.systemDefault()))}, ${timeText(context, moment)}"
}

/** Like [momentText] without the year. */
internal fun shortMomentText(context: Context, moment: Instant): String {
    val locale = context.resources.configuration.locales[0]
    val date = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    return "${date.format(moment.atZone(ZoneId.systemDefault()))}, ${timeText(context, moment)}"
}

internal fun timeText(context: Context, moment: Instant): String =
    DateFormat.getTimeFormat(context).format(Date.from(moment))

/** The moment of a local time on the day that the date picker gives as UTC midnight [dateMillis]. */
internal fun pickedMoment(dateMillis: Long, hour: Int, minute: Int, zone: ZoneId): Instant =
    Instant.ofEpochMilli(dateMillis).atZone(ZoneOffset.UTC).toLocalDate()
        .atTime(hour, minute)
        .atZone(zone)
        .toInstant()

/** The picker drops the seconds, so confirming it unchanged must not move the time. */
internal fun isSameMinute(picked: Instant, shown: Instant) = picked == shown.truncatedTo(ChronoUnit.MINUTES)

/** What the "Now" button of the picker gives. */
internal fun nowMoment(clock: Clock): Instant = clock.instant()

/**
 * The new time of a saved record after [picked], or null while it keeps its [original] one.
 * [chosen] is what was picked before.
 */
internal fun changedMoment(picked: Instant, chosen: Instant?, original: Instant): Instant? = when {
    isSameMinute(picked, chosen ?: original) -> chosen
    isSameMinute(picked, original) -> null
    else -> picked
}

/** A card with a moment that is changed by a tap. */
@Composable
fun MomentRow(label: String, value: String, onClick: () -> Unit) {
    val shape = groupShape(first = true, last = true)
    Surface(
        modifier = Modifier.fillMaxWidth().shelf(shape, 2.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** From 1970, as in the import of CSV, up to [today]. The date picker counts days as UTC midnights. */
@OptIn(ExperimentalMaterial3Api::class)
internal class PastDates(private val today: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) =
        utcTimeMillis in 0..today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    override fun isSelectableYear(year: Int) = year in 1970..today.year
}

/** The date and then the time, both starting at [initial]. "Now" picks the moment of [clock] from either of them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentPicker(
    initial: Instant,
    onPick: (Instant) -> Unit,
    onDismiss: () -> Unit,
    clock: Clock = Clock.systemUTC(),
) {
    val local = initial.atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    val date = rememberDatePickerState(
        initialSelectedDateMillis = local.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        // A restored copy can have a time outside the selectable years, and the picker must still open on it.
        yearRange = minOf(1970, local.year)..maxOf(today.year, local.year),
        selectableDates = PastDates(today),
    )
    val time = rememberTimePickerState(local.hour, local.minute)
    var dateChosen by rememberSaveable { mutableStateOf(false) }
    // The whole row of actions, because the dialogs align their buttons to the end and "Now" goes to the start.
    val actions: @Composable (ok: @Composable () -> Unit) -> Unit = { ok ->
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(Modifier.weight(1f)) {
                AppTextButton(onClick = { onPick(nowMoment(clock)) }) { Text(stringResource(R.string.now)) }
            }
            Row {
                AppTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                ok()
            }
        }
    }

    if (!dateChosen) {
        DatePickerDialog(
            shape = LargeCardShape,
            onDismissRequest = onDismiss,
            confirmButton = {
                actions {
                    AppTextButton(onClick = { dateChosen = true }, enabled = date.selectedDateMillis != null) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            },
        ) {
            DatePicker(date, Modifier.verticalScroll(rememberScrollState()))
        }
    } else {
        AlertDialog(
            shape = LargeCardShape,
            onDismissRequest = onDismiss,
            confirmButton = {
                actions {
                    AppTextButton(
                        onClick = {
                            date.selectedDateMillis?.let {
                                onPick(pickedMoment(it, time.hour, time.minute, ZoneId.systemDefault()))
                            }
                        },
                    ) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            },
            text = {
                // The horizontal layout of landscape does not fit a dialog.
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TimePicker(time, layoutType = TimePickerLayoutType.Vertical)
                }
            },
        )
    }
}
