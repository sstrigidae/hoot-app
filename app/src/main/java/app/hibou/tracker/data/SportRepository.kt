package app.hibou.tracker.data

import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.db.CustomExerciseEntity
import app.hibou.tracker.data.db.CustomExerciseZoneEntity
import app.hibou.tracker.data.db.ImportCount
import app.hibou.tracker.data.db.SportDao
import app.hibou.tracker.data.db.WorkoutSetEntity
import app.hibou.tracker.data.transfer.SportCsvRow
import app.hibou.tracker.domain.sport.CUSTOM_PREFIX
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.PERIODS
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.dayStart
import app.hibou.tracker.domain.sport.fits
import app.hibou.tracker.domain.sport.newCustomId
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SportRepository(
    private val dao: SportDao,
    private val catalog: List<CatalogExercise>,
) {
    val sets: Flow<List<WorkoutSet>> = dao.sets().map { rows -> rows.map { it.toSet() } }

    /** What the "Today" screen needs: the sets of the longest period and of the last day before [today]. */
    fun recentSets(today: LocalDate, zone: ZoneId): Flow<List<WorkoutSet>> =
        dao.setsSince(dayStart(today.minusDays(PERIODS.max().toLong()), zone), dayStart(today, zone))
            .map { rows -> rows.map { it.toSet() } }

    val customExercises: Flow<List<Exercise>> = dao.customExercises().map { rows ->
        rows.map { row ->
            Exercise(
                id = row.exercise.id,
                nameUk = row.exercise.name,
                nameEn = row.exercise.name,
                type = row.exercise.type,
                zones = row.zones.associate { it.zone to it.level },
            )
        }
    }

    val exercises: Flow<List<Exercise>> = customExercises.map { custom ->
        catalog.map { it.toExercise() } + custom
    }

    suspend fun addSet(set: WorkoutSet): Long = dao.insertSet(set.toEntity())

    /** Puts deleted sets back, except where their own exercise is gone or has got a type that they do not fit. */
    suspend fun restoreSets(sets: List<WorkoutSet>) =
        // A catalog exercise has no own type here, is never deleted and never changes it.
        dao.insertSetsIf(sets.map { it.toEntity() }) { entity, type ->
            !entity.exerciseId.startsWith(CUSTOM_PREFIX) || type != null && sets.first { it.id == entity.id }.fits(type)
        }

    suspend fun updateSet(set: WorkoutSet) = dao.updateSet(set.toEntity())

    suspend fun deleteSets(sets: List<WorkoutSet>) = dao.deleteSets(sets.map { it.toEntity() })

    suspend fun addCustomExercise(name: String, type: ExerciseType, zones: Map<MuscleZone, Involvement>): String {
        val id = newCustomId()
        dao.insertExerciseWithZones(CustomExerciseEntity(id, name, type), zones.toEntities(id))
        return id
    }

    /**
     * Returns false and changes nothing if the exercise has sets: they were recorded for the old one.
     * Only zones can still be set then, if it has none.
     */
    suspend fun updateCustomExercise(
        id: String,
        name: String,
        type: ExerciseType,
        zones: Map<MuscleZone, Involvement>,
    ): Boolean = dao.updateExerciseIfAllowed(CustomExerciseEntity(id, name, type), zones.toEntities(id))

    /** Removes an own exercise for good, with every set of it. */
    suspend fun deleteCustomExercise(id: String) {
        require(id.startsWith(CUSTOM_PREFIX))
        dao.deleteExerciseWithSets(id)
    }

    /** All rows or none. An unknown exercise becomes an own one without zones. */
    suspend fun importSets(rows: List<SportCsvRow>, zone: ZoneId): ImportCount =
        dao.importSets(rows, catalog.map { it.toExercise() }, zone)

    private fun Map<MuscleZone, Involvement>.toEntities(id: String) =
        map { (zone, level) -> CustomExerciseZoneEntity(id, zone, level) }

    private fun WorkoutSetEntity.toSet() = WorkoutSet(id, exerciseId, at, weightKg, reps, seconds)

    private fun WorkoutSet.toEntity() = WorkoutSetEntity(id, exerciseId, at, weightKg, reps, seconds)
}
