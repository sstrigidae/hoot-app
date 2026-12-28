package app.hibou.tracker.data.catalog

import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CatalogName(val uk: String, val en: String)

@Serializable
data class CatalogExercise(
    val id: String,
    val type: ExerciseType,
    val name: CatalogName,
    val zones: Map<MuscleZone, Involvement>,
    val family: String? = null,
    val level: Int? = null,
) {
    fun toExercise(language: String) =
        Exercise(id, if (language == "uk") name.uk else name.en, type, zones)
}

fun readCatalog(input: InputStream): List<CatalogExercise> =
    Json.decodeFromString(input.bufferedReader().use { it.readText() })
