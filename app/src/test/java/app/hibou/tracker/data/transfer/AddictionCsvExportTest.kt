package app.hibou.tracker.data.transfer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.db.ImportCount
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.History
import app.hibou.tracker.domain.addiction.HistoryEntry
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AddictionCsvExportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var database = AppDatabase.open(context)
    private var repository = AddictionRepository(database.addictionDao())
    private val zone = ZoneId.of("Europe/Kyiv")
    private val now = Instant.parse("2020-12-01T00:00:00Z")
    private val names = BuiltinTrigger.entries.associateWith { it.name.lowercase() }

    @After
    fun close() = database.close()

    /** Clocks in Kyiv went from 04:00 back to 03:00 on 25 October 2020. */
    private fun at(local: String, offsetHours: Int = 2): Instant =
        LocalDateTime.parse(local).toInstant(ZoneOffset.ofHours(offsetHours))

    private suspend fun history(): History {
        val addiction = repository.addictions.first().single()
        return repository.history(addiction.id).first()
    }

    private suspend fun export() = addictionCsv("Example, \"A\"", history(), names, zone)

    private suspend fun import(csv: String): ImportCount {
        val parsed = parseAddictionCsv(csv, zone, now) as AddictionCsv.Valid
        return repository.importRelapses(parsed.rows, zone, names.mapValues { listOf(it.value) })
    }

    private fun cleanDatabase() {
        database.close()
        context.deleteDatabase(database.openHelper.databaseName)
        database = AppDatabase.open(context)
        repository = AddictionRepository(database.addictionDao())
    }

    /** Ids differ between databases, so triggers are compared by their shown names. */
    private suspend fun relapses(): List<Triple<Instant, String?, Set<String>>> {
        val history = history()
        val triggers = history.triggers.associate { it.id to (it.name ?: names.getValue(it.builtin!!)) }
        return history.entries.filterIsInstance<HistoryEntry.OfRelapse>().map { entry ->
            Triple(entry.at, entry.relapse.note, entry.triggerIds.map(triggers::getValue).toSet())
        }
    }

    private suspend fun add(id: Long, at: Instant, note: String? = null, vararg triggers: String) {
        val relapseId = repository.addRelapse(id, at)!!
        val all = repository.triggers(id).first()
        val ids = triggers.map { name -> all.first { (it.name ?: names.getValue(it.builtin!!)) == name }.id }
        repository.updateRelapse(relapseId, at, note, ids.toSet())
    }

    private fun assertRoundTrip(fill: suspend (Long) -> Unit) = runBlocking {
        val startAt = at("2020-10-01T08:00:00", 3)
        val id = repository.addAddiction("Example, \"A\"", startAt)!!
        fill(id)
        val expected = relapses()
        val csv = export()
        assertEquals(ImportCount(0, expected.size), import(csv))
        assertEquals(startAt, history().startAt)

        cleanDatabase()
        assertEquals(ImportCount(expected.size, 0), import(csv))
        assertEquals(expected, relapses())
        assertEquals(startAt, history().startAt)
        assertEquals(csv, export())
    }

    @Test
    fun relapsesTextsAndTriggersSurviveARoundTrip() = assertRoundTrip { id ->
        repository.saveTrigger(id, null, "my own, \"quoted\"", names)
        add(id, at("2020-10-03T20:00:00", 3), "a, \"b\"\nsecond line\r\nthird", "stress", "my own, \"quoted\"")
        add(id, at("2020-11-05T10:00:00"))
    }

    @Test
    fun aPeriodWithinTheRepeatedHourSurvives() = assertRoundTrip { id ->
        add(id, at("2020-10-25T03:50:00", 3))
        add(id, at("2020-10-25T03:20:00", 2))
    }

    @Test
    fun aRelapseInTheSecondPassSurvivesAfterAnEarlierStart() = assertRoundTrip { id ->
        add(id, at("2020-10-20T12:00:00", 3))
        add(id, at("2020-10-25T03:30:00", 2))
        add(id, at("2020-10-25T03:40:00", 2))
    }

    @Test
    fun severalTapsOfOneDaySurviveARoundTripAsSeparateRows() = assertRoundTrip { id ->
        add(id, at("2020-10-03T23:00:00", 3), "first")
        add(id, at("2020-10-04T01:00:00", 3), "second")
        add(id, at("2020-10-04T02:00:00", 3))
    }

    @Test
    fun theDaysOfATapAreCountedFromTheTapBeforeItOnTheSameDayToo() = runBlocking {
        val id = repository.addAddiction("Example", at("2020-01-01T12:00:00"))!!
        add(id, at("2020-01-02T12:00:00"))
        add(id, at("2020-01-02T18:00:00"))

        val days = addictionCsv("Example", history(), names, zone).trim().lines().drop(1).map { it.split(',')[4] }

        assertEquals(listOf("1", "0.25"), days)
    }

    @Test
    fun rowsAreNumberedFromTheOldestWithTheirDays() = runBlocking {
        val id = repository.addAddiction("Example", at("2020-01-01T08:00:00"))!!
        add(id, at("2020-01-03T20:00:00"), "text", "stress", "tiredness")
        add(id, at("2020-01-04T04:00:00"))

        assertEquals(
            BOM + "addiction,reset,start,end,days,notes,triggers\r\n" +
                "Example,Reset #1,2020-01-01 08:00:00,2020-01-03 20:00:00,2.5,text,stress;tiredness\r\n" +
                "Example,Reset #2,2020-01-03 20:00:00,2020-01-04 04:00:00,0.33,,\r\n",
            addictionCsv("Example", history(), names, zone),
        )
    }
}
