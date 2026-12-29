package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.TriggerNameError
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ManageAddictionTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = AddictionRepository(database.addictionDao())
    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private val at = Instant.parse("2020-01-03T20:00:00Z")
    private val builtinNames = BuiltinTrigger.entries.associateWith { "Name of $it" }
    private val id = runBlocking { checkNotNull(repository.addAddiction("Example", start)) }
    private val other = runBlocking { checkNotNull(repository.addAddiction("Another example", start)) }

    @After
    fun close() = database.close()

    private fun names() = runBlocking { repository.addictions.first().map { it.name } }

    private fun triggers(addictionId: Long = id) = runBlocking { repository.triggers(addictionId).first() }

    private fun save(triggerId: Long?, name: String) =
        runBlocking { repository.saveTrigger(id, triggerId, name, builtinNames) }

    @Test
    fun renamesOnlyToAFreeName() = runBlocking {
        assertFalse(repository.renameAddiction(id, "Another example"))
        assertFalse(repository.renameAddiction(id, "  "))
        assertEquals(listOf("Example", "Another example"), names())

        assertTrue(repository.renameAddiction(id, " New name "))

        assertEquals(listOf("New name", "Another example"), names())
        assertEquals(start, repository.addictions.first().first().startAt)
        assertEquals(11, triggers().size)
    }

    @Test
    fun addsATriggerToOneAddiction() {
        assertNull(save(null, " Rain "))

        assertEquals("Rain", triggers().last().name)
        assertNull(triggers().last().builtin)
        assertEquals(12, triggers().size)
        assertEquals(11, triggers(other).size)
    }

    @Test
    fun refusesBadAndTakenNames() {
        save(null, "Rain")
        val first = triggers().first().id
        val before = triggers()

        assertEquals(TriggerNameError.EMPTY, save(null, " "))
        assertEquals(TriggerNameError.SEPARATOR, save(first, "a;b"))
        assertEquals(TriggerNameError.LINE_BREAK, save(first, "a\nb"))
        assertEquals(TriggerNameError.TAKEN, save(null, "rain"))
        assertEquals(TriggerNameError.TAKEN, save(first, "Name of STRESS"))
        assertEquals(TriggerNameError.TAKEN, save(null, "Name of BOREDOM"))

        assertEquals(before, triggers())
    }

    @Test
    fun aStartingTriggerSavedUnderItsOwnNameKeepsFollowingTheLanguage() {
        val first = triggers().first()

        assertNull(save(first.id, "Name of BOREDOM"))

        assertNull(triggers().first().name)
    }

    @Test
    fun theHistoryShowsTheNewNameOfAHiddenTrigger() = runBlocking {
        val relapse = checkNotNull(repository.addRelapse(id, at))
        val trigger = triggers().first().id
        repository.updateRelapse(relapse, at, null, setOf(trigger))
        repository.setTriggerHidden(trigger, true)

        assertNull(save(trigger, "Rain"))

        val history = repository.history(id).first()
        assertEquals(setOf(trigger), (history.entries.single() as HistoryEntry.OfRelapse).triggerIds)
        val shown = history.triggers.single { it.id == trigger }
        assertEquals("Rain", shown.name)
        assertTrue(shown.hidden)

        repository.setTriggerHidden(trigger, false)
        assertFalse(triggers().first().hidden)
    }

    @Test
    fun aTriggerOfAnotherAddictionIsLeftAlone() {
        val foreign = triggers(other).first()

        assertNull(save(foreign.id, "Rain"))

        assertEquals(foreign, triggers(other).first())
    }
}
