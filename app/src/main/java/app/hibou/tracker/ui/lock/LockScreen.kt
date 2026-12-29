package app.hibou.tracker.ui.lock

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.hibou.tracker.R
import app.hibou.tracker.ui.common.Owl
import app.hibou.tracker.ui.common.PrimaryButton

fun Context.isDeviceSecure() = getSystemService(KeyguardManager::class.java).isDeviceSecure

@Composable
fun LockScreen(viewModel: LockViewModel) {
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        if (!viewModel.prompting) context.askToUnlock(viewModel)
        onPauseOrDispose {}
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
            // Placed by an offset, so the button stays in the middle of the screen.
            Owl(Modifier.offset(y = (-80).dp))
            PrimaryButton(onClick = { context.askToUnlock(viewModel) }) {
                Text(stringResource(R.string.unlock))
            }
        }
    }
}

private fun Context.askToUnlock(viewModel: LockViewModel) {
    viewModel.onPrompt()
    BiometricPrompt.Builder(this)
        .setTitle(getString(R.string.unlock))
        .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        .build()
        .authenticate(
            CancellationSignal(),
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                    viewModel.onUnlocked()

                // Also called when the prompt is cancelled.
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) =
                    viewModel.onPromptFailed(isDeviceSecure())
            },
        )
}
