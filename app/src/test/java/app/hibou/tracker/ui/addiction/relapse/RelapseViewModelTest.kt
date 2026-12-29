package app.hibou.tracker.ui.addiction.relapse

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.RelapseTimeError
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class RelapseViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.open(context)
    private val repository = AddictionRepository(database.addictionDao())
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private val at = start + Duration.ofDays(1)
    private val now = at + Duration.ofMinutes(5)

    private val addiction = runBlocking { checkNotNull(repository.addAddiction("Sample", start)) }
    private val relapse = runBlocking { checkNotNull(repository.addRelapse(addiction, at)) }
    private val viewModel = RelapseViewModel(repository, addiction, relapse) { now }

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

    private fun load(): RelapseForm {
        viewModel.form.launchIn(scope)
        await { viewModel.form.value != null }
        return viewModel.form.value!!
    }

    private fun saved() = runBlocking { repository.relapses(addiction).first().single() }

    private fun savedTriggers(): List<Long> =
        database.openHelper.writableDatabase.query("SELECT trigger_id FROM relapse_trigger ORDER BY trigger_id")
            .use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor.getLong(0) else null }.toList()
            }

    @Test
    fun confirmingThePickerUnchangedIsNotANewTime() {
        val shown = at + Duration.ofSeconds(59)

        assertTrue(isSameMinute(at, shown))
        assertFalse(isSameMinute(at - Duration.ofMinutes(1), shown))
        assertFalse(isSameMinute(at + Duration.ofMinutes(1), shown))
    }

    @Test
    fun hiddenTriggersAreNotOffered() {
        val all = runBlocking { repository.triggers(addiction).first() }
        database.openHelper.writableDatabase.execSQL("UPDATE `trigger` SET hidden = 1 WHERE id = ${all[0].id}")

        assertEquals(all.drop(1), load().triggers)
    }

    @Test
    fun theTriggersTheRelapseHasAlreadyAreMarked() {
        val trigger = runBlocking { repository.triggers(addiction).first().first().id }
        runBlocking { repository.updateRelapse(relapse, at, null, setOf(trigger)) }

        assertEquals(setOf(trigger), load().marked)
    }

    @Test
    fun theDetailsAreSavedOnceAndTheTimeStaysUnlessChanged() {
        val triggers = load().triggers.take(2).map { it.id }.toSet()

        viewModel.save(null, "  Some text  ", triggers)
        viewModel.save(null, "Other", emptySet())
        await { viewModel.saved }

        assertEquals(at, saved().at)
        assertEquals("Some text", saved().note)
        assertEquals(triggers.sorted(), savedTriggers())
    }

    @Test
    fun aNewTimeIsSavedAndBlankTextIsNoText() {
        load()
        val earlier = at - Duration.ofHours(1)

        viewModel.save(earlier, "  ", emptySet())
        await { viewModel.saved }

        assertEquals(earlier, saved().at)
        assertNull(saved().note)
    }

    @Test
    fun aTimeNotAfterThePeriodStartOrInTheFutureSavesNothing() {
        load()

        assertEquals(RelapseTimeError.NotAfterPeriodStart(start), viewModel.timeError(start))
        assertEquals(RelapseTimeError.InFuture, viewModel.timeError(now + Duration.ofSeconds(1)))
        viewModel.save(start, "Text", emptySet())
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(at, saved().at)
        assertNull(saved().note)
    }
}
