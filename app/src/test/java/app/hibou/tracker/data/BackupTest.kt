package app.hibou.tracker.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.catalog.CatalogName
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.data.transfer.Backup
import app.hibou.tracker.data.transfer.BackupAddiction
import app.hibou.tracker.data.transfer.BackupJson
import app.hibou.tracker.data.transfer.backupJson
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.Shown
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.ownTriggers
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val core = mapOf(MuscleZone.CORE to Involvement.PRIMARY, MuscleZone.CHEST to Involvement.MINOR)
    private val catalog =
        listOf(CatalogExercise("press", ExerciseType.WEIGHT_REPS, CatalogName(uk = "Жим", en = "Press"), core))
    private val sport = SportRepository(database.sportDao(), catalog)
    private val addictions = AddictionRepository(database.addictionDao())
    private val builtinNames = BuiltinTrigger.entries.associateWith { it.name }
    private val at = Instant.parse("2020-01-02T08:00:00Z")
    private val now = Instant.parse("2020-01-10T12:00:00Z")

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val settings = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "settings.preferences_pb") },
    )
    private val backups = BackupRepository(database.backupDao(), catalog, settings)

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    /** Returns the id of the addiction. */
    private suspend fun fill(name: String): Long {
        val hold = sport.addCustomExercise("$name hold", ExerciseType.HOLD, core)
        sport.addCustomExercise("$name without zones", ExerciseType.HOLD, emptyMap())
        sport.addSet(WorkoutSet(exerciseId = "press", at = at, weightKg = 62.35, reps = 8))
        sport.addSet(WorkoutSet(exerciseId = hold, at = at, seconds = 45))
        sport.addSet(WorkoutSet(exerciseId = hold, at = at.plusSeconds(1), weightKg = 10.0, seconds = 30))

        val id = addictions.addAddiction(name, at)!!
        addictions.saveTrigger(id, null, "$name trigger", builtinNames)
        val triggers = addictions.triggers(id).first()
        addictions.setTriggerHidden(triggers[0].id, true)
        val relapse = addictions.addRelapse(id, at.plusSeconds(60))!!
        addictions.updateRelapse(
            relapse, at.plusSeconds(60), "\"текст\",\n$name", setOf(triggers[0].id, triggers.last().id),
        )
        addictions.addRelapse(id, at.plusSeconds(120))
        val urge = addictions.addUrge(id, at.plusSeconds(50))
        triggers.take(2).forEach { addictions.toggleUrgeTrigger(urge, it.id) }
        addictions.setUrgePassed(addictions.addUrge(id, at.plusSeconds(130)))
        addictions.addUrge(id, at.plusSeconds(140))
        settings.replace(weeklyGoal = 5, lastAddictionId = id)
        return id
    }

    private suspend fun clear() {
        sport.sets.first().forEach { sport.deleteSets(listOf(it)) }
        sport.customExercises.first().forEach { sport.deleteCustomExercise(it.id) }
        addictions.addictions.first().forEach { addictions.deleteAddiction(it.id) }
        settings.replace(weeklyGoal = 2, lastAddictionId = null)
    }

    private suspend fun restore(text: String) {
        val backup = (backups.parse(text) as BackupJson.Valid).backup
        settings.setJourneyShown(1, Shown(1_600_000_000, 14))
        backups.replaceRecords(backup)
        assertNull(settings.journeyShown(1).first())
        backups.replaceSettings(backup)
    }

    private fun BackupAddiction.withoutAnswers() = copy(urges = urges.map { it.copy(outcome = null) })

    private suspend fun export(): Backup = backups.backup(now)

    @Test
    fun aBackupRestoredOnAnEmptyAppGivesTheSameBackup() = runBlocking {
        val id = fill("Example")
        val before = export()
        val text = backupJson(before)

        clear()
        assertEquals(0, backups.recordCount.first())
        restore(text)

        assertEquals(before, export())
        assertEquals(3 + 2 + 1 + 2 + 3, before.recordCount)
        assertEquals(before.recordCount, backups.recordCount.first())
        assertEquals(id, settings.lastAddictionId.first())
        assertEquals(5, settings.weeklyGoal.first())
        val urges = before.addictions.single().urges
        assertEquals(listOf(2, 0, 0), urges.map { it.triggerIds.size })
        assertEquals(listOf(null, UrgeOutcome.RESISTED, null), urges.map { it.outcome })
        assertEquals(listOf(62.35, null, 10.0), before.sets.map { it.weightKg })
    }

    @Test
    fun theOwlColourIsRestored() = runBlocking {
        val id = fill("Example")
        database.addictionDao().setOwlColor(id, PaletteColor.TEAL)
        val before = export()
        val text = backupJson(before)
        clear()

        restore(text)

        assertEquals(PaletteColor.TEAL, before.addictions.single().owlColor)
        assertEquals(before, export())
    }

    @Test
    fun anOlderFileGetsTheNewTriggerOnce() = runBlocking {
        fill("First")
        val own = addictions.addAddiction("Second", at)!!
        val new = export()
        // As the previous version wrote it. In the second addiction the user had made such a trigger.
        val old = new.copy(
            formatVersion = 2,
            addictions = new.addictions.map { addiction ->
                addiction.copy(
                    triggers = addiction.triggers.mapNotNull {
                        when {
                            it.builtin != BuiltinTrigger.PROCRASTINATION -> it
                            addiction.id == own -> it.copy(builtin = null, name = "прокрастинація", hidden = true)
                            else -> null
                        }
                    },
                )
            },
        )

        restore(backupJson(old))

        val (first, second) = export().addictions
        val added = first.triggers.last()
        assertEquals(BuiltinTrigger.PROCRASTINATION, added.builtin)
        assertFalse(added.hidden)
        assertEquals(
            old.addictions[0].withoutAnswers(),
            first.copy(triggers = first.triggers - added).withoutAnswers(),
        )
        assertEquals(old.addictions[1], second)
    }

    @Test
    fun theUrgesOfAnOlderFileGetTheComputedOutcomes() = runBlocking {
        val id = addictions.addAddiction("Example", at)!!
        val recent = Instant.now().minusSeconds(60)
        addictions.addUrge(id, at.plusSeconds(60))
        addictions.addUrge(id, at.plusSeconds(100_000))
        addictions.addUrge(id, recent)
        addictions.addRelapse(id, at.plusSeconds(120))
        val new = export()

        for (version in 1..5) {
            restore(backupJson(new.copy(formatVersion = version)))

            assertEquals(
                listOf(UrgeOutcome.RELAPSED, UrgeOutcome.RESISTED, null),
                export().addictions.single().urges.map { it.outcome },
            )
        }
    }

    @Test
    fun aSetFromTheFutureIsRestoredToo() = runBlocking {
        // Made while the clock of the phone was ahead.
        val future = Instant.now().plusSeconds(400L * 24 * 60 * 60)
        sport.addSet(WorkoutSet(exerciseId = "press", at = future, weightKg = 50.0, reps = 5))
        val before = export()
        val text = backupJson(before)
        clear()

        restore(text)

        assertEquals(1, before.sets.size)
        assertEquals(before, export())
    }

    @Test
    fun nothingOldIsLeftAfterReplacing() = runBlocking {
        fill("Example")
        val first = export()
        val text = backupJson(first)
        clear()
        fill("Another example")

        restore(text)

        assertEquals(first, export())
        // New records still get ids of their own.
        sport.addSet(WorkoutSet(exerciseId = "press", at = at, weightKg = 1.0, reps = 1))
        assertEquals(4, sport.sets.first().size)
    }

    @Test
    fun aFailureInTheMiddleChangesNothing() = runBlocking {
        fill("Example")
        val backup = export()
        clear()
        fill("Another example")
        val before = export()
        // The triggers of the urges are written last.
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER refuse BEFORE INSERT ON urge_trigger BEGIN SELECT RAISE(ABORT, 'refused'); END",
        )

        assertThrows(Exception::class.java) { runBlocking { backups.replaceRecords(backup) } }

        assertEquals(before, export())
    }

    @Test
    fun aDeletedAddictionIsNotNamedAsTheLastOne() = runBlocking {
        addictions.deleteAddiction(fill("Example"))

        val backup = export()

        assertNull(backup.settings.lastAddictionId)
        assertEquals(BackupJson.Valid(backup), backups.parse(backupJson(backup)))
    }

    @Test
    fun presetsAndCustomNamesLikeThemAreRestoredAsTheyWere() = runBlocking {
        addictions.addAddiction("Alcohol", at)
        // An update can leave such a name custom.
        database.openHelper.writableDatabase
            .execSQL("INSERT INTO addiction VALUES (9, 'Porn', ${at.epochSecond}, NULL, NULL)")
        val before = export()

        restore(backupJson(before))

        assertEquals(before, export())
        assertEquals(listOf(AddictionPreset.ALCOHOL, null), addictions.addictions.first().map { it.preset })
    }

    @Test
    fun anOlderFileGetsTheStepsOfThePresetFoundByItsName() = runBlocking {
        fill("Example")
        val new = export()
        val example = new.addictions.single()

        restore(backupJson(new.copy(formatVersion = 4, addictions = listOf(example.copy(name = "Алкоголь")))))

        val restored = export().addictions.single()
        assertEquals(AddictionPreset.ALCOHOL, restored.preset)
        val added = restored.triggers.drop(example.triggers.size)
        assertEquals(ownTriggers(AddictionPreset.ALCOHOL), added.map { it.builtin })
        assertFalse(added.any { it.hidden })
        assertEquals(
            example.triggers.map { if (it.builtin == BuiltinTrigger.ALCOHOL) it.copy(hidden = true) else it },
            restored.triggers.take(example.triggers.size),
        )
    }

    @Test
    fun aTriggerShownAgainStaysShownAfterTheRestore() = runBlocking {
        val id = addictions.addAddiction("Alcohol", at)!!
        val dao = database.addictionDao()
        dao.setTriggerHidden(dao.triggerList(id).single { it.builtin == BuiltinTrigger.ALCOHOL }.id, false)
        val before = export()

        restore(backupJson(before))

        assertEquals(before, export())
    }

    @Test
    fun theAddictionsOfAnOlderFileBecomePresetsByTheirNames() = runBlocking {
        fill("Example")
        val example = export().addictions.single()
        fun like(id: Long, name: String) =
            example.copy(id = id, name = name, triggers = emptyList(), relapses = emptyList(), urges = emptyList())
        val old = listOf(example, like(20, " порно "), like(21, "Porn"), like(22, "CAFFEINE"))

        for (version in 1..4) {
            restore(backupJson(export().copy(formatVersion = version, addictions = old)))

            val restored = export().addictions
            assertEquals(
                listOf(null, AddictionPreset.PORN, null, AddictionPreset.CAFFEINE),
                restored.map { it.preset },
            )
            assertEquals(old.map { it.name }, restored.map { it.name })
            assertEquals(example.relapses, restored.first().relapses)
            assertEquals(example.withoutAnswers().urges, restored.first().withoutAnswers().urges)
        }
    }
}
