package app.hibou.tracker.ui

import android.app.LocaleManager
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.App
import app.hibou.tracker.MainActivity
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w600dp-h900dp")
class MainActivityTest {
    @get:Rule val noonZone = NoonZone()
    private lateinit var running: ActivityController<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<App>()

    @Before
    fun prepare() {
        // Frames come only as the time moves, otherwise an endless animation never lets the looper go idle.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
    }

    /** Compose shares its frame clock between tests, so none may leave a frame waiting. */
    @After
    fun close() {
        running.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    private fun addPullUps(): Unit = runBlocking {
        app.container.sportRepository.addSet(WorkoutSet(exerciseId = "pull_up", at = Instant.now(), reps = 8))
    }

    private fun views(view: View): List<View> =
        listOf(view) + (view as? ViewGroup)?.children.orEmpty().flatMap(::views)

    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)

    /** Dialogs and panels are windows of their own, so all of them count. */
    private fun nodes() = WindowInspector.getGlobalWindowViews().flatMap(::views).filterIsInstance<RootForTest>()
        // Nothing is drawn here, and it is drawing that lays out the changes.
        .onEach { it.measureAndLayoutForTest() }
        .flatMap { nodes(it.semanticsOwner.unmergedRootSemanticsNode) }

    private fun texts() = nodes().flatMap {
        it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } +
            it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            listOfNotNull(it.config.getOrNull(SemanticsProperties.EditableText)?.text)
    }

    private fun waitFor(text: String) {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            if (text in texts()) return
            Thread.sleep(10)
        }
        throw AssertionError("No \"$text\" in ${texts()}")
    }

    private fun isSelected(label: String) = nodes().any { node ->
        node.config.getOrNull(SemanticsProperties.Selected) == true &&
            nodes(node).any { child -> child.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true }
    }

    private fun click(label: String) {
        waitFor(label)
        val button = nodes().last {
            it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true ||
                it.config.getOrNull(SemanticsProperties.Text)?.any { text -> text.text == label } == true
        }
        val click = generateSequence(button) { it.parent }
            .firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick) }
        assertTrue(click.action!!())
    }

    private fun start(): ActivityController<MainActivity> =
        Robolectric.buildActivity(MainActivity::class.java).setup().also { running = it }

    /** What the system does after the choice: the activity is made anew. */
    private fun changeLanguage(tag: String) {
        RuntimeEnvironment.setQualifiers("+$tag")
        running.configurationChange(app.resources.configuration).visible()
    }

    @Test
    fun screenshotsAreAllowed() {
        assertEquals(0, start().get().window.attributes.flags and FLAG_SECURE)
    }

    @Test
    fun theLanguageInUseIsSelectedAndAnotherCanBeChosen() {
        val locales = app.getSystemService(LocaleManager::class.java)
        start()
        click("Settings")
        waitFor("English")
        assertTrue(isSelected("English"))
        assertFalse(isSelected("Українська"))
        assertTrue(locales.applicationLocales.isEmpty)

        click("Українська")
        assertEquals("uk", locales.applicationLocales.toLanguageTags())
        changeLanguage("uk")

        waitFor("Днів на тиждень для серії")
        assertTrue(isSelected("Українська"))
        assertFalse(isSelected("English"))
    }

    @Test
    @Config(sdk = [32])
    fun withoutTheLanguageOfAnAppThereIsNoChoice() {
        start()
        click("Settings")
        waitFor("Days per week for the streak")
        assertFalse("English" in texts())
    }

    @Test
    fun anOpenPanelAndWhatWasTypedOutliveAChangeOfTheLanguage() {
        addPullUps()
        start()
        click("Add set")
        click("Pull-up")
        waitFor("Progress and records")
        click("8")
        waitFor("Delete")
        val field = nodes().last { it.config.getOrNull(SemanticsProperties.EditableText)?.text == "8" }
        assertTrue(field.config[SemanticsActions.SetText].action!!(AnnotatedString("123")))
        waitFor("123")

        changeLanguage("uk")

        waitFor("Видалити")
        waitFor("123")
        waitFor("Підтягування")
        // In Ukrainian the English name stays, under the Ukrainian one.
        waitFor("Pull-up")
    }

    private fun addOldPullUps(): Unit = runBlocking {
        val at = Instant.now() - Duration.ofDays(3)
        app.container.sportRepository.addSet(WorkoutSet(exerciseId = "pull_up", at = at, reps = 8))
    }

    /** Both screens are there while one slides over to the other, with the same texts on them. */
    private fun finishSlide() = repeat(60) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
        nodes()
    }

    /** Deletes the only set of the day that is open. */
    private fun deleteTheSet() {
        click("8")
        click("Delete")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    @Test
    fun aPastDayOpensFromTodayWhichOffersToUndoItsLastSet() {
        addOldPullUps()
        start()
        waitFor("Nothing today yet")
        click("Pull-up")
        finishSlide()
        deleteTheSet()

        waitFor("Add your first set")
        click("Undo")
        waitFor("Nothing today yet")
    }

    @Test
    fun aDayOpensFromAllWorkoutsWhichOffersToUndoItsLastSet() {
        addOldPullUps()
        start()
        click("All workouts")
        finishSlide()
        click("Pull-up")
        finishSlide()
        deleteTheSet()

        click("Undo")
        waitFor("Pull-up")
    }

    @Test
    fun backBeforeTheSlideHasMovedReturnsToSport() {
        val activity = start().get()
        // The home screen is loaded, so the label of the button changes with the tab.
        click("Addiction")
        waitFor("Add addiction")
        click("Sport")
        waitFor("Add set")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))

        click("Addiction")
        // Stops at the first frame that marks the other tab, before the pages have moved.
        var waited = 0
        while (!isSelected("Addiction") && waited++ < 1000) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1))
        }
        activity.onBackPressedDispatcher.onBackPressed()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))

        assertTrue(isSelected("Sport"))
        assertFalse(activity.isFinishing)
    }

    @Test
    fun theBarFollowsTheTabAndBackReturnsToSport() {
        val activity = start().get()
        waitFor("Today")
        click("Addiction")
        waitFor("Add addiction")

        activity.onBackPressedDispatcher.onBackPressed()
        // Both pages are there while one slides over to the other.
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            nodes()
        }
        waitFor("Add set")
        assertFalse("Add addiction" in texts())
        assertFalse(activity.isFinishing)
        // On the first tab "Back" leaves the app again.
        assertFalse(activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun closeOnSetReturnsToSportInOneTap() {
        // The picker lists a used exercise without a search.
        addOldPullUps()
        val activity = start().get()
        click("Add set")
        click("Pull-up")
        waitFor("Progress and records")
        finishSlide()

        click("Close")
        finishSlide()

        waitFor("Nothing today yet")
        assertFalse("Close" in texts())
        assertFalse("Search exercise" in texts())
        assertFalse(activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun closeOnSetReturnsToTheUrgeItWasStartedFrom() {
        // The picker lists a used exercise without a search.
        addOldPullUps()
        runBlocking { app.container.addictionRepository.addAddiction("Example", Instant.EPOCH) }
        val activity = start().get()
        click("Addiction")
        // The button has its label while the addiction is still loading, and then does nothing.
        waitFor("History")
        click("I feel an urge")
        waitFor("Do a set and put the phone down")
        finishSlide()
        click("Add set")
        finishSlide()
        click("Pull-up")
        waitFor("Progress and records")
        finishSlide()

        click("Close")
        // A second tap while the screen is still sliding away must not close the urge too.
        click("Close")
        finishSlide()

        waitFor("Do a set and put the phone down")
        assertFalse("Close" in texts())
        assertFalse("Search exercise" in texts())
        activity.onBackPressedDispatcher.onBackPressed()
        finishSlide()
        waitFor("I feel an urge")
    }

    @Test
    fun aPresetIsChosenAndFollowsTheLanguage() {
        start()
        click("Addiction")
        click("Add addiction")
        click("Alcohol")
        waitFor("Alcohol")
        assertTrue(isSelected("Alcohol"))
        click("Add")
        waitFor("History")
        waitFor("Alcohol")
        assertEquals(
            AddictionPreset.ALCOHOL,
            runBlocking { app.container.addictionRepository.addictions.first().single().preset },
        )

        changeLanguage("uk")

        waitFor("Алкоголь")
        assertFalse("Alcohol" in texts())
    }
}
