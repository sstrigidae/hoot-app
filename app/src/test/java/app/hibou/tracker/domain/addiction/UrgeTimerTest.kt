package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class UrgeTimerTest {
    private val at = Instant.parse("2020-01-01T08:00:00Z")

    @Test
    fun countsDownFromTheTimeOfTheUrge() {
        assertEquals(Duration.ofMinutes(10), urgeRemaining(at, at))
        assertEquals(Duration.ofSeconds(1), urgeRemaining(at, at + Duration.ofSeconds(599)))
    }

    @Test
    fun staysAtZeroAfterTheTenMinutes() {
        assertEquals(Duration.ZERO, urgeRemaining(at, at + Duration.ofMinutes(10)))
        assertEquals(Duration.ZERO, urgeRemaining(at, at + Duration.ofDays(1)))
    }

    @Test
    fun aClockSetBackNeverGivesMoreThanTenMinutes() {
        assertEquals(Duration.ofMinutes(10), urgeRemaining(at, at - Duration.ofHours(1)))
    }
}
