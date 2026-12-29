package app.hibou.tracker

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.catalog.readCatalog
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.settings.SettingsStore

class AppContainer(context: Context) {
    private val database by lazy { AppDatabase.open(context) }

    // Under files/datastore/, which the backup rules include.
    val settings by lazy {
        SettingsStore(
            // A damaged file gives the default settings instead of a crash at every start.
            PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
                context.preferencesDataStoreFile("settings")
            },
        )
    }

    val sportRepository by lazy {
        SportRepository(database.sportDao(), readCatalog(context.assets.open("exercises.json")))
    }

    val addictionRepository by lazy { AddictionRepository(database.addictionDao()) }
}
