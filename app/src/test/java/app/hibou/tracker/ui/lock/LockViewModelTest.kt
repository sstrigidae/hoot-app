package app.hibou.tracker.ui.lock

import android.content.Context
import android.os.Looper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import app.hibou.tracker.data.settings.SettingsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class LockViewModelTest {
    private val settings = AppContainer(ApplicationProvider.getApplicationContext<Context>()).settings
    private var now = 1_000_000L

    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(5_000) {
        while (!condition()) {
            shadowOf(Looper.getMainLooper()).idle()
            delay(10)
        }
    }

    private suspend fun loaded() = LockViewModel(settings) { now }.also { lock ->
        waitUntil { lock.locked != null }
    }

    private fun LockViewModel.leaveFor(millis: Long, deviceSecure: Boolean = true) {
        onStop()
        now += millis
        onStart(deviceSecure)
    }

    @Test
    fun theAppLocksOnlyAfterMoreThanThirtySeconds() {
        assertFalse(locksAfter(0))
        assertFalse(locksAfter(30_000))
        assertTrue(locksAfter(30_001))
    }

    @Test
    fun aNewProcessShowsNothingUntilTheSettingIsReadAndIsLockedThen(): Unit = runBlocking {
        // A real read can finish before the constructor returns, so this one is held back.
        val read = CompletableDeferred<Unit>()
        val slow = object : DataStore<Preferences> {
            override val data = flow {
                read.await()
                emit(emptyPreferences())
            }

            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = error("Not written")
        }
        val lock = LockViewModel(SettingsStore(slow)) { now }
        lock.onStart(deviceSecure = true)
        assertNull(lock.locked)
        read.complete(Unit)
        waitUntil { lock.locked != null }
        assertEquals(true, lock.locked)
    }

    @Test
    fun aShortAbsenceDoesNotUnlockOrLock(): Unit = runBlocking {
        val lock = loaded()
        lock.leaveFor(1_000)
        assertEquals(true, lock.locked)

        lock.onUnlocked()
        lock.leaveFor(30_000)
        assertEquals(false, lock.locked)
        lock.leaveFor(30_001)
        assertEquals(true, lock.locked)
    }

    @Test
    fun aCancelledPromptLeavesTheAppLocked(): Unit = runBlocking {
        val lock = loaded()
        lock.onPrompt()
        assertTrue(lock.prompting)
        lock.onPromptFailed(deviceSecure = true)
        assertFalse(lock.prompting)
        assertEquals(true, lock.locked)
    }

    @Test
    fun aLongUnlockOnASeparateScreenDoesNotLockAgain(): Unit = runBlocking {
        val lock = loaded()
        lock.onStop()
        now += 60_000
        lock.onUnlocked()
        lock.onStart(deviceSecure = true)
        assertEquals(false, lock.locked)
    }

    @Test
    fun aPhoneWithoutAScreenLockOpensTheApp(): Unit = runBlocking {
        val opened = LockViewModel(settings) { now }
        opened.onStart(deviceSecure = false)
        assertEquals(false, opened.locked)

        // The screen lock was removed while the app was locked.
        val returned = loaded()
        returned.leaveFor(60_000, deviceSecure = false)
        assertEquals(false, returned.locked)

        val prompted = loaded()
        prompted.onPromptFailed(deviceSecure = false)
        assertEquals(false, prompted.locked)
    }

    @Test
    fun theSwitchTurnsTheLockOffAndTurningItOnLocksOnlyTheNextReturn(): Unit = runBlocking {
        settings.setLockEnabled(false)
        val lock = loaded()
        assertEquals(false, lock.locked)
        lock.leaveFor(60_000)
        assertEquals(false, lock.locked)

        settings.setLockEnabled(true)
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            delay(10)
        }
        assertEquals(false, lock.locked)
        lock.leaveFor(60_000)
        assertEquals(true, lock.locked)
    }
}
