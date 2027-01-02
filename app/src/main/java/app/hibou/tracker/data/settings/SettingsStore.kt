package app.hibou.tracker.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.hibou.tracker.domain.addiction.Shown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Training days that a week needs to count in the series. */
val WEEKLY_GOAL_RANGE = 1..7

private const val DEFAULT_WEEKLY_GOAL = 2
private val WEEKLY_GOAL = intPreferencesKey("weekly_goal_days")
private val LAST_ADDICTION = longPreferencesKey("last_addiction_id")
private const val JOURNEY = "journey_"

private fun journeyKey(addictionId: Long) = stringPreferencesKey("$JOURNEY$addictionId")

class SettingsStore(private val store: DataStore<Preferences>) {
    val weeklyGoal = store.data.map { it[WEEKLY_GOAL] ?: DEFAULT_WEEKLY_GOAL }

    /** The addiction chosen last, null if none was. It may be deleted by now. */
    val lastAddictionId = store.data.map { it[LAST_ADDICTION] }

    suspend fun setLastAddictionId(id: Long) {
        store.edit { it[LAST_ADDICTION] = id }
    }

    /** Changes the goal by [days], staying within [WEEKLY_GOAL_RANGE]. */
    suspend fun changeWeeklyGoal(days: Int) {
        store.edit {
            it[WEEKLY_GOAL] = ((it[WEEKLY_GOAL] ?: DEFAULT_WEEKLY_GOAL) + days).coerceIn(WEEKLY_GOAL_RANGE)
        }
    }

    /** What has been shown of the journey of the addiction, null if nothing yet. */
    fun journeyShown(addictionId: Long) = store.data.map { preferences ->
        val parts = preferences[journeyKey(addictionId)].orEmpty().split(':').mapNotNull { it.toLongOrNull() }
        if (parts.size == 2) Shown(parts[0], parts[1]) else null
    }

    // The screens change these two from the main thread. DataStore runs a change in the context it was asked
    // from and holds later writes until then, so a Robolectric test that blocks its main looper to wait for
    // a write of its own would wait forever. Hence Dispatchers.IO.
    suspend fun setJourneyShown(addictionId: Long, shown: Shown) {
        withContext(Dispatchers.IO) {
            store.edit { it[journeyKey(addictionId)] = "${shown.periodStart}:${shown.mark}" }
        }
    }

    suspend fun forgetJourney(addictionId: Long) {
        withContext(Dispatchers.IO) {
            store.edit { it.remove(journeyKey(addictionId)) }
        }
    }

    suspend fun forgetJourneys() {
        store.edit {
            it.asMap().keys.filter { key -> key.name.startsWith(JOURNEY) }.forEach { key -> it.remove(key) }
        }
    }

    /** Both at once. */
    suspend fun replace(weeklyGoal: Int, lastAddictionId: Long?) {
        store.edit {
            it[WEEKLY_GOAL] = weeklyGoal
            if (lastAddictionId == null) it.remove(LAST_ADDICTION) else it[LAST_ADDICTION] = lastAddictionId
        }
    }
}
