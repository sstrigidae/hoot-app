package app.hibou.tracker.domain.sport

private const val GROUP_SIZE = 5

data class RecentAndFrequent(val recent: List<Exercise>, val frequent: List<Exercise>)

/** Frequent is counted in sets and never repeats a recent exercise; on a tie the newer one wins. */
fun recentAndFrequent(exercises: List<Exercise>, sets: List<WorkoutSet>): RecentAndFrequent {
    val known = exercises.associateBy { it.id }
    val used = sets.filter { it.exerciseId in known }.groupBy { it.exerciseId }
    val newestFirst = used.keys.sortedByDescending { id -> used.getValue(id).maxOf { it.at } }
    val frequent = newestFirst.drop(GROUP_SIZE).sortedByDescending { used.getValue(it).size }
    return RecentAndFrequent(
        recent = newestFirst.take(GROUP_SIZE).map(known::getValue),
        frequent = frequent.take(GROUP_SIZE).map(known::getValue),
    )
}

fun lastSets(sets: List<WorkoutSet>): Map<String, WorkoutSet> =
    sets.sortedBy { it.at }.associateBy { it.exerciseId }

fun alphabetical(exercises: List<Exercise>, language: String, collator: Comparator<Any>): List<Exercise> =
    exercises.sortedWith(compareBy(collator) { it.name(language) })

private val APOSTROPHES = Regex("['’ʼ]")
private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

/** The words of a name or a query. Apostrophes are dropped and "ґ" counts as "г". */
fun searchWords(text: String): List<String> =
    text.lowercase()
        .replace('ґ', 'г')
        // Before splitting: "ʼ" counts as a letter.
        .replace(APOSTROPHES, "")
        .split(SEPARATORS)
        .filter { it.isNotEmpty() }

/**
 * Every word of the query has to be in the Ukrainian or in the English name, in any order.
 * The words of the name are joined, so "pullup" finds "Pull-up".
 */
fun Exercise.matches(query: String): Boolean {
    val words = searchWords(query)
    return listOf(nameUk, nameEn).any { name ->
        val joined = searchWords(name).joinToString("")
        words.all { it in joined }
    }
}
