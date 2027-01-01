package app.hibou.tracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.db.ImportCount
import app.hibou.tracker.data.transfer.AddictionCsv
import app.hibou.tracker.data.transfer.addictionCsv
import app.hibou.tracker.data.transfer.parseAddictionCsv
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.distributions
import app.hibou.tracker.domain.addiction.stats
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OneRelapseADayTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = AddictionRepository(database.addictionDao())
    private val zone = ZoneId.of("Europe/Kyiv")
    private val names = BuiltinTrigger.entries.associateWith { it.name.lowercase() }

    @After
    fun close() = database.close()

    private fun at(local: String): Instant = LocalDateTime.parse(local).atZone(zone).toInstant()

    private suspend fun history(id: Long) = repository.history(id, zone).first()

    private suspend fun relapses(id: Long) = history(id).entries.filterIsInstance<HistoryEntry.OfRelapse>()

    private suspend fun stats(id: Long, now: Instant) =
        stats(history(id).startAt, repository.relapses(id).first().map { it.at }, now, zone)

    private suspend fun import(csv: String, now: Instant): ImportCount = repository.importRelapses(
        (parseAddictionCsv(csv, zone, now) as AddictionCsv.Valid).rows, zone, names.mapValues { listOf(it.value) }, now,
    )

    @Test
    fun manyTapsAcrossFourAreTwoDaysAlsoAfterImportingThemAgain() = runBlocking {
        val id = repository.addAddiction("Example", at("2021-01-01T10:00"))!!
        // Every minute from 3:50 to 4:09.
        val taps = (0..19L).map { at("2021-01-04T03:50") + Duration.ofMinutes(it) }
        taps.forEach { repository.addRelapse(id, it) }
        val now = at("2021-01-04T06:09")

        val before = stats(id, now)
        assertEquals(2, before.relapses7Days.last)
        assertEquals(Duration.ofHours(2), before.currentStreak)
        assertEquals(10.0, before.tapsPerRelapseDay.last!!, 0.0)
        assertEquals(
            mapOf(LocalDate.of(2021, 1, 3) to 10, LocalDate.of(2021, 1, 4) to 10),
            distributions(history(id), now, zone).relapseDays,
        )
        // Only 3:50 and 4:00 end a clean period.
        assertEquals(listOf(at("2021-01-04T04:00"), at("2021-01-04T03:50")), relapses(id).filter { it.period != null }.map { it.at })

        assertEquals(ImportCount(0, 20), import(addictionCsv("Example", history(id), names, zone), now))
        assertEquals(before, stats(id, now))
    }

    @Test
    fun tapsOnTheStartDayAreOneRelapse() = runBlocking {
        val id = repository.addAddiction("Example", at("2021-01-03T10:00"))!!
        listOf("2021-01-03T10:00:01", "2021-01-03T15:00", "2021-01-04T03:59:59").forEach { repository.addRelapse(id, at(it)) }

        val stats = stats(id, at("2021-01-04T04:59:59"))

        assertEquals(1, stats.relapses7Days.last)
        assertEquals(listOf(Duration.ofSeconds(1), Duration.ofHours(1)), stats.recentPeriods)
        assertEquals(listOf(null, null, Duration.ofSeconds(1)), relapses(id).map { it.period?.duration(it.at) })
    }

    @Test
    fun deletingTheFirstTapOfADayMovesThePeriodToTheNextOne() = runBlocking {
        val id = repository.addAddiction("Example", at("2021-01-01T10:00"))!!
        val first = repository.addRelapse(id, at("2021-01-03T10:00"))!!
        repository.addRelapse(id, at("2021-01-03T20:00"))

        repository.deleteRelapse(first)

        val entry = relapses(id).single()
        assertEquals(at("2021-01-03T20:00"), entry.period!!.end)
        assertEquals(1, entry.timesInDay)
    }

    /** Spec 9 with a made up file: 25 resets on different days, the last at 26.12.2026 22:51:54. */
    @Test
    fun aFileOfResetsOnDifferentDaysGivesOneRelapseForEach() = runBlocking {
        val last = LocalDateTime.parse("2026-12-26T22:51:54")
        fun text(time: LocalDateTime) = time.toString().replace('T', ' ')
        val ends = (24 downTo 0L).map { last.minusDays(it * 7) }
        val rows = ends.mapIndexed { index, end ->
            "Porn,Reset #${index + 1},${text(end.minusDays(7))},${text(end)},7,"
        }
        val csv = "addiction,reset,start,end,days,notes\n" + rows.joinToString("\n")
        val now = at("2027-01-01T12:00")

        assertEquals(ImportCount(25, 0), import(csv, now))
        assertEquals(ImportCount(0, 25), import(csv, now))

        val id = repository.addictions.first().single().id
        val data = distributions(history(id), now, zone)
        assertEquals(25, data.relapses)
        assertEquals(Duration.between(at("2026-12-26T22:51:54"), now), stats(id, now).currentStreak)
    }
}
