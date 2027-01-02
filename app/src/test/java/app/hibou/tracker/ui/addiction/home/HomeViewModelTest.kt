package app.hibou.tracker.ui.addiction.home

import android.content.Context
import android.content.res.Configuration
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.AppContainer
import app.hibou.tracker.R
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.addiction.Relapse
import app.hibou.tracker.domain.addiction.RelapseTimeError
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.domain.addiction.UrgeOutcome
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = AppDatabase.open(context)
    private val repository = AddictionRepository(database.addictionDao())
    private val settings = AppContainer(context).settings
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private val start = Instant.parse("2020-01-01T08:00:00Z")
    private var now = start + Duration.ofDays(1)
    private val viewModel = HomeViewModel(repository, settings) { now }

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private fun add(name: String): Long = runBlocking { checkNotNull(repository.addAddiction(name, start)) }

    private fun waitFor(condition: (Home) -> Boolean): Home {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            viewModel.home.value?.takeIf(condition)?.let { return it }
            Thread.sleep(10)
        }
        throw AssertionError("Still ${viewModel.home.value}")
    }

    @Test
    fun withoutAddictionsThereIsNothingToCount() {
        viewModel.home.launchIn(scope)

        assertNull(waitFor { true }.current)
    }

    @Test
    fun theChosenAddictionIsRememberedAndTheFirstOneTakesTheDeletedOnesPlace() {
        val first = add("First")
        val second = add("Second")
        viewModel.home.launchIn(scope)
        waitFor { it.current?.addiction?.id == first }

        viewModel.select(second)
        waitFor { it.current?.addiction?.id == second }
        // As after a restart of the app.
        val restarted = HomeViewModel(repository, settings) { now }
        restarted.home.launchIn(scope)
        waitFor { restarted.home.value?.current?.addiction?.id == second }

        runBlocking { repository.deleteAddiction(second) }
        waitFor { it.current?.addiction?.id == first }
    }

    @Test
    fun aNewRelapseIsCountedFromTheTimeOfTheChange() {
        val id = add("First")
        viewModel.home.launchIn(scope)
        assertEquals(Duration.ofDays(1), waitFor { it.current != null }.current!!.stats.currentStreak)

        // Later than the last count, without a minute tick in between.
        now += Duration.ofSeconds(30)
        runBlocking { repository.addRelapse(id, now) }

        val stats = waitFor { it.current?.stats?.relapses7Days?.last == 1 }.current!!.stats
        assertEquals(Duration.ZERO, stats.currentStreak)
    }

    @Test
    fun theStateFollowsTheRecordsWhileTheScreenIsAway() {
        val id = add("First")
        val screen = viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        screen.cancel()
        // Longer than a short stop timeout would keep the records watched.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
        runBlocking { repository.addRelapse(id, now) }

        waitFor { it.current?.stats?.relapses7Days?.last == 1 }
    }

    private fun relapses(id: Long) = runBlocking { repository.relapses(id).first() }

    private fun await(done: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        throw AssertionError("Timed out")
    }

    @Test
    fun theRepeatedTapIsNumberedInBothLanguages() {
        fun texts(language: String): List<String> {
            val configuration = Configuration(context.resources.configuration)
            configuration.setLocale(Locale.forLanguageTag(language))
            val pattern = context.createConfigurationContext(configuration).getString(R.string.relapse_repeat_today)
            return listOf(2, 3, 4, 11, 12, 13, 21, 22, 23).map { repeatTapText(pattern, it, language) }
        }

        assertEquals(
            listOf("2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd").map { "$it time today" },
            texts("en"),
        )
        assertEquals(
            listOf(2, 3, 4, 11, 12, 13, 21, 22, 23).map { "Уже $it-й раз сьогодні" },
            texts("uk"),
        )
        // A language without texts of its own shows the English one.
        assertEquals("2nd time today", texts("de").first())
    }

    @Test
    fun aDoubleTapOnTheConfirmationSavesOneRelapse() {
        val id = add("First")
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        viewModel.askRelapse()
        viewModel.confirmRelapse()
        // Another second, so that the unique index of the table is not what stops it.
        now += Duration.ofSeconds(1)
        viewModel.confirmRelapse()
        await { viewModel.recorded != null }
        shadowOf(Looper.getMainLooper()).idle()

        val relapse = relapses(id).single()
        assertEquals(RecordedRelapse(id, relapse.id), viewModel.recorded)
        assertEquals(now - Duration.ofSeconds(1), relapse.at)
        waitFor { it.current?.stats?.currentStreak == Duration.ofSeconds(1) }
    }

    @Test
    fun aCancelledConfirmationSavesNothing() {
        val id = add("First")
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        viewModel.askRelapse()
        viewModel.cancelRelapse()
        viewModel.confirmRelapse()
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(viewModel.asking)
        assertEquals(emptyList<Relapse>(), relapses(id))
    }

    @Test
    fun aRelapseNotAfterThePeriodStartIsExplained() {
        val id = add("First")
        now = start
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        viewModel.askRelapse()
        viewModel.confirmRelapse()
        await { viewModel.error != null }

        assertEquals(RelapseTimeError.NotAfterStart(start), viewModel.error)
        assertEquals(emptyList<Relapse>(), relapses(id))
    }

    @Test
    fun theCounterMovesOnAtTheNextMinuteWithoutATouch() {
        add("First")
        now = start + Duration.ofSeconds(20)
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        now = start + Duration.ofSeconds(60)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(40))

        waitFor { it.current?.stats?.currentStreak == Duration.ofMinutes(1) }
    }

    private fun urge(id: Long) = runBlocking { repository.urge(id).first() }

    private fun startUrge(): OpenUrge {
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }
        viewModel.startUrge()
        await { viewModel.openUrge != null }
        return viewModel.openUrge!!
    }

    @Test
    fun aTapSavesOneUrgeWithTheCurrentTime() {
        val id = add("First")
        val open = startUrge()

        viewModel.startUrge()
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(Urge(open.urgeId, id, now, triggerIds = emptySet(), outcome = null), urge(open.urgeId))
        assertNull(urge(open.urgeId + 1))
    }

    @Test
    fun aDiscardedUrgeCanBeBroughtBackWithItsTimeAndTriggers() {
        val id = add("First")
        val open = startUrge()
        viewModel.urgeOpened()
        val chosen = runBlocking { repository.triggers(id).first().take(2).map { it.id } }
        runBlocking { chosen.forEach { repository.toggleUrgeTrigger(open.urgeId, it) } }
        val saved = urge(open.urgeId)
        assertEquals(chosen.toSet(), saved?.triggerIds)

        viewModel.discardUrge(open.urgeId)
        await { viewModel.discarded != null }
        assertNull(urge(open.urgeId))

        now += Duration.ofSeconds(3)
        viewModel.restoreUrge()
        await { viewModel.openUrge != null }

        assertEquals(open, viewModel.openUrge)
        assertEquals(saved, urge(open.urgeId))
        assertNull(viewModel.discarded)
    }

    @Test
    fun theUndoEndsAfterFiveSeconds() {
        add("First")
        val open = startUrge()
        viewModel.discardUrge(open.urgeId)
        await { viewModel.discarded != null }

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))

        assertNull(viewModel.discarded)
        assertNull(urge(open.urgeId))
    }

    @Test
    fun aTapOpensTheSameUrgeForTwelveHours() {
        add("First")
        val first = startUrge()
        viewModel.urgeOpened()

        now += Duration.ofHours(12) - Duration.ofSeconds(1)
        viewModel.refresh()
        viewModel.startUrge()
        await { viewModel.openUrge != null }
        assertEquals(first, viewModel.openUrge)
        assertNull(urge(first.urgeId + 1))
        viewModel.urgeOpened()

        now += Duration.ofSeconds(1)
        viewModel.refresh()
        viewModel.startUrge()
        await { viewModel.openUrge != null }
        assertEquals(now, urge(viewModel.openUrge!!.urgeId)?.at)
        assertEquals(first.urgeId + 1, viewModel.openUrge!!.urgeId)
        assertNull(urge(first.urgeId)?.outcome)
    }

    @Test
    fun aTapAfterTheAnswerSavesANewUrge() {
        add("First")
        val first = startUrge()
        viewModel.urgeOpened()
        val asked = waitFor { it.current?.urge != null }.current!!.urge!!

        viewModel.urgePassed(asked)
        waitFor { it.current?.urge == null }
        assertEquals(UrgeOutcome.RESISTED, urge(first.urgeId)?.outcome)
        viewModel.refresh()
        viewModel.startUrge()
        await { viewModel.openUrge != null }

        assertEquals(first.urgeId + 1, viewModel.openUrge!!.urgeId)
    }

    @Test
    fun aTapAfterARelapseSavesANewUrge() {
        val id = add("First")
        val first = startUrge()
        viewModel.urgeOpened()

        now += Duration.ofMinutes(1)
        runBlocking { repository.addRelapse(id, now) }
        viewModel.refresh()
        viewModel.startUrge()
        await { viewModel.openUrge != null }

        assertEquals(first.urgeId + 1, viewModel.openUrge!!.urgeId)
    }

    @Test
    fun theShortcutStartsAnUrgeOfTheAddictionChosenLast() {
        add("First")
        val second = add("Second")
        runBlocking { settings.setLastAddictionId(second) }

        // Nothing collects the home state, as when another screen covers it.
        val open = runBlocking { viewModel.startUrgeFromShortcut() }!!

        assertEquals(Urge(open.urgeId, second, now, triggerIds = emptySet(), outcome = null), urge(open.urgeId))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun theShortcutAndTheButtonAtOnceSaveOneUrge() {
        add("First")
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }

        viewModel.startUrge()
        // Not runBlocking: the button needs the main thread to finish.
        val fromShortcut = List(5) { scope.async { viewModel.startUrgeFromShortcut() } }
        await { viewModel.openUrge != null && fromShortcut.all { it.isCompleted } }

        assertEquals(setOf(viewModel.openUrge), fromShortcut.map { it.getCompleted() }.toSet())
        assertNull(urge(viewModel.openUrge!!.urgeId + 1))
    }

    @Test
    fun theShortcutDoesNothingWithoutAddictions() {
        assertNull(runBlocking { viewModel.startUrgeFromShortcut() })
    }

    /** An urge saved a day after the start, with the screen [passed] later. */
    private fun urgeAgo(passed: Duration): Pair<Long, Urge> {
        val id = add("First")
        val at = now
        val saved = runBlocking { urge(repository.addUrge(id, at))!! }
        now += passed
        viewModel.home.launchIn(scope)
        waitFor { it.current != null }
        return id to saved
    }

    @Test
    fun theOpenUrgeIsAskedAboutForTwelveHours() {
        val (_, saved) = urgeAgo(Duration.ofHours(12) - Duration.ofSeconds(1))
        assertEquals(saved, viewModel.home.value!!.current!!.urge)

        now += Duration.ofSeconds(1)
        viewModel.refresh()

        waitFor { it.current?.urge == null }
    }

    @Test
    fun aRelapseFromTheQuestionTakesTheTriggersAndAnswersTheUrge() {
        val (id, saved) = urgeAgo(Duration.ofHours(5))
        val chosen = runBlocking { repository.triggers(id).first().take(2).map { it.id }.toSet() }
        runBlocking { chosen.forEach { repository.toggleUrgeTrigger(saved.id, it) } }
        val asked = waitFor { it.current?.urge?.triggerIds == chosen }.current!!.urge

        viewModel.askRelapse(asked)
        viewModel.confirmRelapse()
        viewModel.confirmRelapse()
        await { viewModel.recorded != null }

        val relapse = relapses(id).single()
        assertEquals(now, relapse.at)
        assertEquals(RecordedRelapse(id, relapse.id), viewModel.recorded)
        assertEquals(chosen, runBlocking { repository.relapseTriggers(relapse.id).first() })
        assertEquals(UrgeOutcome.RELAPSED, urge(saved.id)?.outcome)
        waitFor { it.current?.urge == null }
    }

    @Test
    fun theLeavingRowOfAnotherAddictionDoesNothing() {
        val second = add("Second")
        val (first, saved) = urgeAgo(Duration.ofHours(1))
        viewModel.select(first)
        waitFor { it.current?.urge == saved }
        viewModel.select(second)
        waitFor { it.current?.addiction?.id == second }

        viewModel.askRelapse(saved)
        assertNull(viewModel.asking)
        viewModel.urgePassed(saved)
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(urge(saved.id)?.outcome)
        assertEquals(emptyList<Relapse>(), relapses(first) + relapses(second))
    }

    @Test
    fun aPlainRelapseAnswersTheOpenUrgeWithoutItsTriggers() {
        val (id, saved) = urgeAgo(Duration.ofHours(5))
        val trigger = runBlocking { repository.triggers(id).first().first().id }
        runBlocking { repository.toggleUrgeTrigger(saved.id, trigger) }

        // A cancelled question about the urge leaves nothing behind.
        viewModel.askRelapse(saved)
        viewModel.cancelRelapse()
        viewModel.askRelapse()
        viewModel.confirmRelapse()
        await { viewModel.recorded != null }

        assertEquals(UrgeOutcome.RELAPSED, urge(saved.id)?.outcome)
        val relapse = relapses(id).single()
        assertEquals(emptySet<Long>(), runBlocking { repository.relapseTriggers(relapse.id).first() })
    }
}
