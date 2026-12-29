package app.hibou.tracker.domain.addiction

enum class TriggerNameError { EMPTY, SEPARATOR, LINE_BREAK, TAKEN }

/** [others] are the names the other triggers of the addiction are shown with, the hidden ones too. */
fun triggerNameError(name: String, others: List<String>): TriggerNameError? = when {
    name.isBlank() -> TriggerNameError.EMPTY
    // It separates the triggers in CSV.
    ';' in name -> TriggerNameError.SEPARATOR
    '\n' in name || '\r' in name -> TriggerNameError.LINE_BREAK
    others.any { it.equals(name, ignoreCase = true) } -> TriggerNameError.TAKEN
    else -> null
}
