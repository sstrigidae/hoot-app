package app.hibou.tracker.data.transfer

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

private const val HEADER = "addiction,reset,start,end,days,notes"
private const val GOOD = "Example,Reset #1,2020-01-01 08:00:00,2020-01-03 20:00:00,2.5,"

class AddictionCsvTest {
    private val zone = ZoneId.of("Europe/Kyiv")
    private val now = Instant.parse("2020-02-01T00:00:00Z")

    private fun parse(vararg lines: String, lineBreak: String = "\n") =
        parseAddictionCsv(lines.joinToString(lineBreak), zone, now)

    private fun rows(vararg lines: String, lineBreak: String = "\n") =
        (parse(*lines, lineBreak = lineBreak) as AddictionCsv.Valid).rows

    private fun row(note: String? = null, triggers: List<String> = emptyList()) = AddictionCsvRow(
        "Example", Instant.parse("2020-01-01T06:00:00Z"), Instant.parse("2020-01-03T18:00:00Z"), note, triggers,
    )

    private fun assertInvalid(line: Int, error: CsvError, csv: AddictionCsv) =
        assertEquals(AddictionCsv.Invalid(line, error), csv)

    @Test
    fun aRowIsReadWithAndWithoutTriggers() {
        assertEquals(listOf(row()), rows(HEADER, GOOD))
        assertEquals(listOf(row()), rows("$HEADER,triggers", "$GOOD,"))
        assertEquals(
            listOf(row("text", listOf("stress", "my own"))),
            rows("$HEADER,triggers", "${GOOD}text,stress; my own;"),
        )
    }

    @Test
    fun aQuotedTextKeepsCommasQuotesAndLineBreaks() {
        assertEquals(
            listOf(row("one, \"two\"\nthree"), row()),
            rows(HEADER, "$GOOD\"one, \"\"two\"\"", "three\"", GOOD),
        )
    }

    @Test
    fun aBomWindowsLineBreaksAndEmptyLinesAreFine() {
        assertEquals(
            listOf(row("one\r\ntwo"), row()),
            rows("\uFEFF$HEADER", "$GOOD\"one", "two\"", "", GOOD, "", lineBreak = "\r\n"),
        )
    }

    @Test
    fun aFileWithOnlyTheHeaderHasNoRows() = assertEquals(emptyList<AddictionCsvRow>(), rows(HEADER))

    @Test
    fun theHeaderIsRequired() {
        assertInvalid(1, CsvError.NO_HEADER, parse(""))
        assertInvalid(1, CsvError.NO_HEADER, parse(GOOD))
        assertInvalid(1, CsvError.NO_HEADER, parse("$HEADER,other", "$GOOD,"))
    }

    @Test
    fun everyErrorHasItsLine() {
        val rows = mapOf(
            "$GOOD,extra" to CsvError.COLUMNS,
            "Example,Reset #1,2020-01-01 08:00:00" to CsvError.COLUMNS,
            " ,,2020-01-01 08:00:00,2020-01-03 20:00:00,," to CsvError.EMPTY_NAME,
            "Example,,2020-01-01,2020-01-03 20:00:00,," to CsvError.DATE,
            "Example,,2020-01-01 08:00:00,2020-01-32 20:00:00,," to CsvError.DATE,
            "Example,,2019-01-01 08:00:00,2019-02-30 20:00:00,," to CsvError.DATE,
            "Example,,2020-01-01 08:00:00,,," to CsvError.DATE,
            "Example,,2020-01-01 08:00:00,2020-01-01 08:00:00,," to CsvError.END_NOT_AFTER_START,
            "Example,,2020-01-01 08:00:00,2020-02-01 02:00:01,," to CsvError.END_IN_FUTURE,
            "$GOOD\"not closed" to CsvError.QUOTES,
            "$GOOD\"closed\" too early" to CsvError.QUOTES,
        )
        for ((row, error) in rows) {
            assertInvalid(3, error, parse(HEADER, GOOD, row))
            // The second record takes lines 2 to 4.
            assertInvalid(5, error, parse(HEADER, "$GOOD\"one", "two", "three\"", row))
            assertInvalid(5, error, parse(HEADER, "$GOOD\"one", "two", "three\"", row, lineBreak = "\r\n"))
        }
    }

    @Test
    fun yearsOutside1970To9999AreRefused() {
        for (time in listOf("1969-12-31 23:59:59", "-2020-01-01 08:00:00", "+10000-01-01 08:00:00")) {
            assertInvalid(3, CsvError.DATE, parse(HEADER, GOOD, "Example,,$time,2020-01-03 20:00:00,,"))
            assertInvalid(3, CsvError.DATE, parse(HEADER, GOOD, "Example,,2020-01-01 08:00:00,$time,,"))
        }
        assertEquals(1, rows(HEADER, "Example,,1970-01-01 00:00:00,2020-01-03 20:00:00,,").size)
    }

    @Test
    fun theFirstErrorIsShown() =
        assertInvalid(2, CsvError.COLUMNS, parse(HEADER, "Example", "$GOOD\"not closed"))

    @Test
    fun anEndInTheRepeatedHourIsTheSecondOneOnlyIfTheFirstIsTooEarly() {
        // In Kyiv the clock went from 4:00 back to 3:00 on that night.
        val now = Instant.parse("2020-01-01T00:00:00Z")
        fun period(start: String, end: String) =
            parseAddictionCsv("$HEADER\nExample,,2019-10-27 $start,2019-10-27 $end,,", zone, now)
        fun end(start: String, end: String) = (period(start, end) as AddictionCsv.Valid).rows.single().end

        assertEquals(Instant.parse("2019-10-27T01:20:00Z"), end("03:40:00", "03:20:00"))
        assertEquals(Instant.parse("2019-10-27T00:20:00Z"), end("02:40:00", "03:20:00"))
        assertInvalid(2, CsvError.END_NOT_AFTER_START, period("04:30:00", "03:20:00"))
    }

    @Test
    fun anEndRightNowIsFine() =
        assertEquals(now, rows(HEADER, "Example,,2020-01-01 08:00:00,2020-02-01 02:00:00,,").single().end)
}
