package app.hibou.tracker.ui.addiction

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.ui.common.OWL_HEIGHT
import app.hibou.tracker.ui.common.OwlPicture

/** The colour of the owl of a custom addiction. A null [chosen] is the standard brown owl. */
@Composable
internal fun OwlColorRow(chosen: PaletteColor?, onChoose: (PaletteColor?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(46.dp)) {
                OwlPicture(addictionOwl(null, chosen), Modifier.height(OWL_HEIGHT))
            }
            Text(
                stringResource(R.string.owl_color),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
        }
        BoxWithConstraints {
            // The standard owl first. Two rows on a screen too narrow for all of them.
            val colors = listOf(null) + PaletteColor.entries
            val inRow = if (maxWidth < 48.dp * colors.size) 5 else colors.size
            FlowRow(Modifier.selectableGroup(), maxItemsInEachRow = inRow) {
                colors.forEach { color -> Swatch(color, color == chosen) { onChoose(color) } }
            }
        }
    }
}

@Composable
private fun Swatch(color: PaletteColor?, on: Boolean, onClick: () -> Unit) {
    val name = stringResource(colorName(color))
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(owlBody(null, color, isSystemInDarkTheme()).first, CircleShape)
                .then(if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Color.White)
        }
    }
}

private fun colorName(color: PaletteColor?) = when (color) {
    null -> R.string.color_standard
    PaletteColor.RED -> R.string.color_red
    PaletteColor.ORANGE -> R.string.color_orange
    PaletteColor.YELLOW -> R.string.color_yellow
    PaletteColor.GREEN -> R.string.color_green
    PaletteColor.TEAL -> R.string.color_teal
    PaletteColor.BLUE -> R.string.color_blue
    PaletteColor.PURPLE -> R.string.color_purple
    PaletteColor.PINK -> R.string.color_pink
}
