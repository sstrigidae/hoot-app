package app.hibou.tracker.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.lacksProcrastination
import app.hibou.tracker.domain.addiction.presetsOf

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
        UrgeTriggerEntity::class,
    ],
    version = 7,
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
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}

/**
 * An urge can have several triggers: the one in its row moves to a table of pairs. The urge table is built
 * again without the column, as SQLite of Android 12 cannot drop one. Foreign keys are off during a migration.
 */
internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE `urge_trigger` (`urge_id` INTEGER NOT NULL, `trigger_id` INTEGER NOT NULL, " +
                "PRIMARY KEY(`urge_id`, `trigger_id`), " +
                "FOREIGN KEY(`urge_id`) REFERENCES `urge`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`trigger_id`) REFERENCES `trigger`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        connection.execSQL("CREATE INDEX `index_urge_trigger_trigger_id` ON `urge_trigger` (`trigger_id`)")
        connection.execSQL(
            "INSERT INTO `urge_trigger` (`urge_id`, `trigger_id`) " +
                "SELECT `id`, `trigger_id` FROM `urge` WHERE `trigger_id` IS NOT NULL",
        )
        connection.execSQL(
            "CREATE TABLE `_new_urge` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`addiction_id` INTEGER NOT NULL, `at` INTEGER NOT NULL, `outcome` TEXT, " +
                "FOREIGN KEY(`addiction_id`) REFERENCES `addiction`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        connection.execSQL(
            "INSERT INTO `_new_urge` (`id`, `addiction_id`, `at`, `outcome`) " +
                "SELECT `id`, `addiction_id`, `at`, `outcome` FROM `urge`",
        )
        connection.execSQL("DROP TABLE `urge`")
        connection.execSQL("ALTER TABLE `_new_urge` RENAME TO `urge`")
        connection.execSQL("CREATE INDEX `index_urge_addiction_id` ON `urge` (`addiction_id`)")
    }
}

/** The tables stay the same: every addiction gets the new starting trigger. Later it can be hidden as any other. */
internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        val names = mutableMapOf<Long, MutableList<String>>()
        connection.prepare(
            "SELECT addiction.id, `trigger`.name FROM addiction LEFT JOIN `trigger` ON addiction_id = addiction.id",
        ).use { row ->
            while (row.step()) {
                val ofAddiction = names.getOrPut(row.getLong(0)) { mutableListOf() }
                if (!row.isNull(1)) ofAddiction += row.getText(1)
            }
        }
        names.filterValues(::lacksProcrastination).keys.forEach { id ->
            connection.execSQL(
                "INSERT INTO `trigger` (addiction_id, builtin_key, name, hidden) " +
                    "VALUES ($id, '${BuiltinTrigger.PROCRASTINATION}', NULL, 0)",
            )
        }
    }
}

/** An addiction named like a preset becomes it. Compared here, as lower() of SQLite knows only Latin letters. */
internal val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `addiction` ADD COLUMN `preset` TEXT")
        connection.execSQL("CREATE UNIQUE INDEX `index_addiction_preset` ON `addiction` (`preset`)")
        val names = mutableMapOf<Long, String>()
        connection.prepare("SELECT id, name FROM addiction ORDER BY id").use { row ->
            while (row.step()) names[row.getLong(0)] = row.getText(1)
        }
        names.keys.zip(presetsOf(names.values.toList())).forEach { (id, preset) ->
            if (preset != null) connection.execSQL("UPDATE addiction SET preset = '${preset.name}' WHERE id = $id")
        }
    }
}

/**
 * Before version 6 the outcome of an urge was computed: a relapse up to 3 hours after it, or 3 hours without
 * one. This stores that result over whatever was in the column. The urges that had none yet wait for an answer.
 */
internal const val ANSWER_OLD_URGES =
    "UPDATE urge SET outcome = CASE " +
        "WHEN EXISTS (SELECT 1 FROM relapse WHERE relapse.addiction_id = urge.addiction_id " +
        "AND relapse.at BETWEEN urge.at AND urge.at + 10800) THEN 'RELAPSED' " +
        "WHEN strftime('%s', 'now') - urge.at > 10800 THEN 'RESISTED' END"

/** The tables stay the same. */
internal val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) = connection.execSQL(ANSWER_OLD_URGES)
}

/** The tables stay the same: a starting trigger got a shorter key. No other key begins like this. */
internal val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) =
        connection.execSQL("UPDATE `trigger` SET builtin_key = '${BuiltinTrigger.REST}' WHERE builtin_key LIKE 'REST_%'")
}
