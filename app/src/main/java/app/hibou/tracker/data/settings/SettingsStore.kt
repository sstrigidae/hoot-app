package app.hibou.tracker.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.map

/** Training days that a week needs to count in the series. */
val WEEKLY_GOAL_RANGE = 1..7

private const val DEFAULT_WEEKLY_GOAL = 2
private val WEEKLY_GOAL = intPreferencesKey("weekly_goal_days")
private val LAST_ADDICTION = longPreferencesKey("last_addiction_id")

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

    /** Both at once. */
    suspend fun replace(weeklyGoal: Int, lastAddictionId: Long?) {
        store.edit {
            it[WEEKLY_GOAL] = weeklyGoal
            if (lastAddictionId == null) it.remove(LAST_ADDICTION) else it[LAST_ADDICTION] = lastAddictionId
        }
    }
}
