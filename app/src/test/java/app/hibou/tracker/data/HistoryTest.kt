package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Period
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.stats
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = AddictionRepository(database.addictionDao())
    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private val day = Duration.ofDays(1)
    private val addiction = runBlocking { checkNotNull(repository.addAddiction("Example", start)) }

    @After
    fun close() = database.close()

    private fun history(id: Long = addiction) = runBlocking { repository.history(id).first() }

    private fun relapse(at: Instant) = runBlocking { checkNotNull(repository.addRelapse(addiction, at)) }

    private fun relapses() = history().entries.filterIsInstance<HistoryEntry.OfRelapse>()

    private fun count(table: String): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use {
            it.moveToFirst()
            it.getInt(0)
        }

    @Test
    fun relapsesAndUrgesGoInOneListFromTheNewest() = runBlocking {
        relapse(start + day.multipliedBy(3))
        relapse(start + day)
        repository.addUrge(addiction, start + day.multipliedBy(2))
        val other = checkNotNull(repository.addAddiction("Another example", start))
        repository.addRelapse(other, start + day)
        repository.addUrge(other, start + day)

        val entries = history().entries

        assertEquals(listOf(3L, 2L, 1L).map { start + day.multipliedBy(it) }, entries.map { it.at })
        assertEquals(listOf(day.multipliedBy(2), day), relapses().map { it.cleanTime() })
    }

    private fun HistoryEntry.OfRelapse.cleanTime() = period?.duration(at)

    @Test
    fun onlyTheFirstTapOfADayHasTheCleanPeriod() = runBlocking {
        val hour = Duration.ofHours(1)
        val evening = start + day + hour.multipliedBy(15)
        val night = evening + hour.multipliedBy(2)
        val next = start + day.multipliedBy(3)
        listOf(evening, night, next).forEach { relapse(it) }

        val entries = repository.history(addiction, ZoneOffset.UTC).first().entries
            .filterIsInstance<HistoryEntry.OfRelapse>()

        assertEquals(listOf(Period(night, next), null, Period(start, evening)), entries.map { it.period })
        assertEquals(listOf(1, 2, 2), entries.map { it.timesInDay })
    }

    @Test
    fun aRelapseRecordedBetweenOthersSplitsTheirPeriod() {
        relapse(start + day)
        relapse(start + day.multipliedBy(6))

        relapse(start + day.multipliedBy(4))

        assertEquals(listOf(2L, 3L, 1L).map(day::multipliedBy), relapses().map { it.cleanTime() })
    }

    @Test
    fun aHiddenTriggerStaysInTheRelapseAfterSaving() = runBlocking {
        val id = relapse(start + day)
        val (hidden, added) = history().triggers.map { it.id }
        repository.updateRelapse(id, start + day, null, setOf(hidden))
        database.openHelper.writableDatabase.execSQL("UPDATE `trigger` SET hidden = 1 WHERE id = $hidden")

        val marked = relapses().single().triggerIds
        repository.updateRelapse(id, start + day, "Text", marked + added)

        assertEquals(setOf(hidden, added), relapses().single().triggerIds)
        assertEquals(true, history().triggers.single { it.id == hidden }.hidden)
    }

    @Test
    fun deletingARelapseMergesThePeriodsAndKeepsTheUrge() = runBlocking {
        relapse(start + day)
        val urge = repository.addUrge(addiction, start + day.multipliedBy(2))
        val middle = checkNotNull(repository.addRelapseOfUrge(urge, start + day.multipliedBy(2)))
        relapse(start + day.multipliedBy(4))
        val trigger = history().triggers.first().id
        repository.updateRelapse(middle, start + day.multipliedBy(2), null, setOf(trigger))

        repository.deleteRelapse(middle)

        assertEquals(listOf(day.multipliedBy(3), day), relapses().map { it.cleanTime() })
        assertEquals(0, count("relapse_trigger"))
        assertEquals(1, count("urge"))
        val times = relapses().map { it.at }
        assertEquals(day.multipliedBy(3), stats(start, times, start + day.multipliedBy(5), ZoneOffset.UTC).bestStreak)
    }

    @Test
    fun aDeletedUrgeLeavesItsRelapse() = runBlocking {
        val urge = repository.addUrge(addiction, start + day)
        val marked = history().triggers.take(2).map { it.id }
        marked.forEach { repository.toggleUrgeTrigger(urge, it) }
        repository.addRelapseOfUrge(urge, start + day)

        repository.deleteUrge(urge)

        assertEquals(0, count("urge"))
        assertEquals(0, count("urge_trigger"))
        assertEquals(marked.toSet(), relapses().single().triggerIds)
    }

    @Test
    fun anUrgeIsSavedWithItsTriggersOrNotAtAll() = runBlocking {
        val urge = repository.addUrge(addiction, start + day)
        val (first, second) = history().triggers.map { it.id }
        repository.updateUrge(urge, start + day, null, setOf(first))

        // A trigger that does not exist breaks the whole save.
        runCatching { repository.updateUrge(urge, start + day.multipliedBy(2), UrgeOutcome.RESISTED, setOf(second, -1)) }

        val saved = checkNotNull(repository.urge(urge).first())
        assertEquals(start + day, saved.at)
        assertNull(saved.outcome)
        assertEquals(setOf(first), saved.triggerIds)

        repository.deleteUrge(urge)
        repository.updateUrge(urge, start + day, null, setOf(first))
        assertEquals(0, count("urge"))
        assertEquals(0, count("urge_trigger"))
    }

    private fun outcome(urge: Long) = runBlocking { repository.urge(urge).first()!!.outcome }

    @Test
    fun aRelapseAnswersOnlyTheOpenUrgeOfItsAddiction() = runBlocking {
        val hour = Duration.ofHours(1)
        val other = checkNotNull(repository.addAddiction("Another example", start))
        val expired = repository.addUrge(addiction, start + hour)
        val ofOther = repository.addUrge(other, start + day)
        val open = repository.addUrge(addiction, start + day)

        relapse(start + day + hour.multipliedBy(5))

        assertEquals(listOf(null, null, UrgeOutcome.RELAPSED), listOf(expired, ofOther, open).map(::outcome))

        // An urge that has passed stays so, and one open for 12 hours is not answered any more.
        repository.setUrgePassed(ofOther)
        repository.addRelapse(other, start + day + hour)
        assertEquals(UrgeOutcome.RESISTED, outcome(ofOther))
        val late = repository.addUrge(other, start + day.multipliedBy(2))
        repository.addRelapse(other, start + day.multipliedBy(2) + hour.multipliedBy(12))
        assertNull(outcome(late))
    }

    @Test
    fun aLateTapOnPassedKeepsTheRelapse() = runBlocking {
        val urge = repository.addUrge(addiction, start + day)
        repository.addRelapseOfUrge(urge, start + day)

        repository.setUrgePassed(urge)

        assertEquals(UrgeOutcome.RELAPSED, outcome(urge))
    }

    @Test
    fun theAnswerStaysWhenItsRelapseIsMovedOrDeleted() = runBlocking {
        val urge = repository.addUrge(addiction, start + day)
        val relapse = checkNotNull(repository.addRelapseOfUrge(urge, start + day))

        repository.updateRelapse(relapse, start + day.multipliedBy(2), null, emptySet())
        assertEquals(UrgeOutcome.RELAPSED, outcome(urge))
        repository.deleteRelapse(relapse)
        assertEquals(UrgeOutcome.RELAPSED, outcome(urge))
    }

    @Test
    fun aTriggerOfAnUrgeThatIsGoneIsNotSaved() = runBlocking {
        val urge = repository.addUrge(addiction, start + day)
        repository.deleteUrge(urge)

        repository.toggleUrgeTrigger(urge, history().triggers.first().id)

        assertEquals(0, count("urge_trigger"))
    }
}
