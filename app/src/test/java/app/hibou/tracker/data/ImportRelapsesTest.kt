package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.db.ImportCount
import app.hibou.tracker.data.transfer.AddictionCsvRow
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.COMMON_TRIGGERS
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.stats
import app.hibou.tracker.ui.addiction.allBuiltinTriggerNames
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImportRelapsesTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = AddictionRepository(database.addictionDao())
    private val zone = ZoneId.of("Europe/Kyiv")
    private val names = BuiltinTrigger.entries.associateWith { listOf(it.name.lowercase()) }

    @After
    fun close() = database.close()

    private fun day(day: Int) = Instant.parse("2020-01-01T08:00:00Z").plus(Duration.ofDays(day - 1L))

    private fun row(start: Int, end: Int, note: String? = null, triggers: List<String> = emptyList()) =
        AddictionCsvRow("Example", day(start), day(end), note, triggers)

    private suspend fun import(vararg rows: AddictionCsvRow) = repository.importRelapses(rows.toList(), zone, names)

    private suspend fun example() = repository.addictions.first().single { it.name == "Example" }

    private suspend fun relapses() = repository.relapses(example().id).first()

    @Test
    fun anUnknownAddictionIsCreatedWithTheStartingTriggers() = runBlocking {
        val other = repository.addAddiction("Another example", day(1))!!

        assertEquals(ImportCount(2, 0), import(row(3, 5, "text"), row(1, 2)))

        assertEquals(day(1), example().startAt)
        assertEquals(listOf(day(2) to null, day(5) to "text"), relapses().map { it.at to it.note })
        assertEquals(COMMON_TRIGGERS, repository.triggers(example().id).first().map { it.builtin })
        assertEquals(emptyList<Any>(), repository.relapses(other).first())
    }

    @Test
    fun theStreakGoesFromTheLastEndAndGapsAreIgnored() = runBlocking {
        import(row(1, 2), row(4, 6))

        val stats = stats(example().startAt, relapses().map { it.at }, day(9), ZoneOffset.UTC)

        assertEquals(Duration.ofDays(3), stats.currentStreak)
        assertEquals(Duration.ofDays(4), stats.bestStreak)
    }

    @Test
    fun theSameRowsAddNothingAgain() = runBlocking {
        val rows = arrayOf(row(1, 2, "text", listOf("stress", "my own")), row(2, 4))
        import(*rows)
        val history = repository.history(example().id).first()

        assertEquals(ImportCount(0, 2), import(*rows))

        assertEquals(history, repository.history(example().id).first())
    }

    @Test
    fun aRepeatedEndInTheFileIsSkipped() = runBlocking {
        assertEquals(ImportCount(1, 1), import(row(1, 3, "first"), row(2, 3, "second")))

        assertEquals("first", relapses().single().note)
    }

    @Test
    fun theSameLocalTimeIsTheSameRelapse() = runBlocking {
        // The clock goes from 4:00 back to 3:00, so there are two of 3:30.
        val first = Instant.parse("2020-10-25T00:30:00Z")
        val id = repository.addAddiction("Example", day(1))!!
        repository.addRelapse(id, first.plus(Duration.ofHours(1)))

        assertEquals(ImportCount(0, 1), import(AddictionCsvRow("Example", day(1), first, null, emptyList())))
    }

    @Test
    fun relapsesGoBetweenTheExistingOnesAndTheStartOnlyMovesBack() = runBlocking {
        val id = repository.addAddiction("Example", day(5))!!
        repository.addRelapse(id, day(6))
        repository.addRelapse(id, day(10))

        import(row(6, 8))
        assertEquals(Addiction(id, "Example", day(5)), example())
        assertEquals(listOf(day(6), day(8), day(10)), relapses().map { it.at })

        import(row(1, 3))
        assertEquals(Addiction(id, "Example", day(1)), example())
        assertEquals(listOf(day(3), day(6), day(8), day(10)), relapses().map { it.at })
    }

    @Test
    fun triggersAreFoundByTheShownNameOrCreated() = runBlocking {
        import(row(1, 2, triggers = listOf("Stress", "my own", "stress")), row(2, 3, triggers = listOf("my own")))

        val history = repository.history(example().id).first()

        val triggers = history.triggers
        assertEquals(COMMON_TRIGGERS.size + 1, triggers.size)
        val stress = triggers.single { it.builtin == BuiltinTrigger.STRESS }.id
        val own = triggers.single { it.name == "my own" }.id
        assertEquals(
            listOf(setOf(own), setOf(stress, own)),
            history.entries.map { (it as HistoryEntry.OfRelapse).triggerIds },
        )
    }

    @Test
    fun aStartingTriggerIsFoundInEitherLanguageAfterACustomOne() = runBlocking {
        val id = repository.addAddiction("Example", day(1))!!
        val names = allBuiltinTriggerNames()
        repository.saveTrigger(id, null, "Стрес", names.mapValues { it.value.last() })

        repository.importRelapses(listOf(row(1, 2, triggers = listOf("втома", "Boredom", "Стрес"))), zone, names)

        val history = repository.history(id).first()
        assertEquals(COMMON_TRIGGERS.size + 1, history.triggers.size)
        val marked = (history.entries.single() as HistoryEntry.OfRelapse).triggerIds
        assertEquals(
            setOf(BuiltinTrigger.TIREDNESS to null, BuiltinTrigger.BOREDOM to null, null to "Стрес"),
            history.triggers.filter { it.id in marked }.map { it.builtin to it.name }.toSet(),
        )
    }

    @Test
    fun aFailureInTheMiddleLeavesNothing() = runBlocking {
        val id = repository.addAddiction("Example", day(5))!!
        val rows = listOf(row(1, 2), row(2, 3, triggers = listOf("stress")))

        // Without the names of the starting triggers the second row fails.
        assertThrows(NoSuchElementException::class.java) {
            runBlocking { repository.importRelapses(rows, zone, emptyMap()) }
        }

        assertEquals(Addiction(id, "Example", day(5)), example())
        assertEquals(emptyList<Any>(), relapses())
    }

    private fun named(name: String, end: Int) = AddictionCsvRow(name, day(1), day(end), null, emptyList())

    @Test
    fun aPresetIsTheSameAddictionInEitherLanguage() = runBlocking {
        val id = repository.addAddiction("Alcohol", day(1))!!
        repository.addRelapse(id, day(2))

        assertEquals(ImportCount(2, 1), import(named("Алкоголь", 2), named("Алкоголь", 3), named(" ALCOHOL ", 4)))

        assertEquals(id, repository.addictions.first().single().id)
        assertEquals(listOf(day(2), day(3), day(4)), repository.relapses(id).first().map { it.at })
    }

    @Test
    fun anUnknownAddictionNamedLikeAPresetBecomesIt() = runBlocking {
        import(named("порно", 2), named("Pornography", 3))

        val addiction = repository.addictions.first().single()
        assertEquals(AddictionPreset.PORN, addiction.preset)
        assertEquals(2, repository.relapses(addiction.id).first().size)
    }

    @Test
    fun aCustomAddictionIsFoundByItsOwnNameFirst() = runBlocking {
        // An update leaves it custom beside the preset, which can be deleted later.
        val custom = 8L
        database.openHelper.writableDatabase
            .execSQL("INSERT INTO addiction VALUES ($custom, 'Porn', ${day(1).epochSecond}, NULL, NULL)")
        assertEquals(ImportCount(1, 0), import(named("Порно", 2)))
        assertEquals(Addiction(custom, "Porn", day(1)), repository.addictions.first().single())

        database.openHelper.writableDatabase
            .execSQL("INSERT INTO addiction VALUES (9, 'порно', ${day(1).epochSecond}, 'PORN', NULL)")
        assertEquals(ImportCount(0, 1), import(named("Porn", 2)))
        assertEquals(ImportCount(1, 0), import(named("Порнографія", 2)))
        assertEquals(1, repository.relapses(custom).first().size)
        assertEquals(1, repository.relapses(9).first().size)
    }

    @Test
    fun onlyAnImportedRelapseAfterTheOpenUrgeAnswersIt() = runBlocking {
        val id = repository.addAddiction("Example", day(1))!!
        val urge = repository.addUrge(id, day(5))
        val hour = Duration.ofHours(1)
        suspend fun import(end: Instant) = repository.importRelapses(
            listOf(AddictionCsvRow("Example", day(1), end, null, emptyList())), zone, names, now = day(5) + hour,
        )

        import(day(4))
        assertEquals(null, repository.urge(urge).first()!!.outcome)
        import(day(5) + hour)
        assertEquals(UrgeOutcome.RELAPSED, repository.urge(urge).first()!!.outcome)
    }
}
