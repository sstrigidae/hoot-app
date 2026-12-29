package app.hibou.tracker.domain.addiction

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ByMonthTest {
    private fun urge(id: Long, at: String) = HistoryEntry.OfUrge(Urge(id, 1, Instant.parse(at), emptySet(), null))

    @Test
    fun entriesAreGroupedByTheLocalMonthNewestFirst() {
        val march = urge(1, "2020-03-10T10:00:00Z")
        // Already March in Kyiv.
        val midnight = urge(2, "2020-02-29T23:00:00Z")
        val february = urge(3, "2020-02-01T10:00:00Z")

        val months = byMonth(listOf(march, midnight, february), ZoneId.of("Europe/Kyiv"))

        assertEquals(listOf(YearMonth.of(2020, 3), YearMonth.of(2020, 2)), months.keys.toList())
        assertEquals(listOf(march, midnight), months[YearMonth.of(2020, 3)])
    }
}
