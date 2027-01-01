package app.hibou.tracker.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.db.MIGRATION_2_3
import app.hibou.tracker.data.db.MIGRATION_3_4
import app.hibou.tracker.data.db.MIGRATION_4_5
import app.hibou.tracker.data.db.MIGRATION_5_6
import app.hibou.tracker.data.db.MIGRATION_6_7
import app.hibou.tracker.data.db.MIGRATION_7_8
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.data.transfer.Backup
import app.hibou.tracker.data.transfer.BackupAddiction
import app.hibou.tracker.data.transfer.BackupExercise
import app.hibou.tracker.data.transfer.BackupJson
import app.hibou.tracker.data.transfer.BackupRelapse
import app.hibou.tracker.data.transfer.BackupSet
import app.hibou.tracker.data.transfer.BackupSettings
import app.hibou.tracker.data.transfer.BackupTrigger
import app.hibou.tracker.data.transfer.BackupUrge
import app.hibou.tracker.data.transfer.backupJson
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.COMMON_TRIGGERS
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Relapse
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.TriggerNameError
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.newTriggers
import app.hibou.tracker.domain.addiction.ownTriggers
import app.hibou.tracker.domain.addiction.triggerNames
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.io.File
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        context.getDatabasePath("app.db"),
        AndroidSQLiteDriver(),
        AppDatabase::class,
    )

    private val at = Instant.parse("2020-01-01T08:00:00Z")

    private fun createVersion1() = helper.createDatabase(1).use {
        it.execSQL("INSERT INTO custom_exercise VALUES ('custom:sample', 'Sample pull', 'BODYWEIGHT_REPS')")
        it.execSQL("INSERT INTO custom_exercise_zone VALUES ('custom:sample', 'LATS', 'PRIMARY')")
        it.execSQL("INSERT INTO custom_exercise_zone VALUES ('custom:sample', 'BICEPS', 'SECONDARY')")
        it.execSQL("INSERT INTO workout_set VALUES (3, 'bench_press', ${at.epochSecond}, 62.5, 8, NULL)")
        it.execSQL("INSERT INTO workout_set VALUES (4, 'plank', ${at.epochSecond + 60}, NULL, NULL, 45)")
        it.execSQL("INSERT INTO workout_set VALUES (7, 'custom:sample', ${at.epochSecond + 120}, NULL, 5, NULL)")
    }

    /** Relapse 2 has two triggers and 3 none; urges 4 and 9 have one and 8 none. */
    private fun createVersion2() = helper.createDatabase(2).use {
        val time = at.epochSecond
        it.execSQL("INSERT INTO addiction VALUES (1, 'Example', $time)")
        it.execSQL("INSERT INTO `trigger` VALUES (5, 1, 'STRESS', NULL, 0)")
        it.execSQL("INSERT INTO `trigger` VALUES (6, 1, NULL, 'Sample trigger', 1)")
        it.execSQL("INSERT INTO relapse VALUES (2, 1, ${time + 100}, 'Sample note')")
        it.execSQL("INSERT INTO relapse VALUES (3, 1, ${time + 200}, NULL)")
        it.execSQL("INSERT INTO relapse_trigger VALUES (2, 5)")
        it.execSQL("INSERT INTO relapse_trigger VALUES (2, 6)")
        it.execSQL("INSERT INTO urge VALUES (4, 1, ${time + 150}, 6, NULL)")
        it.execSQL("INSERT INTO urge VALUES (8, 1, ${time + 160}, NULL, 'RELAPSED')")
        it.execSQL("INSERT INTO urge VALUES (9, 1, ${time + 170}, 5, 'RESISTED')")
    }

    @Test
    fun theSchemaIsRightAfterTheUpdateFromVersion1() {
        createVersion1()

        helper.runMigrationsAndValidate(8, listOf(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)).close()
    }

    @Test
    fun theSchemaIsRightAfterTheUpdateFromVersion2() {
        createVersion2()

        helper.runMigrationsAndValidate(8, listOf(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)).close()
    }

    @Test
    fun relapsesUrgesAndTheirTriggersSurviveTheUpdate() = runBlocking {
        createVersion2()

        val database = AppDatabase.open(context)
        try {
            val repository = AddictionRepository(database.addictionDao())
            val history = repository.history(1).first()
            assertEquals(at, history.startAt)
            assertEquals(
                listOf(
                    Trigger(5, BuiltinTrigger.STRESS, null, hidden = false),
                    Trigger(6, null, "Sample trigger", hidden = true),
                    Trigger(7, BuiltinTrigger.PROCRASTINATION, null, hidden = false),
                ),
                history.triggers,
            )
            val relapses = history.entries.filterIsInstance<HistoryEntry.OfRelapse>()
            assertEquals(
                listOf(Relapse(3, at.plusSeconds(200), null), Relapse(2, at.plusSeconds(100), "Sample note")),
                relapses.map { it.relapse },
            )
            assertEquals(listOf(emptySet(), setOf(5L, 6L)), relapses.map { it.triggerIds })
            assertEquals(
                listOf(
                    // By the relapse after them, not by what was stored.
                    Urge(9, 1, at.plusSeconds(170), setOf(5), UrgeOutcome.RELAPSED),
                    Urge(8, 1, at.plusSeconds(160), emptySet(), UrgeOutcome.RELAPSED),
                    Urge(4, 1, at.plusSeconds(150), setOf(6), UrgeOutcome.RELAPSED),
                ),
                history.entries.filterIsInstance<HistoryEntry.OfUrge>().map { it.urge },
            )

            // The new table is linked: triggers are added, and all of them go with the urge.
            repository.toggleUrgeTrigger(9, 6)
            assertEquals(setOf(5L, 6L), repository.urge(9).first()?.triggerIds)
            assertEquals(10, repository.addUrge(1, at.plusSeconds(180)))
            repository.deleteAddiction(1)
            assertEquals(emptyList<Any>(), database.backupDao().urgeTriggers())
        } finally {
            database.close()
        }
    }

    @Test
    fun theUpdateFromVersion3AddsTheNewTriggerOnce() = runBlocking {
        helper.createDatabase(3).use {
            listOf("Without", "With own", "Without any").forEachIndexed { index, name ->
                it.execSQL("INSERT INTO addiction VALUES (${index + 1}, '$name', ${at.epochSecond})")
            }
            it.execSQL("INSERT INTO `trigger` VALUES (5, 1, 'STRESS', NULL, 0)")
            it.execSQL("INSERT INTO `trigger` VALUES (6, 2, NULL, 'прокрастинація', 1)")
            it.execSQL("INSERT INTO relapse VALUES (2, 1, ${at.epochSecond + 100}, NULL)")
            it.execSQL("INSERT INTO relapse_trigger VALUES (2, 5)")
        }

        fun new(id: Long, hidden: Boolean = false) = Trigger(id, BuiltinTrigger.PROCRASTINATION, null, hidden)
        val stress = Trigger(5, BuiltinTrigger.STRESS, null, hidden = false)
        var database = AppDatabase.open(context)
        try {
            val repository = AddictionRepository(database.addictionDao())
            assertEquals(listOf(stress, new(7)), repository.triggers(1).first())
            assertEquals(listOf(Trigger(6, null, "прокрастинація", hidden = true)), repository.triggers(2).first())
            assertEquals(listOf(new(8)), repository.triggers(3).first())
            assertEquals(setOf(5L), repository.relapseTriggers(2).first())
            repository.setTriggerHidden(7, true)

            // Hidden, it stays so at the next start.
            database.close()
            database = AppDatabase.open(context)
            val restarted = AddictionRepository(database.addictionDao())
            assertEquals(listOf(stress, new(7, hidden = true)), restarted.triggers(1).first())
        } finally {
            database.close()
        }
    }

    @Test
    fun theSchemaIsRightAfterTheUpdateFromVersion3() {
        helper.createDatabase(3).close()

        helper.runMigrationsAndValidate(8, listOf(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)).close()
    }

    @Test
    fun setsAndCustomExercisesSurviveTheUpdate() = runBlocking {
        createVersion1()

        val database = AppDatabase.open(context)
        try {
            val sport = SportRepository(database.sportDao(), emptyList())
            assertEquals(
                listOf(
                    WorkoutSet(3, "bench_press", at, weightKg = 62.5, reps = 8),
                    WorkoutSet(4, "plank", at.plusSeconds(60), seconds = 45),
                    WorkoutSet(7, "custom:sample", at.plusSeconds(120), reps = 5),
                ),
                sport.sets.first(),
            )
            assertEquals(
                listOf(
                    Exercise(
                        "custom:sample",
                        "Sample pull",
                        "Sample pull",
                        ExerciseType.BODYWEIGHT_REPS,
                        mapOf(MuscleZone.LATS to Involvement.PRIMARY, MuscleZone.BICEPS to Involvement.SECONDARY),
                    ),
                ),
                sport.customExercises.first(),
            )
            assertNotNull(AddictionRepository(database.addictionDao()).addAddiction("Example", at))
        } finally {
            database.close()
        }
    }

    @Test
    fun theSchemaIsRightAfterTheUpdateFromVersion4() {
        helper.createDatabase(4).close()

        helper.runMigrationsAndValidate(8, listOf(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)).close()
    }

    @Test
    fun theUpdateFromVersion4MakesPresetsAndKeepsTheRecords() = runBlocking {
        val names = listOf(" АЛКОГОЛЬ ", "Example", "порно", "Porn", "SMOKING")
        val time = at.epochSecond
        helper.createDatabase(4).use {
            names.forEachIndexed { index, name ->
                val id = index + 1
                it.execSQL("INSERT INTO addiction VALUES ($id, '$name', ${time + id})")
                it.execSQL("INSERT INTO `trigger` VALUES ($id, $id, NULL, 'Sample trigger', 1)")
                it.execSQL("INSERT INTO relapse VALUES ($id, $id, ${time + 100}, 'Sample note')")
                it.execSQL("INSERT INTO relapse_trigger VALUES ($id, $id)")
                it.execSQL("INSERT INTO urge VALUES ($id, $id, ${time + 50}, 'RESISTED')")
                it.execSQL("INSERT INTO urge_trigger VALUES ($id, $id)")
            }
        }

        val database = AppDatabase.open(context)
        try {
            val repository = AddictionRepository(database.addictionDao())
            val presets = listOf(AddictionPreset.ALCOHOL, null, AddictionPreset.PORN, null, AddictionPreset.SMOKING)
            assertEquals(
                names.mapIndexed { index, name -> Addiction(index + 1L, name, at.plusSeconds(index + 1L), presets[index]) },
                repository.addictions.first(),
            )
            for (id in 1L..5L) {
                val history = repository.history(id).first()
                assertEquals(Trigger(id, null, "Sample trigger", hidden = true), history.triggers.first())
                // The presets got their own triggers at version 8.
                assertEquals(ownTriggers(presets[id.toInt() - 1]), history.triggers.drop(1).map { it.builtin })
                val (relapse, urge) = history.entries
                assertEquals(Relapse(id, at.plusSeconds(100), "Sample note"), (relapse as HistoryEntry.OfRelapse).relapse)
                assertEquals(setOf(id), relapse.triggerIds)
                assertEquals(
                    HistoryEntry.OfUrge(Urge(id, id, at.plusSeconds(50), setOf(id), UrgeOutcome.RELAPSED)),
                    urge,
                )
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun theSchemaIsRightAfterTheUpdateFromVersion5() {
        helper.createDatabase(5).close()

        helper.runMigrationsAndValidate(8, listOf(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)).close()
    }

    @Test
    fun theUpdateFromVersion5StoresTheComputedOutcomes() = runBlocking {
        val hours3 = 3 * 60 * 60L
        val now = Instant.now().epochSecond
        // The time of an urge, the time of a relapse of its addiction and the stored outcome.
        val urges = listOf(
            Triple(at.epochSecond, at.epochSecond, null),
            Triple(at.epochSecond, at.epochSecond + hours3, "'RESISTED'"),
            Triple(at.epochSecond, at.epochSecond + hours3 + 1, "'RELAPSED'"),
            Triple(at.epochSecond, at.epochSecond - 1, null),
            Triple(now - 60, now - 61, "'RESISTED'"),
            Triple(now - 60, now - 30, null),
            Triple(now - hours3 - 60, now - hours3 - 61, null),
        )
        helper.createDatabase(5).use {
            urges.forEachIndexed { index, (urge, relapse, stored) ->
                val id = index + 1
                it.execSQL("INSERT INTO addiction VALUES ($id, 'Example $id', 0, NULL)")
                it.execSQL("INSERT INTO relapse VALUES ($id, $id, $relapse, NULL)")
                it.execSQL("INSERT INTO urge VALUES ($id, $id, $urge, $stored)")
            }
        }

        val database = AppDatabase.open(context)
        try {
            val saved = database.backupDao().urges()
            assertEquals(urges.map { it.first }, saved.map { it.at.epochSecond })
            assertEquals(
                listOf(
                    UrgeOutcome.RELAPSED, UrgeOutcome.RELAPSED, UrgeOutcome.RESISTED, UrgeOutcome.RESISTED,
                    // Still within the three hours, so it waits for an answer.
                    null,
                    UrgeOutcome.RELAPSED, UrgeOutcome.RESISTED,
                ),
                saved.map { it.outcome },
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun theSchemaIsRightAfterTheUpdateFromVersion6() {
        helper.createDatabase(6).close()

        helper.runMigrationsAndValidate(8, listOf(MIGRATION_6_7, MIGRATION_7_8)).close()
    }

    @Test
    fun theUpdateFromVersion6ShortensTheKeyOfRestAndKeepsTheLinks() = runBlocking {
        val time = at.epochSecond
        helper.createDatabase(6).use {
            it.execSQL("INSERT INTO addiction VALUES (1, 'Example', $time, NULL)")
            it.execSQL("INSERT INTO `trigger` VALUES (5, 1, 'REST_X', NULL, 0)")
            it.execSQL("INSERT INTO `trigger` VALUES (6, 1, 'STRESS', NULL, 0)")
            it.execSQL("INSERT INTO `trigger` VALUES (7, 1, NULL, 'Rest', 1)")
            it.execSQL("INSERT INTO `trigger` VALUES (8, 1, 'REST_X', 'Renamed', 1)")
            it.execSQL("INSERT INTO relapse VALUES (2, 1, ${time + 100}, NULL)")
            it.execSQL("INSERT INTO relapse_trigger VALUES (2, 5)")
            it.execSQL("INSERT INTO relapse_trigger VALUES (2, 7)")
            it.execSQL("INSERT INTO urge VALUES (3, 1, ${time + 50}, 'RESISTED')")
            it.execSQL("INSERT INTO urge_trigger VALUES (3, 5)")
        }

        val database = AppDatabase.open(context)
        try {
            val repository = AddictionRepository(database.addictionDao())
            val triggers = listOf(
                Trigger(5, BuiltinTrigger.REST, null, hidden = false),
                Trigger(6, BuiltinTrigger.STRESS, null, hidden = false),
                Trigger(7, null, "Rest", hidden = true),
                Trigger(8, BuiltinTrigger.REST, "Renamed", hidden = true),
            )
            assertEquals(triggers, repository.triggers(1).first())
            assertEquals(setOf(5L, 7L), repository.relapseTriggers(2).first())
            assertEquals(setOf(5L), repository.urge(3).first()?.triggerIds)

            // The user's own trigger of the same name can be saved as it is, but there cannot be one more.
            val names = BuiltinTrigger.entries.associateWith { if (it == BuiltinTrigger.REST) "Rest" else it.name }
            assertEquals(null, repository.saveTrigger(1, 7, "Rest", names))
            assertEquals(TriggerNameError.TAKEN, repository.saveTrigger(1, null, "Rest", names))
            assertEquals(triggers, repository.triggers(1).first())
        } finally {
            database.close()
        }
    }

    /**
     * As 1.0.1 left it: every preset, a custom addiction named like a starting trigger and one named like a
     * preset, each with the twelve starting triggers, some renamed or hidden, and with relapses and urges that name them.
     */
    private fun version7Addictions(): List<BackupAddiction> {
        var triggerId = 0L
        val names = AddictionPreset.entries.map { it to it.nameUk } + listOf(null to "Кава", null to "Alcohol")
        return names.mapIndexed { index, (preset, name) ->
            val id = index + 1L
            val starting = COMMON_TRIGGERS.map {
                val renamed = if (preset == AddictionPreset.ALCOHOL && it == BuiltinTrigger.ALCOHOL) "Пиво" else null
                BackupTrigger(++triggerId, it, renamed, hidden = it == BuiltinTrigger.BOREDOM)
            }
            val extra = when (preset) {
                // Own triggers with the names of new ones, in either language and any case.
                AddictionPreset.SMOKING -> listOf(
                    BackupTrigger(++triggerId, null, "КАВА", hidden = true),
                    BackupTrigger(++triggerId, null, "after a meal", hidden = false),
                )
                // A new one that was there already and got another name.
                AddictionPreset.SHOPPING ->
                    listOf(BackupTrigger(++triggerId, BuiltinTrigger.PAYDAY, "Аванс", hidden = false))
                else -> listOf(BackupTrigger(++triggerId, null, "Мій тригер", hidden = false))
            }
            val triggers = starting + extra
            val linked = listOf(BuiltinTrigger.SOCIAL_MEDIA, BuiltinTrigger.ALCOHOL)
                .map { builtin -> starting.first { it.builtin == builtin }.id } + extra.first().id
            BackupAddiction(
                id = id,
                name = name,
                preset = preset,
                startAt = at,
                triggers = triggers,
                relapses = listOf(
                    BackupRelapse(2 * id - 1, at.plusSeconds(100), "Нотатка", linked),
                    BackupRelapse(2 * id, at.plusSeconds(200), null, emptyList()),
                ),
                urges = listOf(
                    BackupUrge(2 * id - 1, at.plusSeconds(50), linked, UrgeOutcome.RELAPSED),
                    BackupUrge(2 * id, at.plusSeconds(300), emptyList(), null),
                ),
            )
        }
    }

    private fun SQLiteConnection.insert(table: String, vararg values: Any?) =
        prepare("INSERT INTO `$table` VALUES (${values.joinToString { "?" }})").use { row ->
            values.forEachIndexed { index, value ->
                when (value) {
                    null -> row.bindNull(index + 1)
                    is Long -> row.bindLong(index + 1, value)
                    is Boolean -> row.bindLong(index + 1, if (value) 1 else 0)
                    else -> row.bindText(index + 1, value.toString())
                }
            }
            row.step()
        }

    private fun createVersion7(addictions: List<BackupAddiction>) = helper.createDatabase(7).use {
        it.execSQL("INSERT INTO custom_exercise VALUES ('custom:sample', 'Sample pull', 'BODYWEIGHT_REPS')")
        it.execSQL("INSERT INTO custom_exercise_zone VALUES ('custom:sample', 'LATS', 'PRIMARY')")
        it.execSQL("INSERT INTO workout_set VALUES (3, 'custom:sample', ${at.epochSecond}, NULL, 8, NULL)")
        for (addiction in addictions) {
            val id = addiction.id
            it.insert("addiction", id, addiction.name, addiction.startAt.epochSecond, addiction.preset)
            addiction.triggers.forEach { t -> it.insert("trigger", t.id, id, t.builtin, t.name, t.hidden) }
            for (relapse in addiction.relapses) {
                it.insert("relapse", relapse.id, id, relapse.at.epochSecond, relapse.note)
                relapse.triggerIds.forEach { trigger -> it.insert("relapse_trigger", relapse.id, trigger) }
            }
            for (urge in addiction.urges) {
                it.insert("urge", urge.id, id, urge.at.epochSecond, urge.outcome)
                urge.triggerIds.forEach { trigger -> it.insert("urge_trigger", urge.id, trigger) }
            }
        }
    }

    /** Every row of every table, as text. */
    private fun SQLiteConnection.rows(): Map<String, List<List<String?>>> = listOf(
        "custom_exercise", "custom_exercise_zone", "workout_set", "addiction", "trigger", "relapse",
        "relapse_trigger", "urge", "urge_trigger",
    ).associateWith { table ->
        prepare("SELECT * FROM `$table` ORDER BY rowid").use { row ->
            buildList {
                while (row.step()) add(List(row.getColumnCount()) { if (row.isNull(it)) null else row.getText(it) })
            }
        }
    }

    @Test
    fun theUpdateFromVersion7KeepsEveryRowAndAddsTheOwnTriggers() {
        val addictions = version7Addictions()
        createVersion7(addictions)
        val before = helper.runMigrationsAndValidate(7, emptyList()).use { it.rows() }

        val after = helper.runMigrationsAndValidate(8, listOf(MIGRATION_7_8)).use { it.rows() }

        for (table in before.keys - "addiction" - "trigger") assertEquals(table, before[table], after[table])
        assertEquals(before.getValue("addiction").map { it + null }, after["addiction"])

        // Only the trigger that says the same as its addiction is hidden, and the renamed one of "Alcohol" is not.
        val social = addictions.first { it.preset == AddictionPreset.SOCIAL }
        val same = social.triggers.first { it.builtin == BuiltinTrigger.SOCIAL_MEDIA }.id.toString()
        val old = before.getValue("trigger").map { if (it[0] == same) it.dropLast(1) + "1" else it }
        val triggers = after.getValue("trigger")
        assertEquals(old, triggers.take(old.size))

        val expected = addictions.flatMap { addiction ->
            val own = ownTriggers(addiction.preset).filterNot {
                addiction.preset == AddictionPreset.SMOKING &&
                    (it == BuiltinTrigger.COFFEE || it == BuiltinTrigger.AFTER_MEAL) ||
                    addiction.preset == AddictionPreset.SHOPPING && it == BuiltinTrigger.PAYDAY
            }
            own.map { listOf(addiction.id.toString(), it.name, null, "0") }
        }
        assertEquals(expected, triggers.drop(old.size).map { it.drop(1) })

        for (addiction in addictions) {
            val names = triggers.filter { it[1] == addiction.id.toString() }.flatMap { row ->
                triggerNames(row[2]?.let(BuiltinTrigger::valueOf), row[3])
            }
            assertEquals(emptyList<BuiltinTrigger>(), newTriggers(addiction.preset, names))
        }
    }

    @Test
    fun aBackupOfVersion7GivesTheSameAsTheUpdate() = runBlocking {
        // With the trigger "Alcohol" as it was, so the update has it to hide.
        val addictions = version7Addictions().map { addiction ->
            addiction.copy(
                triggers = addiction.triggers.map { if (it.builtin == BuiltinTrigger.ALCOHOL) it.copy(name = null) else it },
            )
        }
        createVersion7(addictions)
        var database = AppDatabase.open(context)
        val updated = try {
            database.backupDao().read()
        } finally {
            database.close()
        }
        val alcohol = addictions.first { it.preset == AddictionPreset.ALCOHOL }.id
        assertEquals(true, updated.triggers.first { it.addictionId == alcohol && it.builtin == BuiltinTrigger.ALCOHOL }.hidden)

        context.deleteDatabase("app.db")
        database = AppDatabase.open(context)
        try {
            val settings = SettingsStore(PreferenceDataStoreFactory.create { File(context.filesDir, "t.preferences_pb") })
            val backups = BackupRepository(database.backupDao(), emptyList(), settings)
            val backup = Backup(
                formatVersion = 7,
                exportedAt = at,
                settings = BackupSettings(weeklyGoalDays = 2, lastAddictionId = null),
                customExercises = listOf(
                    BackupExercise(
                        "custom:sample",
                        "Sample pull",
                        ExerciseType.BODYWEIGHT_REPS,
                        mapOf(MuscleZone.LATS to Involvement.PRIMARY),
                    ),
                ),
                sets = listOf(BackupSet(3, "custom:sample", at, null, 8, null)),
                addictions = addictions,
            )
            backups.replaceRecords((backups.parse(backupJson(backup)) as BackupJson.Valid).backup)

            val restored = database.backupDao().read()
            assertEquals(updated, restored)
        } finally {
            database.close()
        }
    }
}
