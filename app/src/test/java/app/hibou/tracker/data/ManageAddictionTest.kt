package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.TriggerNameError
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        assertEquals(12, triggers().size)
    }

    @Test
    fun addsATriggerToOneAddiction() {
        assertNull(save(null, " Rain "))

        assertEquals("Rain", triggers().last().name)
        assertNull(triggers().last().builtin)
        assertEquals(13, triggers().size)
        assertEquals(12, triggers(other).size)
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

    private suspend fun addAlcohol() = repository.addAddiction("Alcohol", start)

    @Test
    fun aPresetIsAddedOnceAndItsNamesAreTakenInBothLanguages() = runBlocking {
        val preset = checkNotNull(addAlcohol())

        assertNull(addAlcohol())
        for (name in listOf("Alcohol", "алкоголь")) {
            assertNull(repository.addAddiction(name, start))
            assertFalse(repository.renameAddiction(id, name))
        }

        assertEquals(listOf("Example", "Another example", "Alcohol"), names())
        assertEquals(preset, repository.findAddiction("Алкоголь"))
    }

    @Test
    fun aTypedNameOfAPresetIsThatPreset() = runBlocking {
        assertNotNull(repository.addAddiction("порно", start))
        assertTrue(repository.renameAddiction(id, " АЛКОГОЛЬ "))

        assertEquals(
            listOf(AddictionPreset.ALCOHOL, null, AddictionPreset.PORN),
            repository.addictions.first().map { it.preset },
        )
        assertEquals(15, triggers().size)
    }

    @Test
    fun anAddictionRenamedToAPresetGetsWhatItMissesOnce() = runBlocking {
        save(null, "свято")
        val relapse = checkNotNull(repository.addRelapse(id, at))
        val alcohol = triggers().single { it.builtin == BuiltinTrigger.ALCOHOL }.id
        repository.updateRelapse(relapse, at, null, setOf(alcohol))

        assertTrue(repository.renameAddiction(id, "Алкоголь"))
        val renamed = triggers()
        assertTrue(repository.renameAddiction(id, "Beer"))
        assertTrue(repository.renameAddiction(id, "Alcohol"))

        assertEquals(
            listOf(BuiltinTrigger.FRIENDS_POUR, BuiltinTrigger.AFTER_WORK),
            renamed.drop(13).map { it.builtin },
        )
        assertEquals(listOf(alcohol), renamed.filter { it.hidden }.map { it.id })
        assertEquals(renamed, triggers())
        val entry = repository.history(id).first().entries.single() as HistoryEntry.OfRelapse
        assertEquals(setOf(alcohol), entry.triggerIds)
    }

    @Test
    fun aRenamedTriggerOfTheSameMeaningStaysShown() = runBlocking {
        val alcohol = triggers().single { it.builtin == BuiltinTrigger.ALCOHOL }.id
        save(alcohol, "Wine")

        assertTrue(repository.renameAddiction(id, "Alcohol"))

        assertFalse(triggers().single { it.id == alcohol }.hidden)
    }

    @Test
    fun aRenamedPresetComesBackWithItsName() = runBlocking {
        val preset = checkNotNull(addAlcohol())

        assertTrue(repository.renameAddiction(preset, "Beer"))
        assertTrue(repository.renameAddiction(preset, "Алкоголь"))
        assertTrue(repository.renameAddiction(preset, "alcohol"))

        assertEquals(AddictionPreset.ALCOHOL, repository.addictions.first().last().preset)
    }

    @Test
    fun aCustomAddictionNamedLikeATakenPresetStaysAsItIs() = runBlocking {
        // Both are there only after an update that found two of the same name.
        database.openHelper.writableDatabase
            .execSQL("INSERT INTO addiction VALUES (9, 'алкоголь', ${start.epochSecond}, NULL, NULL)")
        assertTrue(repository.renameAddiction(id, "Beer"))
        assertNull(addAlcohol())
        database.openHelper.writableDatabase.execSQL("UPDATE addiction SET preset = 'ALCOHOL' WHERE id = $id")

        for (name in listOf("алкоголь", "Alcohol")) assertFalse(repository.renameAddiction(9, name))

        assertNull(repository.addictions.first().last().preset)
    }

    @Test
    fun theOwlKeepsItsColourThroughARenameToAPreset() = runBlocking {
        val coffee = checkNotNull(repository.addAddiction("Tea", start, PaletteColor.TEAL))
        suspend fun owl() = repository.addictions.first().single { it.id == coffee }

        assertEquals(PaletteColor.TEAL, owl().owlColor)

        repository.setOwlColor(coffee, PaletteColor.PINK)
        assertEquals(PaletteColor.PINK, owl().owlColor)
        assertNull(repository.addictions.first().first().owlColor)

        repository.setOwlColor(coffee, null)
        assertNull(owl().owlColor)
        repository.setOwlColor(coffee, PaletteColor.PINK)

        assertTrue(repository.renameAddiction(coffee, "Alcohol"))

        assertEquals(AddictionPreset.ALCOHOL, owl().preset)
        assertEquals(PaletteColor.PINK, owl().owlColor)
    }

    @Test
    fun aRenamedPresetBecomesCustomAndFreesThePreset() = runBlocking {
        val preset = checkNotNull(addAlcohol())
        val before = triggers(preset)

        assertTrue(repository.renameAddiction(preset, "Beer"))

        val renamed = repository.addictions.first().last()
        assertEquals("Beer", renamed.name)
        assertNull(renamed.preset)
        assertEquals(before, triggers(preset))
        assertNotNull(addAlcohol())
    }
}
