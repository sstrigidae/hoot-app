package app.hibou.tracker.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import java.time.Instant

@Entity(tableName = "workout_set", indices = [Index("exercise_id"), Index("at")])
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val at: Instant,
    @ColumnInfo(name = "weight_kg") val weightKg: Double?,
    val reps: Int?,
    val seconds: Int?,
)

@Entity(tableName = "custom_exercise")
data class CustomExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: ExerciseType,
)

@Entity(
    tableName = "custom_exercise_zone",
    primaryKeys = ["exercise_id", "zone"],
    foreignKeys = [
        ForeignKey(
            entity = CustomExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class CustomExerciseZoneEntity(
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val zone: MuscleZone,
    val level: Involvement,
)

data class CustomExerciseWithZones(
    @Embedded val exercise: CustomExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "exercise_id")
    val zones: List<CustomExerciseZoneEntity>,
)
