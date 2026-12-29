package app.hibou.tracker.ui.sport.figure

import app.hibou.tracker.domain.sport.MuscleZone
import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// The classes of assets/figures.json, written by the export of the prototype. Do not edit that file by hand.

@Serializable
data class Figures(
    val bone: Bone,
    val skin: Skin,
    val zones: ZoneShapes,
    val rigid: Rigid,
    val back: BackShapes,
    val front: List<ZonePath>,
    val anatomy: Anatomy,
    /** The drawings of grips and stances, shared by the exercises. */
    val grips: Map<String, Grip>,
    val exercises: Map<String, FigureExercise>,
)

@Serializable
data class Bone(
    val pelvis: Double,
    val chest: Double,
    val shoulderDrop: Double,
    val shoulderZ: Double,
    val hipZ: Double,
    val upper: Double,
    val fore: Double,
    val grip: Double,
    val thigh: Double,
    val shin: Double,
)

/** Outlines of the limbs: [place along the chain, half width in front, half width behind]. */
@Serializable
data class Skin(val arm: List<List<Double>>, val leg: List<List<Double>>, val torso: List<List<Double>>)

/** A muscle on a limb: keys of [place, from, to]. */
@Serializable
data class ZoneShape(val zone: MuscleZone, val keys: List<List<Double>>)

@Serializable
data class ZoneShapes(
    val armSide: List<ZoneShape>,
    val armFront: List<ZoneShape>,
    val armBack: List<ZoneShape>,
    val leg: List<ZoneShape>,
    val torso: List<ZoneShape>,
)

/** Solid parts as SVG paths. */
@Serializable
data class Rigid(
    val head: String,
    val foot: String,
    val footPoint: String,
    val toes: String,
    val fist: String,
    val palm: String,
    val glute: String,
    val gluteZone: String,
)

@Serializable
data class LocalText(val uk: String, val en: String) {
    /** English falls back to Ukrainian until it is translated. */
    fun get(language: String) = if (language == "uk" || en.isEmpty()) uk else en
}

/** A muscle of the body seen from behind or in front, as an SVG path of the right half. */
@Serializable
data class ZonePath(val zone: MuscleZone, val path: String)

/** Half of the body seen from behind, without the arm. */
@Serializable
data class BackShapes(val sil: String, val zones: List<ZonePath>, val flank: String, val head: String)

/** A muscle of a close-up: its outline, two edges its fibres run between, and the side (0 is both). */
@Serializable
data class CloseMuscle(val muscle: String, val path: String, val fibres: List<Double>, val side: Int)

@Serializable
data class Mark(val label: LocalText, val side: Int, val at: List<Double>)

/** What a close-up window shows: which drawing, its centre, turn, stretch and labels. */
@Serializable
data class MuscleWindow(
    val tab: LocalText,
    val side: String,
    val c: List<Double>,
    val rot: Double,
    val s: List<Double>,
    val marks: Map<String, Mark>,
)

@Serializable
data class Anatomy(
    val half: String,
    val armSkin: String,
    val legs: String,
    val muscles: Map<String, List<CloseMuscle>>,
    val views: Map<String, MuscleWindow>,
    val names: Map<String, LocalText>,
)

@Serializable
data class GripShape(val d: String, val matrix: List<Double>, val cls: String, val opacity: Double)

@Serializable
data class Grip(val shapes: List<GripShape>, val title: LocalText, val text: LocalText, val hint: LocalText)

/** The close-up of an exercise: its windows, what is special about it and how much each muscle takes part. */
@Serializable
data class Detail(val views: List<String>, val text: LocalText, val weights: Map<String, Double>)

/** A pose in numbers; [far] replaces some of them for the far side of the body. */
@Serializable
data class Pose(
    val hip: List<Double>? = null,
    val trunk: Double = 0.0,
    val spine: Double = 0.0,
    val neck: Double = 0.0,
    val scap: List<Double>? = null,
    val knee: List<Double>? = null,
    val elbow: List<Double>? = null,
    val arm: Double? = null,
    val flex: List<Double>? = null,
    val point: Double? = null,
    val fk: List<Double>? = null,
    val shift: Double? = null,
    val far: Pose? = null,
    val palm: List<Double>? = null,
    val dx: Double? = null,
    val dz: Double? = null,
    val gripZ: Double? = null,
    val splay: Double? = null,
    val ankle: List<Double>? = null,
    val stance: Double? = null,
    val foot: Double? = null,
    val toe: Double? = null,
    val wrist: Double? = null,
    val grip: List<Double>? = null,
    val open: Double? = null,
    val tilt: Double? = null,
    val lean: Double? = null,
    val legs: Double? = null,
)

@Serializable
data class Step(val pose: String, val move: Double, val hold: Double)

/** A line of a bench, a box and the like. */
@Serializable
data class Prop(val at: List<Double>, val width: Double, val color: String)

@Serializable
data class Kit(val joint: String, val dx: Double, val dy: Double, val radius: Double, val color: String? = null)

@Serializable
data class Rod(val x: Double, val y: Double, val joint: String, val dx: Double, val dy: Double, val width: Double? = null)

@Serializable
data class Cable(val x: Double, val y: Double, val z: Double, val hand: Int? = null)

@Serializable
data class FigureExercise(
    val box: List<Double>,
    val poses: Map<String, Pose>,
    val loop: List<Step>,
    val phases: List<LocalText>,
    val activation: Map<MuscleZone, List<List<Double>>>,
    /** Null for the side view. */
    val view: String? = null,
    val face: String? = null,
    val yaw: Double = 0.0,
    val floor: Boolean = false,
    val follow: Double? = null,
    val sway: Double? = null,
    val anchor: String? = null,
    val ankle: List<Double>? = null,
    val stance: Double? = null,
    val foot: Double? = null,
    val toe: Double? = null,
    val kneeAt: List<Double>? = null,
    val palm: List<Double>? = null,
    val bar: List<Double>? = null,
    val barAt: List<Double>? = null,
    val barOnBack: Boolean = false,
    val barX: Double? = null,
    val gripZ: Double? = null,
    val gear: String? = null,
    val plate: Double? = null,
    val single: Boolean = false,
    val bench: List<Double>? = null,
    val props: List<Prop> = emptyList(),
    val front: List<Prop> = emptyList(),
    val kit: List<Kit> = emptyList(),
    val rods: List<Rod> = emptyList(),
    val cables: List<Cable> = emptyList(),
    val cable: List<Double>? = null,
    val cableTo: String? = null,
    val cableFront: Boolean = false,
    val rings: Boolean = false,
    val backPad: List<Double>? = null,
    val footPlate: Boolean = false,
    val sled: Boolean = false,
    val shapes: Map<MuscleZone, List<List<Double>>> = emptyMap(),
    val foldArms: String? = null,
    val weakSide: Int? = null,
    val restFar: Boolean = false,
    val longHand: Double? = null,
    val paths: Map<MuscleZone, String> = emptyMap(),
    val endBar: Boolean = false,
    val pivot: List<Double>? = null,
    val foreshorten: Boolean = false,
    val armsBehind: Boolean = false,
    val pads: Boolean = false,
    val tubeLegs: Boolean = false,
    val seatLegs: Boolean = false,
    val legsTogether: Boolean = false,
    val legsFront: Boolean = false,
    val detail: Detail,
    val hands: String? = null,
    val feet: String? = null,
)

private val json = Json { ignoreUnknownKeys = true }

fun readFigures(input: InputStream): Figures = json.decodeFromString(input.bufferedReader().use { it.readText() })
