package app.hibou.tracker.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.map

/** Training days that a week needs to count in the series. */
val WEEKLY_GOAL_RANGE = 1..7

private const val DEFAULT_WEEKLY_GOAL = 2
private val WEEKLY_GOAL = intPreferencesKey("weekly_goal_days")

class SettingsStore(private val store: DataStore<Preferences>) {
    val weeklyGoal = store.data.map { it[WEEKLY_GOAL] ?: DEFAULT_WEEKLY_GOAL }

    /** Changes the goal by [days], staying within [WEEKLY_GOAL_RANGE]. */
    suspend fun changeWeeklyGoal(days: Int) {
        store.edit {
            it[WEEKLY_GOAL] = ((it[WEEKLY_GOAL] ?: DEFAULT_WEEKLY_GOAL) + days).coerceIn(WEEKLY_GOAL_RANGE)
        }
    }
}
