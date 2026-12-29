package app.hibou.tracker.domain.sport

/** The level a zone gets on the next tap: none, primary, secondary, minor, none again. */
fun nextLevel(level: Involvement?): Involvement? = when (level) {
    null -> Involvement.PRIMARY
    Involvement.PRIMARY -> Involvement.SECONDARY
    Involvement.SECONDARY -> Involvement.MINOR
    Involvement.MINOR -> null
}

/** Sets were recorded for the exercise as it is. Only zones that an import left out can still be set. */
fun Exercise.isEditable(hasSets: Boolean) = isCustom && (!hasSets || zones.isEmpty())

fun canSave(name: String, zones: Map<MuscleZone, Involvement>) = name.isNotBlank() && zones.isNotEmpty()
