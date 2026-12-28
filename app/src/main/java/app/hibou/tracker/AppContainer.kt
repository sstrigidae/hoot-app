package app.hibou.tracker

import android.content.Context
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.catalog.readCatalog
import app.hibou.tracker.data.db.AppDatabase

class AppContainer(context: Context) {
    private val database by lazy { AppDatabase.open(context) }

    val sportRepository by lazy {
        SportRepository(database.sportDao(), readCatalog(context.assets.open("exercises.json")))
    }
}
