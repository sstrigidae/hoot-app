package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.COMMON_TRIGGERS
import app.hibou.tracker.domain.addiction.Relapse
import app.hibou.tracker.domain.addiction.ownTriggers
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AddictionRepositoryTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = AddictionRepository(database.addictionDao())
    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private val at = Instant.parse("2020-01-03T20:00:00Z")

    @After
    fun close() = database.close()

    private fun count(table: String): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use {
            it.moveToFirst()
            it.getInt(0)
        }

    @Test
    fun newAddictionHasTheStartingTriggers() = runBlocking {
        val id = repository.addAddiction("Example", start)!!

        assertEquals(listOf(Addiction(id, "Example", start)), repository.addictions.first())
        val triggers = repository.triggers(id).first()
        assertEquals(12, triggers.size)
        assertEquals(COMMON_TRIGGERS, triggers.map { it.builtin })
        assertTrue(triggers.all { it.name == null && !it.hidden })
    }

    @Test
    fun smokingGetsItsOwnTriggers() = runBlocking {
        val id = repository.addAddiction("Куріння", start)!!

        val triggers = repository.triggers(id).first()
        assertEquals(16, triggers.count { !it.hidden })
        assertEquals(COMMON_TRIGGERS + ownTriggers(AddictionPreset.SMOKING), triggers.map { it.builtin })
    }

    @Test
    fun theTriggerOfTheAddictionItselfIsHidden() = runBlocking {
        val id = repository.addAddiction("Алкоголь", start)!!

        val triggers = repository.triggers(id).first()
        assertEquals(15, triggers.size)
        assertEquals(listOf(BuiltinTrigger.ALCOHOL), triggers.filter { it.hidden }.map { it.builtin })
    }

    @Test
    fun takenNameIsRefused() = runBlocking {
        val id = repository.addAddiction("Example", start)!!

        assertNull(repository.addAddiction("Example", at))

        assertEquals(listOf(Addiction(id, "Example", start)), repository.addictions.first())
        assertEquals(12, count("trigger"))
    }

    @Test
    fun secondRelapseAtTheSameTimeIsRefused() = runBlocking {
        val id = repository.addAddiction("Example", start)!!
        val other = repository.addAddiction("Another example", start)!!
        val relapse = repository.addRelapse(id, at)!!

        // The same second.
        assertNull(repository.addRelapse(id, at.plusMillis(500)))
        assertNotNull(repository.addRelapse(other, at))

        assertEquals(listOf(Relapse(relapse, at, null)), repository.relapses(id).first())
    }

    @Test
    fun deletingAnAddictionLeavesTheOthers() = runBlocking {
        val gone = repository.addAddiction("Example", start)!!
        val kept = repository.addAddiction("Another example", start)!!
        for (id in listOf(gone, kept)) {
            val relapse = repository.addRelapse(id, at)
            val trigger = repository.triggers(id).first().first().id
            database.openHelper.writableDatabase.run {
                execSQL("INSERT INTO relapse_trigger VALUES ($relapse, $trigger)")
                execSQL("INSERT INTO urge (id, addiction_id, at) VALUES ($id, $id, ${at.epochSecond})")
                execSQL("INSERT INTO urge_trigger VALUES ($id, $trigger)")
            }
        }
        val relapses = repository.relapses(kept).first()
        val triggers = repository.triggers(kept).first()

        repository.deleteAddiction(gone)

        assertEquals(listOf(kept), repository.addictions.first().map { it.id })
        assertEquals(relapses, repository.relapses(kept).first())
        assertEquals(triggers, repository.triggers(kept).first())
        assertEquals(1, count("relapse"))
        assertEquals(12, count("trigger"))
        assertEquals(1, count("relapse_trigger"))
        assertEquals(1, count("urge"))
        assertEquals(1, count("urge_trigger"))
    }
}
