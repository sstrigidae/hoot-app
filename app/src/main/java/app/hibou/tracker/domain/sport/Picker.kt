package app.hibou.tracker.domain.sport

import java.time.Instant
import java.time.ZoneId

private const val RECENT_SIZE = 10
private const val FREQUENT_WINDOW_DAYS = 60L
private const val FREQUENT_MIN_DAYS = 2

data class RecentAndFrequent(val recent: List<Exercise>, val frequent: List<Exercise>)

/**
 * Frequent is every other exercise done on at least two days of the last 60, today included.
 * More days go first; on a tie the one done later wins.
 */
fun recentAndFrequent(
    exercises: List<Exercise>,
    sets: List<WorkoutSet>,
    now: Instant,
    zone: ZoneId,
): RecentAndFrequent {
    val known = exercises.associateBy { it.id }
    val used = sets.filter { it.exerciseId in known }.groupBy { it.exerciseId }
    val newestFirst = used.keys.sortedByDescending { id -> used.getValue(id).maxOf { it.at } }
    val firstDay = dayOf(now, zone).minusDays(FREQUENT_WINDOW_DAYS - 1)
    val days = used.mapValues { (_, own) ->
        own.map { dayOf(it.at, zone) }.filter { it >= firstDay }.distinct().size
    }
    // The sort is stable, so equal day counts stay newest first.
    val frequent = newestFirst.drop(RECENT_SIZE)
        .filter { days.getValue(it) >= FREQUENT_MIN_DAYS }
        .sortedByDescending { days.getValue(it) }
    return RecentAndFrequent(
        recent = newestFirst.take(RECENT_SIZE).map(known::getValue),
        frequent = frequent.map(known::getValue),
    )
}

fun lastSets(sets: List<WorkoutSet>): Map<String, WorkoutSet> =
    sets.sortedBy { it.at }.associateBy { it.exerciseId }

fun alphabetical(exercises: List<Exercise>, language: String, collator: Comparator<Any>): List<Exercise> =
    exercises.sortedWith(compareBy(collator) { it.name(language) })

private const val APOSTROPHES = "'’ʼ"

/** A word as it is compared, with the position of each of its letters in the original text. */
private class Word(val text: String, val positions: List<Int>)

/** Apostrophes are dropped, "ґ" counts as "г", anything but letters and digits ends a word. */
private fun words(text: String): List<Word> {
    val result = mutableListOf<Word>()
    val letters = StringBuilder()
    val positions = mutableListOf<Int>()
    fun endWord() {
        if (letters.isEmpty()) return
        result += Word(letters.toString(), positions.toList())
        letters.clear()
        positions.clear()
    }
    text.forEachIndexed { index, char ->
        when {
            // Checked first: "ʼ" counts as a letter.
            char in APOSTROPHES -> Unit
            char.isLetterOrDigit() -> {
                val lower = char.lowercaseChar()
                letters.append(if (lower == 'ґ') 'г' else lower)
                positions += index
            }
            else -> endWord()
        }
    }
    endWord()
    return result
}

fun searchWords(text: String): List<String> = words(text).map { it.text }

/**
 * Where the query is in the name, or null if some word of it is not there. A word of the query
 * is found inside a word of the name, or across words only from the start of one: "pullup" finds
 * "Pull-up", but "гак" does not find "Тяга каната".
 */
fun matchRanges(name: String, query: String): List<IntRange>? {
    val words = words(name)
    return searchWords(query).map { part ->
        val inside = words.firstOrNull { part in it.text }
        val positions = if (inside != null) {
            val start = inside.text.indexOf(part)
            inside.positions.subList(start, start + part.length)
        } else {
            val from = words.indices.firstOrNull { index ->
                words.drop(index).joinToString("") { it.text }.startsWith(part)
            } ?: return null
            words.drop(from).flatMap { it.positions }.take(part.length)
        }
        positions.first()..positions.last()
    }
}

/**
 * [otherName] is the name in the other language, set only when the query is not in the shown one;
 * [ranges] point into it then, and into the shown name otherwise.
 */
data class SearchResult(val exercise: Exercise, val otherName: String?, val ranges: List<IntRange>)

/** Looks in both names. Exercises already done go first, each part keeps the order of [catalog]. */
fun search(catalog: List<Exercise>, query: String, language: String, done: Set<String>): List<SearchResult> =
    catalog.mapNotNull { exercise ->
        val shown = exercise.name(language)
        matchRanges(shown, query)?.let { return@mapNotNull SearchResult(exercise, null, it) }
        val other = if (shown == exercise.nameUk) exercise.nameEn else exercise.nameUk
        matchRanges(other, query)?.let { SearchResult(exercise, other, it) }
    }.sortedBy { it.exercise.id !in done }
