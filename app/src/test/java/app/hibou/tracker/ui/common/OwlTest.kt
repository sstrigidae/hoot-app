package app.hibou.tracker.ui.common

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.R
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.ui.addiction.addictionOwl
import java.time.Duration
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class OwlTest {
    private val app = ApplicationProvider.getApplicationContext<App>()
    private lateinit var running: ActivityController<ComponentActivity>

    @Before
    fun prepare() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    }

    @After
    fun close() {
        if (::running.isInitialized) running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun show(owl: Int = R.drawable.owl) {
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        running.get().setContent { Owl(owl) }
        pass(100)
    }

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    /** The colours along the row of pixels that has the pupils, or the line of a closed eye. */
    private fun eyes(): String {
        // '#' is dark, '.' is not.
        val bitmap = picture()
        return (0..13).joinToString("") { x ->
            if (bitmap.getColor(x * 8 + 4, 6 * 8 + 4).red() < 0.2f) "#" else "."
        }
    }

    /** A pixel of the owl is 8 px here, and it stands in the corner. */
    private fun picture(): Bitmap {
        val bitmap = Bitmap.createBitmap(23 * 8, 13 * 8, Bitmap.Config.ARGB_8888)
        running.get().window.decorView.draw(Canvas(bitmap))
        return bitmap
    }

    /** What the owl has, without the owl itself. */
    private fun prop(): List<Int> {
        val bitmap = picture()
        return (0..12).flatMap { y -> (14..22).map { x -> bitmap.getPixel(x * 8 + 4, y * 8 + 4) } }
    }

    private fun seenDuring(seconds: Int): Set<String> =
        (1..seconds * 10).map {
            pass(100)
            eyes()
        }.toSet()

    @Test
    fun thePausesLastSecondsAndDiffer() {
        val random = Random(1)
        val moves = List(200) { nextEyeMoves(random) }

        assertTrue(moves.all { it.first().first == Eyes.AHEAD && it.first().second in 3_000..9_000 })
        assertTrue(moves.map { it.first().second }.toSet().size > 100)
        assertEquals(Eyes.entries.toSet(), moves.flatten().map { it.first }.toSet())
    }

    @Test
    fun theOwlLooksAsideAndBlinks() {
        show()

        assertEquals("...##....##...", eyes())
        assertEquals(
            setOf("...##....##...", "..##....##....", "....##....##..", "..####..####.."),
            seenDuring(400),
        )
    }

    @Test
    fun theEyesRestWhileTheAppIsAway() {
        show()
        running.pause().stop()
        pass(10_000)

        assertEquals(1, seenDuring(60).size)
        running.start().resume()
        assertTrue(seenDuring(60).size > 1)
    }

    @Test
    fun theEyesStayStillWithAnimationsOff() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        show()

        assertEquals(setOf("...##....##..."), seenDuring(60))
    }

    private fun tap() {
        val view = running.get().window.decorView
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, time, action, 20f, 20f, 0)
            view.dispatchTouchEvent(event)
            event.recycle()
        }
        pass(20)
    }

    @Test
    fun aTapBlinksAnOwlThatHasNothingToMove() {
        show()

        tap()

        assertEquals("..####..####..", eyes())
        pass(200)
        assertEquals("...##....##...", eyes())
    }

    @Test
    fun aTapMovesTheThingAtOnceAndTapsDoNotPileUp() {
        show(R.drawable.owl_sport)
        val still = prop()

        tap()
        assertTrue(prop() != still)
        // Twice during the burst, which lasts 1.76 s.
        pass(200)
        tap()
        tap()
        pass(1_700)

        // The next burst of its own comes only after a pause of at least 5 s.
        repeat(40) {
            assertEquals(still, prop())
            pass(100)
        }
    }

    @Test
    fun aTapDoesNothingWithAnimationsOff() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        show(R.drawable.owl_sport)
        val still = prop()

        tap()

        assertEquals(still, prop())
        assertEquals("...##....##..", eyes().dropLast(1))
    }

    @Test
    fun theWingsMirrorEachOtherInTheColoursOfTheOwl() {
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        running.get().setContent {
            // Room of 3 pixels of the owl on both sides, as the wings reach out of the picture.
            OwlPicture(R.drawable.owl, Modifier.padding(horizontal = 12.dp).height(52.dp), wings = Color.Red to Color.Blue)
        }
        pass(100)
        val bitmap = picture()
        fun at(x: Int, y: Int) = bitmap.getPixel((x + 3) * 8 + 4, y * 8 + 4)

        val left = listOf(-2 to 6, -1 to 6, -3 to 7, -2 to 7, -1 to 7, -2 to 8)
        for ((x, y) in left) {
            assertEquals("$x $y", android.graphics.Color.RED, at(x, y))
            assertEquals("${13 - x} $y", android.graphics.Color.RED, at(13 - x, y))
        }
        assertEquals(android.graphics.Color.BLUE, at(-3, 8))
        assertEquals(android.graphics.Color.BLUE, at(16, 8))
        // Nothing is there, as above the wing.
        val background = at(-3, 0)
        assertEquals(background, at(-3, 6))
        assertEquals(background, at(16, 6))
    }

    @Test
    fun everyOwlHasTheEyesInTheSamePlace() {
        show()
        for (owl in AddictionPreset.entries.map { addictionOwl(it, null) } + R.drawable.owl_sport) {
            running.get().setContent { Owl(owl) }
            pass(100)
            // The last pixel can be the outline of what the owl has.
            assertEquals(app.resources.getResourceEntryName(owl), "...##....##..", eyes().dropLast(1))
        }
    }

    @Test
    fun theFramesOfAPropFollowAPauseAndHaveTheSizeOfTheStillOwl() {
        val random = Random(1)
        val moving = mapOf(
            R.drawable.owl_caffeine to 4_000L..9_000L,
            R.drawable.owl_vaping to 6_000L..12_000L,
            R.drawable.owl_sport to 5_000L..10_000L,
            R.drawable.owl_gambling to 6_000L..12_000L,
            R.drawable.owl_social to 5_000L..10_000L,
            R.drawable.owl_smoking to 6_000L..12_000L,
        )
        for ((owl, pause) in moving) repeat(50) {
            val moves = nextPropMoves(owl, random)!!
            assertEquals(owl, moves.first().first)
            assertTrue(moves.first().second in pause)
            assertTrue(moves.drop(1).all { it.second in 100..500 })
            for ((frame, _) in moves) {
                assertEquals(app.getDrawable(owl)!!.intrinsicWidth, app.getDrawable(frame)!!.intrinsicWidth)
            }
        }
        for (owl in AddictionPreset.entries.map { addictionOwl(it, null) } + PaletteColor.entries.map { addictionOwl(null, it) } +
            R.drawable.owl - moving.keys) {
            assertNull(nextPropMoves(owl, random))
        }
    }

    @Test
    fun theDumbbellIsLiftedNowAndThenWhileTheEyesGoOn() {
        show(R.drawable.owl_sport)
        val still = prop()

        val seen = (1..600).map {
            pass(100)
            prop() to eyes()
        }

        assertEquals(3, seen.map { it.first }.toSet().size)
        assertEquals(still, seen.groupingBy { it.first }.eachCount().maxBy { it.value }.key)
        assertTrue(seen.map { it.second }.toSet().size > 1)
    }

    @Test
    fun theDumbbellGoesDownWhenTheAppIsLeftAndStaysThere() {
        show(R.drawable.owl_sport)
        val still = prop()
        repeat(200) { if (prop() == still) pass(50) }
        assertTrue(prop() != still)

        running.pause().stop()
        pass(100)

        repeat(200) {
            assertEquals(still, prop())
            pass(100)
        }
    }

    @Test
    fun theDumbbellStaysStillWithAnimationsOff() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        show(R.drawable.owl_sport)

        assertEquals(1, (1..300).map { pass(100).let { prop() } }.toSet().size)
    }
}
