package app.hibou.tracker.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        WorkoutSetEntity::class,
        CustomExerciseEntity::class,
        CustomExerciseZoneEntity::class,
        AddictionEntity::class,
        RelapseEntity::class,
        TriggerEntity::class,
        RelapseTriggerEntity::class,
        UrgeEntity::class,
    ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sportDao(): SportDao

    abstract fun addictionDao(): AddictionDao

    abstract fun backupDao(): BackupDao

    companion object {
        // TRUNCATE instead of WAL: auto backup copies a single database file.
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "app.db")
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}
