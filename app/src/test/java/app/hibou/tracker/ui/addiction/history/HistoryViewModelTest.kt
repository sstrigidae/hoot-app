package app.hibou.tracker.ui.addiction.history

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Period
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.UrgeOutcome
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class HistoryViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = AddictionRepository(database.addictionDao())
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private val at = start + Duration.ofDays(1)
    private val now = at + Duration.ofDays(1)

    private val addiction = runBlocking { checkNotNull(repository.addAddiction("Sample", start)) }
    private val relapseId = runBlocking { checkNotNull(repository.addRelapse(addiction, at)) }
    private val urgeId = runBlocking { repository.addUrge(addiction, at - Duration.ofHours(1)) }
    private val viewModel = HistoryViewModel(repository, addiction) { now }

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private fun await(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!done() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(done())
    }

    private fun entries() = viewModel.history.value?.entries.orEmpty()

    private fun load() {
        viewModel.history.launchIn(scope)
        await { entries().size == 2 }
    }

    private fun relapse() = (entries().first() as HistoryEntry.OfRelapse).relapse

    private fun urge() = (entries().last() as HistoryEntry.OfUrge).urge

    private fun saved() = runBlocking { repository.relapses(addiction).first().single() }

    @Test
    fun theTimeTextAndTriggersAreSaved() {
        load()
        val trigger = viewModel.history.value!!.triggers.first().id
        val earlier = at - Duration.ofHours(2)

        viewModel.save(relapse(), earlier, "  Some text ", setOf(trigger))

        await { (entries().last() as? HistoryEntry.OfRelapse)?.at == earlier }
        assertEquals("Some text", saved().note)
        await { (entries().last() as HistoryEntry.OfRelapse).triggerIds == setOf(trigger) }
    }

    @Test
    fun aWrongTimeSavesNothing() {
        load()

        assertEquals(RelapseTimeError.NotAfterStart(start), viewModel.timeError(relapse(), start))
        assertEquals(RelapseTimeError.InFuture, viewModel.timeError(relapse(), now + Duration.ofSeconds(1)))
        assertNull(viewModel.timeError(relapse(), null))
        viewModel.save(relapse(), start, "Text", emptySet())
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(at, saved().at)
        assertNull(saved().note)
    }

    @Test
    fun aDeletedUrgeCanBeBroughtBackUntilForgotten() {
        load()
        val chosen = runBlocking { repository.triggers(addiction).first().take(2).map { it.id }.toSet() }
        runBlocking { chosen.forEach { repository.toggleUrgeTrigger(urgeId, it) } }
        await { urge().triggerIds == chosen }
        val urge = urge()

        viewModel.deleteUrge(urge)
        await { entries().size == 1 }
        viewModel.restoreUrge()

        await { entries().size == 2 }
        assertEquals(urge, urge())
        assertEquals(urgeId, urge().id)

        viewModel.deleteUrge(urge())
        await { entries().size == 1 }
        viewModel.forgetUrge()

        assertNull(viewModel.deletedUrge)
        viewModel.restoreUrge()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(runBlocking { repository.urge(urgeId).first() })
    }

    @Test
    fun theTimeAnswerAndTriggersOfAnUrgeAreSaved() {
        load()
        val (first, second) = viewModel.history.value!!.triggers.map { it.id }
        viewModel.saveUrge(urge(), null, UrgeOutcome.RELAPSED, setOf(first))
        await { urge().triggerIds == setOf(first) }
        assertEquals(at - Duration.ofHours(1), urge().at)
        assertEquals(UrgeOutcome.RELAPSED, urge().outcome)

        // The answer does not follow the time, and can be taken back.
        val earlier = at - Duration.ofHours(4)
        viewModel.saveUrge(urge(), earlier, urge().outcome, setOf(first, second))
        await { urge().at == earlier }
        assertEquals(setOf(first, second), urge().triggerIds)
        assertEquals(urgeId, urge().id)
        assertEquals(UrgeOutcome.RELAPSED, urge().outcome)
        viewModel.saveUrge(urge(), null, null, emptySet())
        await { urge().outcome == null }
        assertEquals(relapseId, saved().id)
    }

    @Test
    fun aWrongUrgeTimeSavesNothing() {
        load()

        assertEquals(RelapseTimeError.NotAfterStart(start), viewModel.urgeTimeError(start))
        assertEquals(RelapseTimeError.InFuture, viewModel.urgeTimeError(now + Duration.ofSeconds(1)))
        // A relapse at the same time is no obstacle.
        assertNull(viewModel.urgeTimeError(at))
        viewModel.saveUrge(urge(), now + Duration.ofSeconds(1), null, setOf(1))
        shadowOf(Looper.getMainLooper()).idle()

        val saved = runBlocking { checkNotNull(repository.urge(urgeId).first()) }
        assertEquals(at - Duration.ofHours(1), saved.at)
        assertEquals(emptySet<Long>(), saved.triggerIds)
    }

    @Test
    fun aDayWithSeveralTapsHasOneRowThatOfTheFirst() {
        val again = at + Duration.ofHours(1)
        runBlocking { checkNotNull(repository.addRelapse(addiction, again)) }
        viewModel.history.launchIn(scope)
        await { entries().size == 3 }

        val rows = oneRowADay(entries(), ZoneOffset.UTC)

        assertEquals(listOf(at, at - Duration.ofHours(1)), rows.map { it.at })
        val first = rows.first() as HistoryEntry.OfRelapse
        assertEquals(Period(start, at), first.period)
    }

    @Test
    fun deletingARelapseLeavesTheUrge() {
        load()
        assertEquals(relapseId, relapse().id)

        viewModel.deleteRelapse(relapse())

        await { entries().size == 1 }
        assertEquals(urgeId, urge().id)
    }
}
