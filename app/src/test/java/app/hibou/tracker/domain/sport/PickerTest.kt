package app.hibou.tracker.domain.sport

import android.icu.text.Collator
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Robolectric for the ICU collator the app uses; the JDK one sorts "ґ" together with "г".
@RunWith(RobolectricTestRunner::class)
class PickerTest {
    private val start = Instant.parse("2020-01-01T08:00:00Z")

    private fun exercise(id: String, uk: String = id, en: String = id) =
        Exercise(id, uk, en, ExerciseType.BODYWEIGHT_REPS, emptyMap())

    private fun set(id: String, minute: Long) =
        WorkoutSet(exerciseId = id, at = start.plusSeconds(minute * 60), reps = 1)

    private val exercises = (1..12).map { exercise("e$it") }

    private val benchPress = exercise("bench_press", "Жим штанги лежачи", "Barbell bench press")

    private fun Exercise.matches(query: String) =
        matchRanges(nameUk, query) != null || matchRanges(nameEn, query) != null

    private fun collator(language: String) = Collator.getInstance(Locale.forLanguageTag(language))

    private val zone = ZoneId.of("Europe/Kyiv")
    private val today = LocalDate.of(2020, 6, 30)

    private fun at(daysAgo: Long, time: String = "12:00") =
        today.minusDays(daysAgo).atTime(LocalTime.parse(time)).atZone(zone).toInstant()

    private fun setAgo(id: String, daysAgo: Long, time: String = "12:00") =
        WorkoutSet(exerciseId = id, at = at(daysAgo, time), reps = 1)

    // Ten newer exercises, so the ones under test do not fit into the recent group.
    private val fillers = (1..10).map { exercise("r$it") }
    private val fillerSets = (1..10).map { setAgo("r$it", 0, "%02d:00".format(it)) }

    private fun frequent(vararg sets: WorkoutSet) =
        recentAndFrequent(exercises + fillers, fillerSets + sets, at(0, "23:00"), zone).frequent.map { it.id }

    @Test
    fun noSetsMeansNoGroups() {
        assertEquals(
            RecentAndFrequent(emptyList(), emptyList()),
            recentAndFrequent(exercises, emptyList(), at(0), zone),
        )
    }

    @Test
    fun recentIsTheTenNewest() {
        val sets = (1..12).map { setAgo("e$it", 13L - it) }

        val groups = recentAndFrequent(exercises, sets.shuffled(), at(0), zone)

        assertEquals((12 downTo 3).map { "e$it" }, groups.recent.map { it.id })
        assertEquals(emptyList<Exercise>(), groups.frequent)
    }

    @Test
    fun recentIsNotRepeatedInFrequent() {
        val sets = (1..3).flatMap { listOf(setAgo("e1", it.toLong())) }

        val groups = recentAndFrequent(exercises, sets, at(0), zone)

        assertEquals(listOf("e1"), groups.recent.map { it.id })
        assertEquals(emptyList<Exercise>(), groups.frequent)
    }

    @Test
    fun frequentNeedsTwoDifferentDays() {
        val tenSetsOfOneDay = Array(10) { setAgo("e1", 3) }
        // 03:59 still belongs to the day before, so this is one day too.
        val aroundMidnight = arrayOf(setAgo("e2", 4, "22:00"), setAgo("e2", 3, "03:59"))
        val twoDays = arrayOf(setAgo("e3", 4, "22:00"), setAgo("e3", 3, "04:00"))

        assertEquals(listOf("e3"), frequent(*tenSetsOfOneDay, *aroundMidnight, *twoDays))
    }

    @Test
    fun frequentCountsTodayAndThe59DaysBefore() {
        val inside = arrayOf(setAgo("e1", 59, "04:00"), setAgo("e1", 1))
        val outside = arrayOf(setAgo("e2", 59, "03:59"), setAgo("e2", 1))

        assertEquals(listOf("e1"), frequent(*inside, *outside))
    }

    @Test
    fun moreDaysGoFirstThenTheOneDoneLater() {
        val threeDays = arrayOf(setAgo("e1", 30), setAgo("e1", 20), setAgo("e1", 10))
        val older = arrayOf(setAgo("e2", 9), setAgo("e2", 8))
        val newer = arrayOf(setAgo("e3", 9), setAgo("e3", 7))

        assertEquals(listOf("e1", "e3", "e2"), frequent(*older, *threeDays, *newer))
    }

    @Test
    fun weeklyExerciseStaysAndThereIsNoLimit() {
        val weekly = exercises.flatMap { listOf(setAgo(it.id, 7), setAgo(it.id, 14)) }

        assertEquals(exercises.size, frequent(*weekly.toTypedArray()).size)
    }

    @Test
    fun unknownExercisesAreSkipped() {
        val groups = recentAndFrequent(exercises, listOf(set("gone", 2), set("e1", 1)), at(0), zone)

        assertEquals(listOf("e1"), groups.recent.map { it.id })
    }

    @Test
    fun lastSetIsTheNewestOfEachExercise() {
        val sets = listOf(set("e1", 3), set("e2", 1), set("e1", 2))

        assertEquals(mapOf("e1" to set("e1", 3), "e2" to set("e2", 1)), lastSets(sets))
    }

    @Test
    fun ukrainianLettersAreInAlphabetOrder() {
        val names = listOf("Яблуко", "Інша", "Ґава", "Йога", "Дах", "Гак", "Жим", "Икло")

        val sorted = alphabetical(names.map { exercise(it, uk = it) }, "uk", collator("uk"))

        assertEquals(
            listOf("Гак", "Ґава", "Дах", "Жим", "Икло", "Інша", "Йога", "Яблуко"),
            sorted.map { it.nameUk },
        )
    }

    @Test
    fun englishIsSortedByEnglishName() {
        val sorted = alphabetical(
            listOf(exercise("1", "А", "Squat"), exercise("2", "Б", "Dip")),
            "en",
            collator("en"),
        )

        assertEquals(listOf("Dip", "Squat"), sorted.map { it.nameEn })
    }

    @Test
    fun searchFindsBothNamesIgnoringCaseAnywhere() {
        assertTrue(benchPress.matches("ШТАНГ"))
        assertTrue(benchPress.matches("ench pre"))
        assertFalse(benchPress.matches("присід"))
    }

    @Test
    fun hyphensAndSpacesDoNotMatter() {
        for (query in listOf("bench-press", "bench press", "benchpress", " Bench - press ")) {
            assertTrue(query, benchPress.matches(query))
        }
        val pullUp = exercise("pull_up", "Підтягування", "Pull-up")
        assertTrue(pullUp.matches("pull up"))
        assertTrue(pullUp.matches("pullup"))
    }

    @Test
    fun wordOrderDoesNotMatter() {
        assertTrue(benchPress.matches("press bench"))
        assertTrue(benchPress.matches("лежачи жим"))
        assertFalse(benchPress.matches("bench squat"))
    }

    @Test
    fun allWordsHaveToBeInTheSameName() {
        assertFalse(benchPress.matches("жим bench"))
    }

    @Test
    fun apostrophesDoNotMatter() {
        for (stored in listOf("'", "’", "ʼ")) {
            val exercise = exercise("x", "М${stored}язи")
            for (typed in listOf("'", "’", "ʼ")) {
                assertTrue(exercise.matches("м${typed}я"))
            }
            assertTrue(exercise.matches("мяз"))
        }
    }

    @Test
    fun punctuationAndGheAreIgnored() {
        assertTrue(exercise("1", "Згинання зап’ясть").matches("запясть"))
        val pistol = exercise("2", "Присідання «пістолетик»")
        assertTrue(pistol.matches("пістолетик"))
        assertTrue(pistol.matches("\"пістолетик\""))
        val goblet = exercise("3", "Ґоблет-присідання")
        assertTrue(goblet.matches("гоблет"))
        assertTrue(goblet.matches("ґоблет"))
        for (query in listOf("bench–press", "bench — press")) {
            assertTrue(query, benchPress.matches(query))
        }
    }

    @Test
    fun aWordDoesNotMatchAcrossTheMiddleOfTwoWords() {
        val facePull = exercise("face_pull", "Тяга каната до обличчя", "Face pull")
        assertFalse(facePull.matches("гак"))
        assertFalse(facePull.matches("ґак"))
        assertFalse(facePull.matches("cepull"))
        assertTrue(facePull.matches("тягаканата"))
        assertTrue(facePull.matches("facepull"))
    }

    @Test
    fun matchRangesPointIntoTheOriginalName() {
        assertEquals(listOf(8..12, 14..18), matchRanges("Barbell bench press", "bench-press"))
        assertEquals(listOf(8..18), matchRanges("Barbell bench press", "benchpress"))
        assertEquals(listOf(0..6), matchRanges("Pull-up", "pullup"))
        assertEquals(listOf(9..14), matchRanges("Згинання зап’ясть", "запяс"))
        assertEquals(null, matchRanges("Pull-up", "dip"))
    }

    @Test
    fun otherNameIsGivenOnlyWhenTheShownOneDoesNotMatch() {
        assertEquals(
            listOf(SearchResult(benchPress, "Barbell bench press", listOf(8..12))),
            search(listOf(benchPress), "bench", "uk", emptySet()),
        )
        assertEquals(
            listOf(SearchResult(benchPress, "Жим штанги лежачи", listOf(0..2))),
            search(listOf(benchPress), "жим", "en", emptySet()),
        )
        assertEquals(
            listOf(SearchResult(benchPress, null, listOf(0..2))),
            search(listOf(benchPress), "жим", "uk", emptySet()),
        )
    }

    @Test
    fun doneExercisesGoFirstAndEachPartKeepsTheOrder() {
        val catalog = listOf("a", "b", "c", "d").map { exercise(it, en = "dip $it") }

        val found = search(catalog, "dip", "en", setOf("d", "b"))

        assertEquals(listOf("b", "d", "a", "c"), found.map { it.exercise.id })
    }
}
