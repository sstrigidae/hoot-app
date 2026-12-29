package app.hibou.tracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import app.hibou.tracker.ui.AppNav
import app.hibou.tracker.ui.lock.LockScreen
import app.hibou.tracker.ui.lock.LockViewModel
import app.hibou.tracker.ui.lock.isDeviceSecure
import app.hibou.tracker.ui.theme.AppTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val lock: LockViewModel by viewModels { LockViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A recreated activity gets the same intent again.
        if (savedInstanceState == null) lock.shortcut = intent.shortcut()
        lifecycleScope.launch {
            (application as App).container.addictionRepository.addictions
                .map { it.isNotEmpty() }
                .distinctUntilChanged()
                .collect(::publishShortcuts)
        }
        setContent {
            AppTheme {
                // Outside the condition, so the screens and what is typed there outlive the lock.
                val navController = rememberNavController()
                val content = rememberSaveableStateHolder()
                when (lock.locked) {
                    null -> {}
                    true -> LockScreen(lock)
                    false -> content.SaveableStateProvider("content") {
                        AppNav(navController, lock.shortcut, onShortcutOpened = { lock.shortcut = null })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lock.shortcut = intent.shortcut()
    }

    override fun onStart() {
        lock.onStart(isDeviceSecure())
        super.onStart()
    }

    override fun onStop() {
        lock.onStop()
        // A shortcut left at the lock must not record an urge later. The PIN screen is not leaving.
        if (!isChangingConfigurations && !lock.prompting) lock.shortcut = null
        super.onStop()
    }
}
