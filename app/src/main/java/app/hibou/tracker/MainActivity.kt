package app.hibou.tracker

import android.os.Bundle
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.navigation.compose.rememberNavController
import app.hibou.tracker.ui.AppNav
import app.hibou.tracker.ui.lock.LockScreen
import app.hibou.tracker.ui.lock.LockViewModel
import app.hibou.tracker.ui.lock.isDeviceSecure
import app.hibou.tracker.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    private val lock: LockViewModel by viewModels { LockViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dialogs and panels are separate windows that inherit this.
        window.addFlags(FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                // Outside the condition, so the screens and what is typed there outlive the lock.
                val navController = rememberNavController()
                val content = rememberSaveableStateHolder()
                when (lock.locked) {
                    null -> {}
                    true -> LockScreen(lock)
                    false -> content.SaveableStateProvider("content") { AppNav(navController) }
                }
            }
        }
    }

    override fun onStart() {
        lock.onStart(isDeviceSecure())
        super.onStart()
    }

    override fun onStop() {
        lock.onStop()
        super.onStop()
    }
}
