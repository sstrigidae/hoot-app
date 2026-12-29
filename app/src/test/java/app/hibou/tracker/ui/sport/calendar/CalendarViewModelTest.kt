package app.hibou.tracker.ui.sport.calendar

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class CalendarViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun at(time: String): Instant =
        LocalDateTime.parse(time).atZone(ZoneId.systemDefault()).toInstant()

    // Still December by the 4:00 rule.
    private var now = at("2020-01-01T03:00:00")
    private val goal = MutableStateFlow(2)
    private val viewModel = CalendarViewModel(repository, goal, SavedStateHandle()) { now }

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private fun waitFor(condition: (CalendarData) -> Boolean): CalendarData {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            viewModel.data.value?.takeIf(condition)?.let { return it }
            Thread.sleep(10)
        }
        throw AssertionError("Still ${viewModel.data.value}")
    }

    @Test
    fun aSetBeforeFourMarksThePreviousDay() {
        runBlocking { repository.addSet(WorkoutSet(exerciseId = "sample", at = at("2019-12-10T03:30:00"), reps = 8)) }
        viewModel.data.launchIn(scope)

        val data = waitFor { it.days.isNotEmpty() }

        assertEquals(setOf(LocalDate.of(2019, 12, 9)), data.days)
    }

    @Test
    fun aNewGoalRecountsTheSeries() {
        runBlocking { repository.addSet(WorkoutSet(exerciseId = "sample", at = at("2019-12-31T12:00:00"), reps = 8)) }
        viewModel.data.launchIn(scope)
        assertEquals(0, waitFor { it.days.isNotEmpty() }.series)

        goal.value = 1

        waitFor { it.series == 1 }
    }

    @Test
    fun monthsGoBackButNotPastTheCurrentOne() {
        viewModel.data.launchIn(scope)
        val first = waitFor { true }
        assertEquals(YearMonth.of(2019, 12), first.month)
        assertFalse(first.canGoNext)

        viewModel.shiftMonth(1)
        viewModel.shiftMonth(-1)
        viewModel.shiftMonth(-1)
        assertTrue(waitFor { it.month == YearMonth.of(2019, 10) }.canGoNext)

        viewModel.shiftMonth(1)
        viewModel.shiftMonth(1)
        viewModel.shiftMonth(1)
        assertFalse(waitFor { it.month == YearMonth.of(2019, 12) }.canGoNext)

        now = at("2020-01-01T04:00:00")
        viewModel.refresh()
        waitFor { it.month == YearMonth.of(2020, 1) }
    }
}
