package app.hibou.tracker.domain.addiction

import app.hibou.tracker.domain.addiction.RelapseTimeError.InFuture
import app.hibou.tracker.domain.addiction.RelapseTimeError.NotAfterPeriodStart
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
    fun newRelapseHasToBeAfterTheLastOne() {
        assertNull(error(third.plusSeconds(1)))
        assertNull(error(now))
        assertEquals(NotAfterPeriodStart(third), error(third))
        assertEquals(NotAfterPeriodStart(third), error(second.plusSeconds(1)))
    }

    @Test
    fun firstRelapseHasToBeAfterTheStart() {
        assertNull(relapseTimeError(start.plusSeconds(1), start, emptyList(), now))
        assertEquals(NotAfterPeriodStart(start), relapseTimeError(start, start, emptyList(), now))
        assertEquals(NotAfterPeriodStart(start), relapseTimeError(start.minusSeconds(1), start, emptyList(), now))
    }

    @Test
    fun timeInTheFutureIsRejected() {
        assertEquals(InFuture, error(now.plusSeconds(1)))
        assertEquals(InFuture, error(now.plusSeconds(1), editing = first))
    }

    @Test
    fun fractionsOfASecondDoNotCount() {
        assertEquals(NotAfterPeriodStart(third), error(third.plusMillis(900)))
        assertNull(error(now.plusMillis(900)))
    }

    @Test
    fun editedRelapseStaysAfterTheStartOfItsPeriod() {
        assertNull(error(second, editing = second))
        assertNull(error(first.plusSeconds(1), editing = second))
        assertEquals(NotAfterPeriodStart(first), error(first, editing = second))
        assertEquals(NotAfterPeriodStart(start), error(start, editing = first))
    }

    @Test
    fun editedRelapseMayMovePastLaterOnes() {
        assertNull(error(third.plusSeconds(1), editing = first))
    }

    @Test
    fun editedRelapseCannotTakeTheTimeOfAnother() {
        assertEquals(NotAfterPeriodStart(third), error(third, editing = first))
    }
}
