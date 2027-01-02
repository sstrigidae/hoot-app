package app.hibou.tracker.ui.addiction.journey

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Shown
import app.hibou.tracker.domain.addiction.journey
import java.time.Duration
import java.time.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
// Like the other tests of screens: the tests without a screen can leave the dispatcher of Compose stuck.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class JourneyCardTest {
    private val app = ApplicationProvider.getApplicationContext<App>()
    private lateinit var running: ActivityController<ComponentActivity>

    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private var stored by mutableStateOf<Shown?>(Shown(start.epochSecond, 7))
    private var periodStart by mutableStateOf(start)
    private var streak by mutableStateOf(Duration.ofDays(14))
    private val saved = mutableListOf<Shown>()
    private var resting by mutableStateOf(true)

    @Before
    fun prepare() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    }

    @After
    fun close() {
        running.pause().stop().destroy()
        pass(5_000)
    }

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun show() {
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        setCard()
    }

    private fun setCard() {
        running.get().setContent {
            JourneyCard(
                addictionId = 1,
                periodStart = periodStart,
                streak = streak,
                record = null,
                owl = R.drawable.owl,
                body = Color.Red to Color.Black,
                resting = resting,
                shown = stored,
                load = { stored },
                save = {
                    stored = it
                    saved += it
                },
                modifier = Modifier.size(170.dp, 286.dp),
            )
        }
        pass(100)
    }

    @Test
    fun aNewMarkIsRememberedAtOnceAndOnlyOnce() {
        show()
        assertEquals(listOf(Shown(start.epochSecond, 14)), saved)

        pass(5_000)
        running.pause().resume()
        pass(5_000)

        assertEquals(1, saved.size)
    }

    @Test
    fun nothingIsRememberedWhileThePageIsSliding() {
        resting = false
        show()
        pass(5_000)
        assertEquals(emptyList<Shown>(), saved)

        resting = true
        pass(100)

        assertEquals(listOf(Shown(start.epochSecond, 14)), saved)
    }

    @Test
    fun nothingIsRememberedUntilTheAppIsInFront() {
        resting = false
        show()
        running.pause()
        resting = true
        pass(1_000)
        assertEquals(emptyList<Shown>(), saved)

        running.resume()
        pass(100)

        assertEquals(1, saved.size)
    }

    /** The card as it looks now. */
    private fun picture(): Bitmap {
        val bitmap = Bitmap.createBitmap(340, 572, Bitmap.Config.ARGB_8888)
        running.get().window.decorView.draw(Canvas(bitmap))
        return bitmap
    }

    /** The card with nothing to play, the owl on its seat. */
    private fun still(): Bitmap {
        val before = stored
        stored = Shown(periodStart.epochSecond, journey(streak.toDays().toDouble(), null).reached ?: 0)
        show()
        val picture = picture()
        running.pause().stop().destroy()
        stored = before
        saved.clear()
        return picture
    }

    @Test
    fun withAnimationsOffTheOwlIsOnItsSeatAtOnceAndTheMarkIsRemembered() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val still = still()

        show()

        repeat(30) {
            assertTrue(still.sameAs(picture()))
            pass(100)
        }
        assertEquals(listOf(Shown(start.epochSecond, 14)), saved)
    }

    @Test
    fun aRotationDoesNotPlayTheMarkAgain() {
        val still = still()
        show()
        assertFalse(still.sameAs(picture()))

        // As a rotation does it: a new activity from the saved state of the old one.
        val state = Bundle()
        running.saveInstanceState(state).pause().stop().destroy()
        running = Robolectric.buildActivity(ComponentActivity::class.java).setup(state)
        setCard()
        pass(100)

        assertTrue(still.sameAs(picture()))
        assertEquals(1, saved.size)
    }

    @Test
    fun aRelapseStopsTheAnimationAndStartsAFreshJourney() {
        val later = start + Duration.ofDays(14)
        periodStart = later
        streak = Duration.ZERO
        val bottom = still()
        periodStart = start
        streak = Duration.ofDays(14)
        show()

        periodStart = later
        streak = Duration.ZERO
        pass(100)

        assertEquals(Shown(later.epochSecond, 0), saved.last())
        repeat(30) {
            assertTrue(bottom.sameAs(picture()))
            pass(100)
        }
    }

    @Test
    fun theMoonPlaysOnce() {
        streak = Duration.ofDays(365)
        val still = still()
        stored = Shown(start.epochSecond, 180)

        show()
        assertFalse(still.sameAs(picture()))
        pass(4_000)
        assertTrue(still.sameAs(picture()))

        running.pause().resume()
        pass(100)

        assertTrue(still.sameAs(picture()))
        assertEquals(listOf(Shown(start.epochSecond, 365)), saved)
    }
}
