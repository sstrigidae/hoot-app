package app.hibou.tracker.ui.lock

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.Shortcut
import app.hibou.tracker.data.settings.SettingsStore
import kotlinx.coroutines.launch

private const val GRACE_MILLIS = 30_000L

internal fun locksAfter(awayMillis: Long) = awayMillis > GRACE_MILLIS

/** Outlives a rotation but not the process, so a new process always starts locked. */
class LockViewModel(
    settings: SettingsStore,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    /** Null until the setting is read; the content must not be shown then either. */
    var locked by mutableStateOf<Boolean?>(null)
        private set

    /** The system prompt is open. It survives a rotation, so a second one must not be opened. */
    var prompting = false
        private set

    /** What to open once the app is unlocked. It survives a rotation too. */
    var shortcut by mutableStateOf<Shortcut?>(null)

    private var stopped = false
    private var enabled = false
    private var lastOpen = 0L

    init {
        viewModelScope.launch {
            settings.lockEnabled.collect {
                enabled = it
                if (!it) {
                    locked = false
                } else if (locked == null) {
                    locked = true
                }
            }
        }
    }

    /** Without a screen lock on the phone nothing could unlock the app, so it opens. */
    fun onStart(deviceSecure: Boolean) {
        stopped = false
        if (!deviceSecure) {
            locked = false
        } else if (enabled && locksAfter(now() - lastOpen)) {
            locked = true
        }
    }

    fun onStop() {
        stopped = true
        lastOpen = now()
    }

    fun onPrompt() {
        prompting = true
    }

    fun onPromptFailed(deviceSecure: Boolean) {
        prompting = false
        // The app was left with the prompt open: a shortcut must not record an urge at a later unlock.
        if (stopped) shortcut = null
        if (!deviceSecure) locked = false
    }

    fun onUnlocked() {
        prompting = false
        locked = false
        // Some phones ask for the PIN on a separate screen; the time spent there must not lock the app again.
        lastOpen = now()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { LockViewModel((this[APPLICATION_KEY] as App).container.settings) }
        }
    }
}
