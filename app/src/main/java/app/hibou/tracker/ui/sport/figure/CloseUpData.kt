package app.hibou.tracker.ui.sport.figure

import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// The classes of assets/closeups.json, the grips and stances designed in docs/mockups/grip. Do not edit that file by hand.

@Serializable
data class CloseUps(
    /** Width and height of every drawing, in its own units. */
    val viewBox: List<Float>,
    /** Token to [light, dark]. */
    val colors: Map<String, List<String>>,
    val strings: Map<String, LocalText>,
    /** Hands and shoes used by several drawings. */
    val parts: Map<String, List<CloseUpOp>>,
    val drawings: Map<String, CloseUpDrawing>,
    val exercises: Map<String, ExerciseCloseUps>,
)

@Serializable
data class CloseUpDrawing(val title: String, val text: String, val hint: String, val ops: List<CloseUpOp>)

@Serializable
data class ExerciseCloseUps(val hands: String? = null, val feet: String? = null)

/** A shape ([d]), a part ([use], [m]) or a text ([t]). */
@Serializable
data class CloseUpOp(
    val d: String? = null,
    val f: String? = null,
    val s: String? = null,
    val w: Float = 0f,
    val dash: List<Float>? = null,
    val o: Float = 1f,
    val use: String? = null,
    val m: List<Float>? = null,
    val t: String? = null,
    val x: Float = 0f,
    val y: Float = 0f,
    val size: Float = 0f,
    val c: String? = null,
    val a: String = "start",
    val b: Boolean = false,
)

private val json = Json { ignoreUnknownKeys = true }

fun readCloseUps(input: InputStream): CloseUps = json.decodeFromString(input.bufferedReader().use { it.readText() })
