package app.hibou.tracker.domain.addiction

import app.hibou.tracker.domain.addiction.RelapseTimeError.InFuture
import app.hibou.tracker.domain.addiction.RelapseTimeError.NotAfterStart
import app.hibou.tracker.domain.addiction.RelapseTimeError.Taken
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelapseRulesTest {
    private val start = Instant.parse("2021-01-01T10:00:00Z")
    private val first = Instant.parse("2021-01-03T10:00:00Z")
    private val second = Instant.parse("2021-01-08T10:00:00Z")
    private val third = Instant.parse("2021-01-12T10:00:00Z")
    private val now = Instant.parse("2021-01-20T10:00:00Z")
    private val relapses = listOf(first, second, third)

    private fun error(at: Instant, editing: Instant? = null) =
        relapseTimeError(at, start, relapses, now, editing)

    @Test
    fun aNewRelapseMayBeAnyTimeFromTheStartToNow() {
        assertNull(error(start.plusSeconds(1)))
        assertNull(error(second.plusSeconds(1)))
        assertNull(error(third.plusSeconds(1)))
        assertNull(error(now))
    }

    @Test
    fun aRelapseHasToBeAfterTheStart() {
        assertEquals(NotAfterStart(start), error(start))
        assertEquals(NotAfterStart(start), error(start.minusSeconds(1)))
        assertEquals(NotAfterStart(start), error(start, editing = first))
    }

    @Test
    fun timeInTheFutureIsRejected() {
        assertEquals(InFuture, error(now.plusSeconds(1)))
        assertEquals(InFuture, error(now.plusSeconds(1), editing = first))
    }

    @Test
    fun fractionsOfASecondDoNotCount() {
        assertEquals(Taken, error(third.plusMillis(900)))
        assertNull(error(now.plusMillis(900)))
    }

    @Test
    fun anEditedRelapseMayMovePastOthers() {
        assertNull(error(second, editing = second))
        assertNull(error(start.plusSeconds(1), editing = third))
        assertNull(error(third.plusSeconds(1), editing = first))
    }

    @Test
    fun twoRelapsesCannotShareASecond() {
        assertEquals(Taken, error(second))
        assertEquals(Taken, error(third, editing = first))
    }
}
