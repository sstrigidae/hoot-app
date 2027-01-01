package app.hibou.tracker.data.transfer

import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {
    private val at = Instant.parse("2020-01-02T08:00:00Z")
    private val now = Instant.parse("2020-01-10T12:00:00Z")
    private val catalog = mapOf("press" to ExerciseType.WEIGHT_REPS, "plank" to ExerciseType.HOLD)

    private val zones = mapOf(MuscleZone.CORE to Involvement.MINOR)
    private val exercise = BackupExercise("custom:a", "Sample", ExerciseType.BODYWEIGHT_REPS, zones)
    private val press = BackupSet(1, "press", at, 62.5, 8, null)
    private val addiction = BackupAddiction(
        id = 1,
        name = "Example",
        startAt = at.minusSeconds(60),
        triggers = listOf(
            BackupTrigger(1, BuiltinTrigger.STRESS, null, hidden = true),
            BackupTrigger(2, null, "Sample trigger", hidden = false),
        ),
        relapses = listOf(BackupRelapse(1, at, "text", listOf(1, 2))),
        urges = listOf(BackupUrge(1, at, listOf(1, 2), UrgeOutcome.RESISTED), BackupUrge(2, at, emptyList())),
    )
    private val other = BackupAddiction(
        id = 2,
        name = "Another example",
        preset = AddictionPreset.GAMES,
        owlColor = PaletteColor.TEAL,
        startAt = at,
        triggers = listOf(BackupTrigger(3, BuiltinTrigger.STRESS, null, hidden = false)),
        relapses = emptyList(),
        urges = emptyList(),
    )
    private val backup = Backup(
        formatVersion = 8,
        exportedAt = now,
        settings = BackupSettings(weeklyGoalDays = 4, lastAddictionId = 2),
        customExercises = listOf(exercise, BackupExercise("custom:b", "No zones", ExerciseType.HOLD, emptyMap())),
        sets = listOf(
            press,
            BackupSet(2, "plank", at, null, null, 45),
            BackupSet(3, "plank", at, 10.0, null, 45),
            BackupSet(4, "custom:a", at, null, 5, null),
        ),
        addictions = listOf(addiction, other),
    )

    private fun parse(text: String) = parseBackup(text, catalog)

    private fun error(text: String) = (parse(text) as? BackupJson.Invalid)?.error

    private fun error(backup: Backup) = error(backupJson(backup))

    private fun with(set: BackupSet) = backup.copy(sets = listOf(set))

    private fun with(changed: BackupAddiction) = backup.copy(addictions = listOf(changed, other))

    @Test
    fun aBackupIsReadBackTheSame() {
        assertEquals(BackupJson.Valid(backup), parse(backupJson(backup)))
        assertEquals(4 + 2 + 2 + 1 + 2, backup.recordCount)
    }

    @Test
    fun timesAreIsoInUtcAndWholeSeconds() {
        val text = backupJson(backup.copy(exportedAt = now.plusMillis(123)))

        assertTrue(text, text.startsWith("""{"formatVersion":8,"exportedAt":"2020-01-10T12:00:00Z","""))
        assertTrue(text, """"at":"2020-01-02T08:00:00Z"""" in text)
    }

    @Test
    fun aForeignOrDamagedFileIsRefused() {
        val text = backupJson(backup)
        val files = listOf(
            "", "text", "[]", "{}", "null", """{"formatVersion":{}}""", """{"formatVersion":7}""",
            text.dropLast(1),
            text.replace("\"urges\"", "\"other\""),
            text.replace("2020-01-02T08:00:00Z", "soon"),
            text.replace("HOLD", "OTHER"),
            text.replace("TEAL", "OTHER"),
            text.replace("62.5", "1e999"),
            text.replace("\"formatVersion\":8", "\"formatVersion\":0"),
        )
        for (file in files) assertEquals(file, BackupError.NOT_A_BACKUP, error(file))
    }

    @Test
    fun aNewerVersionIsNamedEvenIfItsPartsAreUnknown() {
        assertEquals(BackupError.NEWER_VERSION, error("""{"formatVersion":9,"everything":[]}"""))
    }

    /** As the first version of the app wrote it. */
    private fun version1(urges: String) =
        """{"formatVersion":1,"exportedAt":"2020-01-10T12:00:00Z",""" +
            """"settings":{"lockEnabled":true,"weeklyGoalDays":2,"lastAddictionId":1},""" +
            """"customExercises":[],"sets":[],"addictions":[{"id":1,"name":"Example",""" +
            """"startAt":"2020-01-01T08:00:00Z","triggers":[""" +
            """{"id":1,"builtin":"STRESS","name":null,"hidden":false},""" +
            """{"id":2,"builtin":null,"name":"Sample trigger","hidden":false}],""" +
            """"relapses":[{"id":1,"at":"2020-01-02T08:00:00Z","note":null,"triggerIds":[1,2]}],""" +
            """"urges":[$urges]}]}"""

    @Test
    fun theTriggerOfAnUrgeInVersion1IsKept() {
        val text = version1(
            """{"id":1,"at":"2020-01-02T08:00:00Z","triggerId":2},{"id":2,"at":"2020-01-02T08:00:00Z","triggerId":null}""",
        )

        val read = (parse(text) as BackupJson.Valid).backup.addictions.single()

        assertEquals(listOf(BackupUrge(1, at, listOf(2)), BackupUrge(2, at, emptyList())), read.urges)
        assertEquals(listOf(BackupRelapse(1, at, null, listOf(1, 2))), read.relapses)
    }

    @Test
    fun theLockSettingOfOlderVersionsIsIgnored() {
        for (version in 1..3) for (locked in listOf(true, false)) {
            val text = backupJson(backup.copy(formatVersion = version))
                .replace(""""settings":{""", """"settings":{"lockEnabled":$locked,""")
            assertTrue(text, "lockEnabled" in text)

            assertEquals(BackupJson.Valid(backup.copy(formatVersion = version)), parse(text))
        }
    }

    @Test
    fun theLongerKeyOfRestInOlderVersionsIsRead() {
        val rest = BackupTrigger(4, BuiltinTrigger.REST, null, hidden = true)
        // The user's own trigger may have the same name.
        val own = BackupTrigger(5, null, "Rest", hidden = false)
        val linked = addiction.copy(
            triggers = addiction.triggers + rest + own,
            relapses = listOf(BackupRelapse(1, at, null, listOf(4, 5))),
            urges = listOf(BackupUrge(1, at, listOf(4))),
        )
        for (version in 1..6) {
            val old = with(linked).copy(formatVersion = version)
            val text = backupJson(old).replace("\"REST\"", "\"REST_X\"")
            assertTrue(text, "REST_X" in text)

            assertEquals(BackupJson.Valid(old), parse(text))
        }
    }

    @Test
    fun aDamagedUrgeInVersion1IsRefused() {
        val urges = listOf(
            """{"id":1,"at":"2020-01-02T08:00:00Z"}""",
            """{"id":1,"at":"2020-01-02T08:00:00Z","triggerId":3}""",
            """{"id":1,"at":"2020-01-02T08:00:00Z","triggerId":{}}""",
            "1",
        )
        for (urge in urges) assertEquals(urge, BackupError.NOT_A_BACKUP, error(version1(urge)))
    }

    @Test
    fun anUnknownFieldIsIgnored() {
        val text = backupJson(backup).replaceFirst("{", """{"extra":[1],""")

        assertEquals(BackupJson.Valid(backup), parse(text))
    }

    @Test
    fun wrongSetsAndExercisesAreRefused() {
        val wrong = listOf(
            with(press.copy(exerciseId = "unknown")),
            with(press.copy(exerciseId = "custom:unknown")),
            with(press.copy(id = 0)),
            with(press.copy(id = Long.MAX_VALUE)),
            with(press.copy(weightKg = null)),
            with(press.copy(weightKg = -1.0)),
            with(press.copy(weightKg = 10_001.0)),
            with(press.copy(reps = 0)),
            with(press.copy(seconds = 5)),
            with(press.copy(at = Instant.MIN)),
            backup.copy(sets = listOf(press, press)),
            backup.copy(customExercises = listOf(exercise, exercise)),
            backup.copy(customExercises = listOf(exercise, exercise.copy(id = "press"))),
            backup.copy(customExercises = listOf(exercise.copy(name = " "))),
        )
        for (file in wrong) assertEquals(file.toString(), BackupError.NOT_A_BACKUP, error(file))
    }

    @Test
    fun wrongAddictionsAndSettingsAreRefused() {
        val relapse = addiction.relapses.single()
        val urge = addiction.urges.first()
        val wrong = listOf(
            with(addiction.copy(id = 2)),
            with(addiction.copy(name = "Another example")),
            with(addiction.copy(name = "")),
            with(addiction.copy(preset = AddictionPreset.GAMES)),
            with(addiction.copy(startAt = at)),
            with(addiction.copy(relapses = listOf(relapse, relapse.copy(id = 2)))),
            with(addiction.copy(relapses = listOf(relapse, relapse.copy(at = at.plusSeconds(1))))),
            with(addiction.copy(relapses = listOf(relapse.copy(triggerIds = listOf(1, 1))))),
            // The trigger is there, but it is one of the other addiction.
            with(addiction.copy(relapses = listOf(relapse.copy(triggerIds = listOf(3))))),
            with(addiction.copy(urges = listOf(urge.copy(triggerIds = listOf(1, 1))))),
            with(addiction.copy(urges = listOf(urge.copy(triggerIds = listOf(3))))),
            with(addiction.copy(urges = listOf(urge, urge))),
            with(addiction.copy(triggers = addiction.triggers + BackupTrigger(3, null, "Twin", false))),
            with(addiction.copy(triggers = addiction.triggers + BackupTrigger(4, null, null, false))),
            with(addiction.copy(triggers = addiction.triggers + BackupTrigger(4, null, "a;b", false))),
            backup.copy(settings = backup.settings.copy(lastAddictionId = 5)),
            backup.copy(settings = backup.settings.copy(weeklyGoalDays = 8)),
        )
        for (file in wrong) assertEquals(file.toString(), BackupError.NOT_A_BACKUP, error(file))
    }

    @Test
    fun aTimeInTheFutureIsAcceptedButNotAnyTime() {
        fun future(at: Instant) = listOf(
            with(press.copy(at = at)),
            with(addiction.copy(relapses = listOf(BackupRelapse(1, at, null, emptyList())))),
            with(addiction.copy(urges = listOf(BackupUrge(1, at, emptyList())))),
            backup.copy(addictions = listOf(addiction, other.copy(startAt = at))),
        )
        for (file in future(Instant.parse("9999-01-01T00:00:00Z"))) {
            assertEquals(BackupJson.Valid(file), parse(backupJson(file)))
        }
        for (file in future(Instant.parse("+10000-01-01T00:00:00Z")) + future(Instant.MAX)) {
            assertEquals(file.toString(), BackupError.NOT_A_BACKUP, error(file))
        }
    }
}
