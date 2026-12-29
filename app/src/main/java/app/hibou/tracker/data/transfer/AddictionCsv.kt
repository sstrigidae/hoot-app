package app.hibou.tracker.data.transfer

import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.History
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.relapseTimeError
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException

private val COLUMNS = listOf("addiction", "reset", "start", "end", "days", "notes")
private const val TRIGGERS = "triggers"

/** One relapse of a file, at [end]. */
data class AddictionCsvRow(
    val addiction: String,
    val start: Instant,
    val end: Instant,
    val note: String?,
    val triggers: List<String>,
)

enum class CsvError { NO_HEADER, QUOTES, COLUMNS, EMPTY_NAME, DATE, END_NOT_AFTER_START, END_IN_FUTURE }

sealed interface AddictionCsv {
    data class Valid(val rows: List<AddictionCsvRow>) : AddictionCsv

    data class Invalid(val line: Int, val error: CsvError) : AddictionCsv
}

/** Every row of the file, or its first error. Times are local to [zone]. */
fun parseAddictionCsv(text: String, zone: ZoneId, now: Instant): AddictionCsv {
    val records = parseCsv(text)
    val header = records.firstOrNull()?.fields
    if (header != COLUMNS && header != COLUMNS + TRIGGERS) {
        return AddictionCsv.Invalid(records.firstOrNull()?.line ?: 1, CsvError.NO_HEADER)
    }
    val rows = records.drop(1).map { (line, fields) ->
        fun invalid(error: CsvError) = AddictionCsv.Invalid(line, error)

        if (fields == null) return invalid(CsvError.QUOTES)
        if (fields.size != header.size) return invalid(CsvError.COLUMNS)
        val name = fields[0].trim()
        if (name.isEmpty()) return invalid(CsvError.EMPTY_NAME)
        val start = time(fields[2], zone)?.toInstant() ?: return invalid(CsvError.DATE)
        val endTime = time(fields[3], zone) ?: return invalid(CsvError.DATE)
        val end = endInstant(endTime, start)
        when (relapseTimeError(end, start, emptyList(), now)) {
            is RelapseTimeError.NotAfterStart -> return invalid(CsvError.END_NOT_AFTER_START)
            RelapseTimeError.InFuture -> return invalid(CsvError.END_IN_FUTURE)
            RelapseTimeError.Taken, null -> Unit
        }
        // A name of a trigger has neither of these characters.
        val triggers = fields.getOrElse(COLUMNS.size) { "" }.split(';', '\r', '\n')
            .map(String::trim).filter(String::isNotEmpty)
        AddictionCsvRow(name, start, end, fields[5].trim().ifEmpty { null }, triggers)
    }
    return AddictionCsv.Valid(rows)
}

/**
 * Every relapse of an addiction as one row, from the oldest. The period still going has none. [builtinNames]
 * are the starting triggers in the language on the screen.
 */
fun addictionCsv(name: String, history: History, builtinNames: Map<BuiltinTrigger, String>, zone: ZoneId): String {
    val triggerNames = history.triggers.associate { it.id to (it.name ?: builtinNames.getValue(it.builtin!!)) }
    val relapses = history.entries.filterIsInstance<HistoryEntry.OfRelapse>().asReversed()
    val rows = relapses.mapIndexed { index, entry ->
        val at = entry.relapse.at
        val start = relapses.getOrNull(index - 1)?.at ?: history.startAt
        val end = at.atZone(zone).toLocalDateTime()
        var startText = start.atZone(zone).toLocalDateTime()
        // In the second pass of a repeated hour the end is read right only with a start that is not before it
        // by the clock. Only the earliest start is imported, so that one always stays as it is.
        if (index > 0 && endInstant(end.atZone(zone), startText.atZone(zone).toInstant()) != at) startText = end
        csvLine(
            listOf(
                name,
                "Reset #${index + 1}",
                CSV_TIME.format(startText),
                CSV_TIME.format(end),
                BigDecimal.valueOf(entry.period.seconds)
                    .divide(BigDecimal.valueOf(Duration.ofDays(1).seconds), 2, RoundingMode.HALF_UP)
                    .stripTrailingZeros().toPlainString(),
                entry.relapse.note.orEmpty(),
                entry.triggerIds.sorted().joinToString(";") { triggerNames.getValue(it) },
            ),
        )
    }
    return BOM + csvLine(COLUMNS + TRIGGERS) + rows.joinToString("")
}

/** An hour that the clock shows twice is read as the first one, unless that puts the end too early. */
private fun endInstant(end: ZonedDateTime, start: Instant): Instant =
    end.toInstant().takeIf { it > start } ?: end.withLaterOffsetAtOverlap().toInstant()

private fun time(text: String, zone: ZoneId): ZonedDateTime? = try {
    LocalDateTime.parse(text, CSV_TIME).atZone(zone)
} catch (_: DateTimeParseException) {
    null
}
