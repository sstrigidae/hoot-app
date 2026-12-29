package app.hibou.tracker.data.transfer

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/** Local time. Strict, so that 30 February is an error and not another day. */
internal val CSV_TIME: DateTimeFormatter =
    DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)

/** Null if it is not a time or its year is not from 1970 to 9999. */
internal fun time(text: String, zone: ZoneId): ZonedDateTime? = try {
    LocalDateTime.parse(text, CSV_TIME).takeIf { it.year in 1970..9999 }?.atZone(zone)
} catch (_: DateTimeParseException) {
    null
}

/** Without it Excel does not read Cyrillic in a UTF-8 file. */
internal const val BOM = "\uFEFF"

/** One line of CSV by RFC 4180: quotes only where the field needs them. */
fun csvLine(fields: List<String>): String = fields.joinToString(",", postfix = "\r\n") { field ->
    if (field.any { it in ",\"\r\n" }) "\"${field.replace("\"", "\"\"")}\"" else field
}

/** [line] is where the record starts in the file, from 1. [fields] is null if its quotes are broken. */
data class CsvRecord(val line: Int, val fields: List<String>?)

/** Reads RFC 4180 with any line breaks and an optional BOM. Skips empty lines, stops at broken quotes. */
fun parseCsv(text: String): List<CsvRecord> {
    val records = mutableListOf<CsvRecord>()
    var line = 1
    var i = if (text.startsWith('\uFEFF')) 1 else 0

    /** Moves past a line break, if there is one here. */
    fun skipLineBreak() {
        if (text.startsWith("\r\n", i)) i += 2 else if (i < text.length && text[i] in "\r\n") i++ else return
        line++
    }

    while (i < text.length) {
        if (text[i] in "\r\n") {
            skipLineBreak()
            continue
        }
        val start = line
        val fields = mutableListOf<String>()
        while (true) {
            val field = StringBuilder()
            if (i < text.length && text[i] == '"') {
                i++
                while (i < text.length && (text[i] != '"' || text.startsWith("\"\"", i))) {
                    val from = i
                    if (text[i] == '"') i += 2 else if (text[i] in "\r\n") skipLineBreak() else i++
                    field.append(if (text[from] == '"') "\"" else text.substring(from, i))
                }
                val closed = i < text.length
                i++
                if (!closed || (i < text.length && text[i] !in ",\r\n")) return records + CsvRecord(start, null)
            } else {
                while (i < text.length && text[i] !in ",\r\n") field.append(text[i++])
            }
            fields += field.toString()
            if (i < text.length && text[i] == ',') i++ else break
        }
        records += CsvRecord(start, fields)
        skipLineBreak()
    }
    return records
}
