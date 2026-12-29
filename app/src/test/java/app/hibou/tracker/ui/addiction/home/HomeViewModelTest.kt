package app.hibou.tracker.ui.addiction.home

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.Relapse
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
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.open(context)
    private val repository = AddictionRepository(database.addictionDao())
    private val settings = AppContainer(context).settings
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private var now = start + Duration.ofDays(1)
    private val viewModel = HomeViewModel(repository, settings) { now }

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private fun add(name: String): Long = runBlocking { checkNotNull(repository.addAddiction(name, start)) }

    private fun waitFor(condition: (Home) -> Boolean): Home {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            viewModel.home.value?.takeIf(condition)?.let { return it }
            Thread.sleep(10)
        }
        throw AssertionError("Still ${viewModel.home.value}")
    }

    @Test
    fun withoutAddictionsThereIsNothingToCount() {
        viewModel.home.launchIn(scope)

        assertNull(waitFor { true }.current)
    }

    @Test
    fun theChosenAddictionIsRememberedAndTheFirstOneTakesTheDeletedOnesPlace() {
        val first = add("First")
        val second = add("Second")
        viewModel.home.launchIn(scope)
        waitFor { it.current?.addiction?.id == first }

        viewModel.select(second)
        waitFor { it.current?.addiction?.id == second }
        // As after a restart of the app.
        val restarted = HomeViewModel(repository, settings) { now }
        restarted.home.launchIn(scope)
        waitFor { restarted.home.value?.current?.addiction?.id == second }

        runBlocking { repository.deleteAddiction(second) }
        waitFor { it.current?.addiction?.id == first }
    }

    @Test
    fun aNewRelapseIsCountedFromTheTimeOfTheChange() {
        val id = add("First")
        viewModel.home.launchIn(scope)
        assertEquals(Duration.ofDays(1), waitFor { it.current != null }.current!!.stats.currentStreak)

        // Later than the last count, without a minute tick in between.
        now += Duration.ofSeconds(30)
        runBlocking { repository.addRelapse(id, now) }

        val stats = waitFor { it.current?.stats?.relapses7Days?.last == 1 }.current!!.stats
        assertEquals(Duration.ZERO, stats.currentStreak)
    }

    private fun relapses(id: Long) = runBlocking { repository.relapses(id).first() }

    private fun await(done: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        throw AssertionError("Timed out")
    }

    @Test
    fun aDoubleTapOnTheConfirmationSavesOneRelapse() {
        val id = add("First")
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        viewModel.askRelapse()
        viewModel.confirmRelapse()
        // Another second, so that the unique index of the table is not what stops it.
        now += Duration.ofSeconds(1)
        viewModel.confirmRelapse()
        await { viewModel.recorded != null }
        shadowOf(Looper.getMainLooper()).idle()

        val relapse = relapses(id).single()
        assertEquals(RecordedRelapse(id, relapse.id), viewModel.recorded)
        assertEquals(now - Duration.ofSeconds(1), relapse.at)
        waitFor { it.current?.stats?.currentStreak == Duration.ofSeconds(1) }
    }

    @Test
    fun aCancelledConfirmationSavesNothing() {
        val id = add("First")
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        viewModel.askRelapse()
        viewModel.cancelRelapse()
        viewModel.confirmRelapse()
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(viewModel.asking)
        assertEquals(emptyList<Relapse>(), relapses(id))
    }

    @Test
    fun aRelapseNotAfterThePeriodStartIsExplained() {
        val id = add("First")
        now = start
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        viewModel.askRelapse()
        viewModel.confirmRelapse()
        await { viewModel.error != null }

        assertEquals(RelapseTimeError.NotAfterPeriodStart(start), viewModel.error)
        assertEquals(emptyList<Relapse>(), relapses(id))
    }

    @Test
    fun theCounterMovesOnAtTheNextMinuteWithoutATouch() {
        add("First")
        now = start + Duration.ofSeconds(20)
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        now = start + Duration.ofSeconds(60)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(40))

        waitFor { it.current?.stats?.currentStreak == Duration.ofMinutes(1) }
    }
}
