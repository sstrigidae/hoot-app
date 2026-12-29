package app.hibou.tracker.ui.common

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import java.time.Duration
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals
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

    private fun show() {
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        running.get().setContent { Owl() }
        pass(100)
    }

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    /** The colours along the row of pixels that has the pupils, or the line of a closed eye. */
    private fun eyes(): String {
        // A pixel of the owl is 8 px here, and it stands in the corner. '#' is dark, '.' is not.
        val bitmap = Bitmap.createBitmap(14 * 8, 13 * 8, Bitmap.Config.ARGB_8888)
        running.get().window.decorView.draw(Canvas(bitmap))
        return (0..13).joinToString("") { x ->
            if (bitmap.getColor(x * 8 + 4, 6 * 8 + 4).red() < 0.2f) "#" else "."
        }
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
}
