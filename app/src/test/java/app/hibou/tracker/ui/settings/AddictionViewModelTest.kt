package app.hibou.tracker.ui.settings

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.Shown
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AddictionViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.open(context)
    private val repository = AddictionRepository(database.addictionDao())
    private val settings = AppContainer(context).settings

    @After
    fun close() = database.close()

    @Test
    fun deletingAnAddictionForgetsItsJourneyOnly() {
        val shown = Shown(1_600_000_000, 14)
        val id = runBlocking {
            val id = checkNotNull(repository.addAddiction("First", Instant.EPOCH))
            settings.setJourneyShown(id, shown)
            settings.setJourneyShown(id + 1, shown)
            id
        }

        AddictionViewModel(repository, settings, id).delete()

        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (runBlocking { settings.journeyShown(id).first() } != null) Thread.sleep(10)
        }
        runBlocking {
            assertNull(settings.journeyShown(id).first())
            assertEquals(shown, settings.journeyShown(id + 1).first())
        }
    }
}
