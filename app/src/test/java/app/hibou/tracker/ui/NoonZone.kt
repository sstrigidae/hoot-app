package app.hibou.tracker.ui

import java.time.Instant
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Makes it about noon in the default zone, so a test that uses the real time stays away from 4:00 and DST. */
class NoonZone : TestWatcher() {
    private val before = TimeZone.getDefault()

    override fun starting(description: Description) {
        val hour = Instant.now().atZone(ZoneOffset.UTC).hour
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(12 - hour)))
    }

    override fun finished(description: Description) = TimeZone.setDefault(before)
}
