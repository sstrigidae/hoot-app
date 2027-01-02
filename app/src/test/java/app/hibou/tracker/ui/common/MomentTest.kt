package app.hibou.tracker.ui.common

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MomentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val moment = Instant.parse("2020-03-05T19:30:00Z")
    private val zone = TimeZone.getDefault()

    @Before
    fun useUtc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    @After
    fun restoreZone() = TimeZone.setDefault(zone)

    private fun use(hours: String) {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, hours)
    }

    @Test
    fun theTimeFollowsThePhoneSetting() {
        use("24")
        assertTrue(momentText(context, moment).endsWith(", 19:30"))
        assertTrue(shortMomentText(context, moment).endsWith(", 19:30"))

        use("12")
        assertTrue(momentText(context, moment).contains("7:30"))
        assertTrue(shortMomentText(context, moment).contains("7:30"))
    }

    @Test
    fun confirmingThePickerUnchangedIsNotANewTime() {
        val shown = moment + Duration.ofSeconds(59)

        assertTrue(isSameMinute(moment, shown))
        assertFalse(isSameMinute(moment - Duration.ofMinutes(1), shown))
        assertFalse(isSameMinute(moment + Duration.ofMinutes(1), shown))
    }

    @Test
    fun aPickedMinuteOfTheOriginalKeepsItsSeconds() {
        val original = moment + Duration.ofSeconds(42)
        val later = moment + Duration.ofHours(1)

        assertNull(changedMoment(moment, chosen = null, original))
        assertEquals(later, changedMoment(later, chosen = null, original))
        assertEquals(later, changedMoment(later, chosen = later, original))
        assertNull(changedMoment(moment, chosen = later, original))
    }

    @Test
    fun nowIsTheMomentOfTheGivenClock() {
        val now = moment + Duration.ofSeconds(42)

        assertEquals(now, nowMoment(Clock.fixed(now, ZoneOffset.UTC)))
    }

    @Test
    fun theStartIsTheLocalTimeOnThePickedDay() {
        val day = Instant.parse("2020-03-05T00:00:00Z").toEpochMilli()

        assertEquals(
            Instant.parse("2020-03-05T19:30:00Z"),
            pickedMoment(day, 21, 30, ZoneId.of("Europe/Kyiv")),
        )
    }

    @Test
    fun onlyDaysFrom1970ToTodayCanBePicked() {
        val dates = PastDates(LocalDate.of(2020, 2, 1))
        fun selectable(date: String) = dates.isSelectableDate(Instant.parse("${date}T00:00:00Z").toEpochMilli())

        assertEquals(
            listOf(false, true, true, false),
            listOf("1969-12-31", "1970-01-01", "2020-02-01", "2020-02-02").map(::selectable),
        )
        assertEquals(listOf(false, true, true, false), listOf(1969, 1970, 2020, 2021).map(dates::isSelectableYear))
    }
}
