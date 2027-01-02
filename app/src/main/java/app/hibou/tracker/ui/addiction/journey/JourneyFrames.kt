package app.hibou.tracker.ui.addiction.journey

import androidx.compose.ui.geometry.Offset
import app.hibou.tracker.domain.addiction.Animation
import app.hibou.tracker.domain.addiction.Journey
import app.hibou.tracker.domain.addiction.journey
import java.time.Duration

// The animations of the owl's journey (design A9), frame by frame. Between frames the owl jumps.

internal enum class Pose { SIT, BLINK, FLY }

internal sealed interface Place {
    /** The platform the owl leaves, under the one it goes to. */
    data object From : Place

    /** The platform of the last mark reached, [lift] above it for a hop. */
    data class To(val lift: Float = 0f) : Place

    /** Halfway across, [lift] above the higher of the two platforms. */
    data class Between(val lift: Float) : Place

    data class Point(val x: Float, val y: Float) : Place
}

/** [before] is a frame in the scene that the owl leaves for the next one. */
internal data class Frame(val place: Place, val pose: Pose, val millis: Long, val before: Boolean = false)

/** The only frame of a tap on the owl. */
internal val TAP = Frame(Place.To(lift = 6f), Pose.BLINK, 180)

private fun hop(lift: Float, pose: Pose, sit: Long, move: Long) = listOf(
    Frame(Place.From, Pose.SIT, sit),
    Frame(Place.Between(lift), pose, move),
    Frame(Place.To(), Pose.SIT, 1300),
)

internal fun frames(animation: Animation): List<Frame> = when (animation) {
    Animation.BRANCH -> hop(12f, Pose.BLINK, 900, 320)
    // From the branch of 14 up to the crown and into the low cloud.
    Animation.TAKE_OFF -> listOf(
        Frame(Place.From, Pose.SIT, 800, before = true),
        Frame(Place.To(), Pose.SIT, 500, before = true),
        Frame(Place.Point(36f, -2f), Pose.FLY, 300, before = true),
        Frame(Place.Point(60f, 226f), Pose.FLY, 300),
        Frame(Place.To(), Pose.SIT, 1300),
    )
    Animation.CLOUD -> hop(20f, Pose.FLY, 800, 350)
    // From the cloud of 90 over the one of 180 to the same cloud at the bottom of space.
    Animation.TO_SPACE -> listOf(
        Frame(Place.From, Pose.SIT, 800, before = true),
        Frame(Place.To(), Pose.FLY, 350, before = true),
        Frame(Place.Point(100f, 6f), Pose.FLY, 300, before = true),
        Frame(Place.Point(60f, 222f), Pose.FLY, 300),
        Frame(Place.To(), Pose.SIT, 1300),
    )
    // Task 113.
    Animation.MOON -> emptyList()
    Animation.PLANET -> hop(18f, Pose.FLY, 800, 350)
}

/**
 * Where the owl is in a [frame] drawn over the scene of [journey], as in [owlSeat]. [fromBottom] starts at the
 * base of the scene instead of the platform under the one it goes to.
 */
internal fun frameSeat(frame: Frame, journey: Journey, fromBottom: Boolean): Offset {
    val to = reachedPlatform(journey)
    fun from() = platformSeat(journey, if (fromBottom) 0 else to - 1)
    return when (val place = frame.place) {
        Place.From -> from()
        is Place.To -> platformSeat(journey, to) - Offset(0f, place.lift)
        is Place.Between -> {
            val start = from()
            val end = platformSeat(journey, to)
            Offset((start.x + end.x) / 2 + 6, minOf(start.y, end.y) - place.lift)
        }
        is Place.Point -> Offset(place.x, place.y)
    }
}

/** The scene that the owl leaves when it reaches the first mark of the next one, with that mark at its top. */
internal fun sceneBefore(journey: Journey, streakDays: Double, record: Duration?): Journey {
    val mark = checkNotNull(journey.reached)
    return journey(minOf(streakDays, mark - 1e-6), record).copy(reached = mark)
}
