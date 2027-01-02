package app.hibou.tracker.ui.sport.exercise

import app.hibou.tracker.domain.ChartRange
import app.hibou.tracker.domain.Slot
import app.hibou.tracker.domain.sport.DayBest
import app.hibou.tracker.domain.sport.SetField
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressSlotsTest {
    private val today = LocalDate.parse("2020-06-10")

    private fun best(day: String, value: String) = DayBest(LocalDate.parse(day), BigDecimal(value))

    private fun slot(start: String, value: Double?) = Slot(LocalDate.parse(start), value)

    private fun text(field: SetField, value: Double) =
        progressText(field, value, decimals = 1, Locale.US, kg = "%1\$s kg", seconds = "%1\$ds") { number, decimals ->
            String.format(Locale.US, "%.${decimals}f", number)
        }

    @Test
    fun `values have the unit of their field`() {
        assertEquals("82.5 kg", text(SetField.WEIGHT, 82.5))
        assertEquals("43s", text(SetField.SECONDS, 42.6))
        assertEquals("12.3", text(SetField.REPS, 12.34))
    }

    @Test
    fun `a day without the exercise has no value`() {
        val slots = progressSlots(listOf(best("2020-06-07", "80"), best("2020-06-09", "82.5")), ChartRange.WEEK, today)

        assertEquals(
            listOf(slot("2020-06-07", 80.0), slot("2020-06-08", null), slot("2020-06-09", 82.5), slot("2020-06-10", null)),
            slots.takeLast(4),
        )
    }

    @Test
    fun `a month of the year view has the best of its days`() {
        val progress = listOf(best("2020-04-02", "90"), best("2020-04-20", "85"), best("2020-06-01", "70"))

        assertEquals(
            listOf(slot("2020-04-01", 90.0), slot("2020-05-01", null), slot("2020-06-01", 70.0)),
            progressSlots(progress, ChartRange.YEAR, today).takeLast(3),
        )
    }
}
