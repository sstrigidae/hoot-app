package app.hibou.tracker.ui.addiction.urge

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.UrgeOutcome
import java.time.Duration
import java.time.Instant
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
class UrgeViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.open(context)
    private val repository = AddictionRepository(database.addictionDao())
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private val at = start + Duration.ofDays(1)
    private var now = at + Duration.ofMinutes(4)

    private val addiction = runBlocking { checkNotNull(repository.addAddiction("Sample", start)) }
    private val urge = runBlocking { repository.addUrge(addiction, at) }
    private val viewModel = UrgeViewModel(repository, addiction, urge) { now }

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

    private fun load(): UrgeForm {
        viewModel.form.launchIn(scope)
        await { viewModel.form.value != null }
        return viewModel.form.value!!
    }

    private fun saved() = runBlocking { repository.urge(urge).first()!! }

    private fun relapses() = runBlocking { repository.relapses(addiction).first() }

    @Test
    fun theTimerCountsFromTheSavedTime() {
        assertEquals("06:00", timerText(load().remaining))
    }

    @Test
    fun theTextRoundsUpToWholeSeconds() {
        assertEquals("10:00", timerText(Duration.ofMillis(599_001)))
        assertEquals("00:01", timerText(Duration.ofMillis(1)))
        assertEquals("00:00", timerText(Duration.ZERO))
        assertEquals(1_000, untilNextSecond(Duration.ofSeconds(5)))
        assertEquals(1, untilNextSecond(Duration.ofMillis(4_001)))
    }

    @Test
    fun severalTriggersCanBeChosenAndTakenBack() {
        val (first, second) = load().triggers

        viewModel.toggleTrigger(first.id)
        viewModel.toggleTrigger(second.id)
        await { viewModel.form.value?.urge?.triggerIds == setOf(first.id, second.id) }
        viewModel.toggleTrigger(first.id)
        await { viewModel.form.value?.urge?.triggerIds == setOf(second.id) }
        viewModel.toggleTrigger(second.id)
        await { viewModel.form.value?.urge?.triggerIds == emptySet<Long>() }
    }

    @Test
    fun aConfirmedRelapseTakesTheTriggersOfTheUrge() {
        val chosen = load().triggers.take(2).map { it.id }.toSet()
        chosen.forEach(viewModel::toggleTrigger)
        await { saved().triggerIds == chosen }

        viewModel.askRelapse()
        viewModel.confirmRelapse()
        viewModel.confirmRelapse()
        await { viewModel.relapseId != null }

        assertEquals(listOf(now), relapses().map { it.at })
        assertEquals(UrgeOutcome.RELAPSED, saved().outcome)
        assertEquals(chosen, runBlocking { repository.relapseTriggers(viewModel.relapseId!!).first() })
    }

    @Test
    fun anUrgeThatPassedIsAnswered() {
        load()

        viewModel.passed()
        await { viewModel.form.value?.urge?.outcome == UrgeOutcome.RESISTED }

        assertTrue(relapses().isEmpty())
    }

    @Test
    fun aCancelledRelapseSavesNothing() {
        load()

        viewModel.askRelapse()
        viewModel.cancelRelapse()
        viewModel.confirmRelapse()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(relapses().isEmpty())
    }

    @Test
    fun aRefusedRelapseSavesNothing() {
        load()
        now = start

        viewModel.askRelapse()
        viewModel.confirmRelapse()
        await { viewModel.error != null }

        assertTrue(relapses().isEmpty())
        assertNull(viewModel.relapseId)
    }
}
