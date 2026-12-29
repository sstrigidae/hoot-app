package app.hibou.tracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import app.hibou.tracker.ui.AppNav
import app.hibou.tracker.ui.theme.AppTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Outlives a rotation but not the process, so an old shortcut is never opened later. */
class PendingShortcut : ViewModel() {
    var shortcut by mutableStateOf<Shortcut?>(null)
}

class MainActivity : ComponentActivity() {
    private val pending: PendingShortcut by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A recreated activity gets the same intent again.
        if (savedInstanceState == null) pending.shortcut = intent.shortcut()
        lifecycleScope.launch {
            (application as App).container.addictionRepository.addictions
                .map { it.isNotEmpty() }
                .distinctUntilChanged()
                .collect(::publishShortcuts)
        }
        setContent {
            AppTheme {
                AppNav(
                    rememberNavController(),
                    pending.shortcut,
                    onShortcutOpened = { pending.shortcut = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pending.shortcut = intent.shortcut()
    }

    override fun onStop() {
        // A shortcut that did not open before the app was left must not record an urge later.
        if (!isChangingConfigurations) pending.shortcut = null
        super.onStop()
    }
}
