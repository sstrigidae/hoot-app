package app.hibou.tracker.ui.common

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.hibou.tracker.R

/** The app's owl; only decoration, so a screen reader skips it. */
@Composable
internal fun Owl(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.owl), contentDescription = null, modifier = modifier)
}
