package app.hibou.tracker

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.BackupRepository
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.catalog.readCatalog
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.ui.sport.figure.readCloseUps
import app.hibou.tracker.ui.sport.figure.readFigures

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

    private val catalog by lazy { readCatalog(context.assets.open("exercises.json")) }

    val sportRepository by lazy { SportRepository(database.sportDao(), catalog) }

    // Read when a preview first needs it, off the main thread.
    val figures by lazy { readFigures(context.assets.open("figures.json")) }
    val closeUps by lazy { readCloseUps(context.assets.open("closeups.json")) }

    val addictionRepository by lazy { AddictionRepository(database.addictionDao()) }

    val backupRepository by lazy { BackupRepository(database.backupDao(), catalog, settings) }
}
