package app.hibou.tracker.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.UrgeOutcome
import java.time.Instant

@Entity(tableName = "addiction", indices = [Index("name", unique = true), Index("preset", unique = true)])
data class AddictionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    @ColumnInfo(name = "start_at") val startAt: Instant,
    val preset: AddictionPreset?,
    /** Only a custom addiction shows it. Null is the brown owl. */
    @ColumnInfo(name = "owl_color") val owlColor: PaletteColor? = null,
)

@Entity(
    tableName = "relapse",
    indices = [Index("addiction_id", "at", unique = true)],
    foreignKeys = [
        ForeignKey(
            entity = AddictionEntity::class,
            parentColumns = ["id"],
            childColumns = ["addiction_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RelapseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "addiction_id") val addictionId: Long,
    val at: Instant,
    val note: String?,
)

@Entity(
    tableName = "trigger",
    indices = [Index("addiction_id")],
    foreignKeys = [
        ForeignKey(
            entity = AddictionEntity::class,
            parentColumns = ["id"],
            childColumns = ["addiction_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class TriggerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "addiction_id") val addictionId: Long,
    @ColumnInfo(name = "builtin_key") val builtin: BuiltinTrigger?,
    val name: String?,
    val hidden: Boolean,
)

@Entity(
    tableName = "relapse_trigger",
    primaryKeys = ["relapse_id", "trigger_id"],
    indices = [Index("trigger_id")],
    foreignKeys = [
        ForeignKey(
            entity = RelapseEntity::class,
            parentColumns = ["id"],
            childColumns = ["relapse_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TriggerEntity::class,
            parentColumns = ["id"],
            childColumns = ["trigger_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RelapseTriggerEntity(
    @ColumnInfo(name = "relapse_id") val relapseId: Long,
    @ColumnInfo(name = "trigger_id") val triggerId: Long,
)

@Entity(
    tableName = "urge",
    indices = [Index("addiction_id")],
    foreignKeys = [
        ForeignKey(
            entity = AddictionEntity::class,
            parentColumns = ["id"],
            childColumns = ["addiction_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class UrgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "addiction_id") val addictionId: Long,
    val at: Instant,
    val outcome: UrgeOutcome?,
)

@Entity(
    tableName = "urge_trigger",
    primaryKeys = ["urge_id", "trigger_id"],
    indices = [Index("trigger_id")],
    foreignKeys = [
        ForeignKey(
            entity = UrgeEntity::class,
            parentColumns = ["id"],
            childColumns = ["urge_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TriggerEntity::class,
            parentColumns = ["id"],
            childColumns = ["trigger_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class UrgeTriggerEntity(
    @ColumnInfo(name = "urge_id") val urgeId: Long,
    @ColumnInfo(name = "trigger_id") val triggerId: Long,
)

data class UrgeWithTriggers(
    @Embedded val urge: UrgeEntity,
    @Relation(
        entity = UrgeTriggerEntity::class,
        parentColumn = "id",
        entityColumn = "urge_id",
        projection = ["trigger_id"],
    )
    val triggerIds: List<Long>,
)
