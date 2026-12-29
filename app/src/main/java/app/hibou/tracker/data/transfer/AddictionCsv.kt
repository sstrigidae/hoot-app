package app.hibou.tracker.data.transfer

import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.relapseTimeError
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
        var end = endTime.toInstant()
        // An hour that the clock shows twice is read as the first one, unless that puts the end too early.
        if (end <= start) end = endTime.withLaterOffsetAtOverlap().toInstant()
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

private fun time(text: String, zone: ZoneId): ZonedDateTime? = try {
    LocalDateTime.parse(text, CSV_TIME).atZone(zone)
} catch (_: DateTimeParseException) {
    null
}
