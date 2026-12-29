package app.hibou.tracker.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun theLockIsOnUntilItIsTurnedOff(): Unit = runBlocking {
        val settings = AppContainer(context).settings
        assertTrue(settings.lockEnabled.first())

        settings.setLockEnabled(false)
        assertFalse(settings.lockEnabled.first())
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
