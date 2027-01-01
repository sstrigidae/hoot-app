package app.hibou.tracker.data.settings

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import app.hibou.tracker.domain.addiction.Shown
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun theWeeklyGoalStartsAtTwoStaysInRangeAndIsSavedForBackup(): Unit = runBlocking {
        val settings = AppContainer(context).settings
        assertEquals(2, settings.weeklyGoal.first())

        settings.changeWeeklyGoal(-5)
        assertEquals(1, settings.weeklyGoal.first())

        settings.changeWeeklyGoal(10)
        assertEquals(7, settings.weeklyGoal.first())

        // The backup rules include only this folder of the files.
        assertTrue(File(context.filesDir, "datastore/settings.preferences_pb").exists())
    }

    @Test
    fun theShownJourneyOutlivesARestartAndIsForgottenWithReplacedData(): Unit = runBlocking {
        val file = File(context.filesDir, "journey.preferences_pb")
        // One store per file at a time: the first one is closed before the second opens it.
        suspend fun <T> run(block: suspend (SettingsStore) -> T): T {
            val job = Job()
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
            return block(SettingsStore(store)).also { job.cancelAndJoin() }
        }

        run {
            assertNull(it.journeyShown(1).first())
            it.setJourneyShown(1, Shown(1_600_000_000, 14))
        }
        run {
            assertEquals(Shown(1_600_000_000, 14), it.journeyShown(1).first())
            assertNull(it.journeyShown(2).first())

            it.changeWeeklyGoal(1)
            it.forgetJourneys()
            assertNull(it.journeyShown(1).first())
            assertEquals(3, it.weeklyGoal.first())
        }
    }

    @Test
    fun aMalformedJourneyCountsAsNothingShown(): Unit = runBlocking {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(context.filesDir, "malformed.preferences_pb")
        }
        for (value in listOf("", "14", "soon:14", "1:2:3")) {
            store.edit { it[stringPreferencesKey("journey_1")] = value }
            assertNull(value, SettingsStore(store).journeyShown(1).first())
        }
        job.cancelAndJoin()
    }

    @Test
    fun aDamagedFileGivesTheDefaults(): Unit = runBlocking {
        val file = File(context.filesDir, "datastore/settings.preferences_pb")
        file.parentFile!!.mkdirs()
        file.writeText("not a preferences file")

        val settings = AppContainer(context).settings
        assertEquals(2, settings.weeklyGoal.first())

        settings.changeWeeklyGoal(1)
        assertEquals(3, settings.weeklyGoal.first())
    }
}
