package app.hibou.tracker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [WorkoutSetEntity::class, CustomExerciseEntity::class, CustomExerciseZoneEntity::class],
    version = 1,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sportDao(): SportDao

    companion object {
        // TRUNCATE instead of WAL: auto backup copies a single database file.
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "app.db")
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}
