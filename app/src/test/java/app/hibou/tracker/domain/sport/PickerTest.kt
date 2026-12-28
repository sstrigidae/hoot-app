package app.hibou.tracker.domain.sport

import android.icu.text.Collator
import java.time.Instant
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

    private fun collator(language: String) = Collator.getInstance(Locale.forLanguageTag(language))

    @Test
    fun noSetsMeansNoGroups() {
        assertEquals(RecentAndFrequent(emptyList(), emptyList()), recentAndFrequent(exercises, emptyList()))
    }

    @Test
    fun recentIsNewestFirstAndFrequentDoesNotRepeatIt() {
        // e1..e12 used in this order; e2 has 3 sets, e4 has 2, e12 has many but is already recent.
        val sets = (1..12).map { set("e$it", it.toLong()) } +
            listOf(set("e2", 0), set("e2", 0), set("e4", 0)) + List(9) { set("e12", 0) }

        val groups = recentAndFrequent(exercises, sets.shuffled())

        assertEquals(listOf("e12", "e11", "e10", "e9", "e8"), groups.recent.map { it.id })
        assertEquals(listOf("e2", "e4", "e7", "e6", "e5"), groups.frequent.map { it.id })
    }

    @Test
    fun unknownExercisesAreSkipped() {
        val groups = recentAndFrequent(exercises, listOf(set("gone", 2), set("e1", 1)))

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
}
