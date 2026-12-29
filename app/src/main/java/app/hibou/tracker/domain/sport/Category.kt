package app.hibou.tracker.domain.sport

enum class Category(val zones: Set<MuscleZone>) {
    CHEST(setOf(MuscleZone.CHEST)),
    BACK(setOf(MuscleZone.LATS, MuscleZone.TRAPS, MuscleZone.LOWER_BACK)),
    SHOULDERS(setOf(MuscleZone.FRONT_DELT, MuscleZone.SIDE_DELT, MuscleZone.REAR_DELT)),
    ARMS(setOf(MuscleZone.BICEPS, MuscleZone.TRICEPS, MuscleZone.FOREARMS)),
    ABS(setOf(MuscleZone.CORE)),
    LEGS(setOf(MuscleZone.GLUTES, MuscleZone.QUADS, MuscleZone.HAMSTRINGS, MuscleZone.CALVES)),
}

/** The zones of the strongest level the exercise has: primary, else secondary, else minor. */
fun Exercise.mainZones(): Set<MuscleZone> {
    val strongest = zones.values.minOrNull()
    return zones.filterValues { it == strongest }.keys
}

/** The levels the exercise has, strongest first, each with its zones. */
fun Exercise.zonesByLevel(): Map<Involvement, List<MuscleZone>> =
    zones.keys.sorted().groupBy { zones.getValue(it) }.toSortedMap()

fun Exercise.categories(): List<Category> {
    val main = mainZones()
    return Category.entries.filter { category -> main.any { it in category.zones } }
}
