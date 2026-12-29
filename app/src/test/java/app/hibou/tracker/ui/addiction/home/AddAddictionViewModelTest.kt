package app.hibou.tracker.ui.addiction.home

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.Addiction
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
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
class AddAddictionViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.open(context)
    private val repository = AddictionRepository(database.addictionDao())
    private val settings = AppContainer(context).settings
    private val now = Instant.parse("2020-01-02T08:00:00Z")
    private val viewModel = AddAddictionViewModel(repository, settings) { now }

    @After
    fun close() = database.close()

    private fun await(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!done() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(done())
    }

    private fun addictions(): List<Addiction> = runBlocking { repository.addictions.first() }

    @Test
    fun anAddictionStartsNowWithATrimmedNameAndBecomesTheChosenOne() {
        viewModel.add("  Sample  ", null)
        await { viewModel.added }

        val addiction = addictions().single()
        assertEquals("Sample", addiction.name)
        assertEquals(now, addiction.startAt)
        assertEquals(addiction.id, runBlocking { settings.lastAddictionId.first() })
    }

    @Test
    fun aTakenNameIsReportedUntilItIsChanged() {
        runBlocking { repository.addAddiction("Sample", now) }

        viewModel.add("Sample", null)
        await { viewModel.nameTaken }
        assertFalse(viewModel.added)

        viewModel.nameChanged()
        assertFalse(viewModel.nameTaken)
        viewModel.add("Other", null)
        await { viewModel.added }
    }

    @Test
    fun aBlankNameOrAFutureStartAddsNothing() {
        viewModel.add("   ", null)
        viewModel.add("Sample", now.plusSeconds(1))

        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.startInFuture)
        assertEquals(emptyList<Addiction>(), addictions())

        viewModel.startChanged(now)
        assertFalse(viewModel.startInFuture)
    }

    @Test
    fun theStartIsTheLocalTimeOnThePickedDay() {
        val day = Instant.parse("2020-03-05T00:00:00Z").toEpochMilli()

        assertEquals(
            Instant.parse("2020-03-05T19:30:00Z"),
            pickedMoment(day, 21, 30, ZoneId.of("Europe/Kyiv")),
        )
    }
}
