package app.hibou.tracker.data

import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.db.CustomExerciseEntity
import app.hibou.tracker.data.db.CustomExerciseZoneEntity
import app.hibou.tracker.data.db.SportDao
import app.hibou.tracker.data.db.WorkoutSetEntity
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SportRepository(
    private val dao: SportDao,
    private val catalog: List<CatalogExercise>,
    private val language: () -> String = { Locale.getDefault().language },
) {
    val sets: Flow<List<WorkoutSet>> = dao.sets().map { rows ->
        rows.map { WorkoutSet(it.id, it.exerciseId, it.at, it.weightKg, it.reps, it.seconds) }
    }

    val customExercises: Flow<List<Exercise>> = dao.customExercises().map { rows ->
        rows.map { row ->
            Exercise(
                id = row.exercise.id,
                name = row.exercise.name,
                type = row.exercise.type,
                zones = row.zones.associate { it.zone to it.level },
            )
        }
    }

    val exercises: Flow<List<Exercise>> = customExercises.map { custom ->
        catalog.map { it.toExercise(language()) } + custom
    }

    suspend fun addSet(set: WorkoutSet): Long = dao.insertSet(set.toEntity())

    suspend fun updateSet(set: WorkoutSet) = dao.updateSet(set.toEntity())

    suspend fun deleteSet(set: WorkoutSet) = dao.deleteSet(set.toEntity())

    suspend fun addCustomExercise(name: String, type: ExerciseType, zones: Map<MuscleZone, Involvement>): String {
        val id = "custom:${UUID.randomUUID()}"
        dao.insertExerciseWithZones(
            CustomExerciseEntity(id, name, type),
            zones.map { (zone, level) -> CustomExerciseZoneEntity(id, zone, level) },
        )
        return id
    }

    private fun WorkoutSet.toEntity() = WorkoutSetEntity(id, exerciseId, at, weightKg, reps, seconds)
}
