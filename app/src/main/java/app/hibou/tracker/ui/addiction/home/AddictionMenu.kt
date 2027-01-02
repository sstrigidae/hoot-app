package app.hibou.tracker.ui.addiction.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.ui.addiction.addictionName
import app.hibou.tracker.ui.addiction.addictionOwl
import app.hibou.tracker.ui.common.Haptic
import app.hibou.tracker.ui.common.OWL_HEIGHT
import app.hibou.tracker.ui.common.OwlPicture
import app.hibou.tracker.ui.common.dragSteps
import app.hibou.tracker.ui.common.perform
import app.hibou.tracker.ui.common.rubberBand
import app.hibou.tracker.ui.settings.DataViewModel
import app.hibou.tracker.ui.theme.LocalExtraColors

private val MenuShape = RoundedCornerShape(topStart = 28.dp, topEnd = 12.dp, bottomEnd = 28.dp, bottomStart = 28.dp)
private val RowShape = RoundedCornerShape(20.dp)

// How far the finger travels to the next addiction, and the most the name gives way at an end of the list.
private val NAME_STEP = 32.dp
private val NAME_STRETCH = 12.dp

/** The place next to [index] in a list of [size], null past an end: the list does not go round. */
internal fun neighbour(index: Int, size: Int, forward: Boolean): Int? =
    (index + if (forward) 1 else -1).takeIf { it in 0 until size }

/**
 * The name of the selected addiction (design A7.3). A tap opens the list of all of them under it,
 * dragging it up or down goes through them one by one.
 */
@Composable
internal fun AddictionMenu(
    addictions: List<Addiction>,
    selected: Addiction,
    dataViewModel: DataViewModel,
    onSelect: (Long) -> Unit,
    onExport: (addictionId: Long) -> Unit,
    onAdd: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    // Where the next name comes from: 1 from below, -1 from above, 0 without sliding.
    var slide by remember { mutableIntStateOf(0) }
    var over by remember { mutableFloatStateOf(0f) }
    // Follows the finger past an end of the list, and springs back when it is lifted.
    val stretch by animateFloatAsState(
        rubberBand(over, with(LocalDensity.current) { NAME_STRETCH.toPx() }),
        if (over == 0f) spring(dampingRatio = 0.5f, stiffness = 440f) else snap(),
        label = "stretch",
    )
    val currentAddictions by rememberUpdatedState(addictions)
    val currentSelected by rememberUpdatedState(selected)
    // The last one dragged to, until the stored choice catches up with it.
    var shownId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(selected.id) {
        if (selected.id == shownId) shownId = null
    }
    val drag = Modifier.dragSteps(Orientation.Vertical, NAME_STEP, onOver = { over = it }) {
        // Held here, as the stored choice comes back later than the next step or even the next drag.
        var index = currentAddictions.indexOfFirst { it.id == (shownId ?: currentSelected.id) }
        return@dragSteps { down ->
            // Like a wheel under the finger: going up brings the next one from below.
            val next = neighbour(index, currentAddictions.size, forward = !down)
            if (next != null) {
                index = next
                slide = if (down) -1 else 1
                shownId = currentAddictions[next].id
                onSelect(currentAddictions[next].id)
            }
            view.perform(if (next != null) Haptic.STEP else Haptic.LIMIT)
            next != null
        }
    }
    Row(
        modifier = Modifier
            .then(drag)
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.DropdownList) { open = true }
            .heightIn(min = 48.dp)
            .padding(start = 8.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            selected,
            Modifier.weight(1f, fill = false).graphicsLayer { translationY = stretch },
            transitionSpec = {
                val from = slide
                if (from == 0) {
                    EnterTransition.None togetherWith ExitTransition.None using null
                } else {
                    slideInVertically(tween(150)) { it * from } + fadeIn(tween(150)) togetherWith
                        slideOutVertically(tween(150)) { -it * from } + fadeOut(tween(150)) using
                        SizeTransform(clip = false)
                }
            },
            contentAlignment = Alignment.CenterStart,
            label = "name",
            contentKey = { it.id },
        ) { addiction ->
            val isPreset = addiction.preset != null
            Text(
                addictionName(addiction),
                // The names of the presets are short enough to shrink to one line; a custom one may take two.
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = LocalTextStyle.current.fontSize)
                    .takeIf { isPreset },
                softWrap = !isPreset,
                maxLines = if (isPreset) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .size(width = 24.dp, height = 40.dp)
                .background(LocalExtraColors.current.surface2, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_updown), contentDescription = null, Modifier.size(20.dp))
        }
    }
    if (open) {
        val exportable by dataViewModel.exportable.collectAsStateWithLifecycle()
        MenuWindow(onDismiss = { open = false }) {
            addictions.forEach { addiction ->
                AddictionRow(
                    addiction,
                    selected = addiction.id == selected.id,
                    canExport = addiction.id in exportable && dataViewModel.running == null,
                    onSelect = {
                        open = false
                        slide = 0
                        shownId = null
                        onSelect(addiction.id)
                    },
                    onExport = {
                        // Closed, so that the message about the file is seen.
                        open = false
                        onExport(addiction.id)
                    },
                )
            }
            HorizontalDivider(
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                color = LocalExtraColors.current.line,
            )
            AddRow {
                open = false
                onAdd()
            }
        }
    }
}

/**
 * A window over the whole screen, which "Back" closes: the dimming, and on it the menu that grows from
 * under the name. A `DropdownMenu` has neither the dimming nor this motion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuWindow(onDismiss: () -> Unit, rows: @Composable () -> Unit) {
    // Read here, where they are those of the screen.
    val insets: PaddingValues = WindowInsets.safeDrawing.asPaddingValues()
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as DialogWindowProvider).window
        SideEffect {
            window.setDimAmount(0f)
            window.setWindowAnimations(0)
        }
        val shown = remember { Animatable(0f) }
        LaunchedEffect(Unit) { shown.animateTo(1f, tween(200)) }
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Color.Black, alpha = 0.32f * shown.value) }
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            )
            Surface(
                modifier = Modifier
                    .padding(insets)
                    .padding(start = 56.dp, top = TopAppBarDefaults.TopAppBarExpandedHeight, end = 4.dp, bottom = 8.dp)
                    .width(300.dp)
                    .graphicsLayer {
                        val scale = 0.6f + 0.4f * shown.value
                        scaleX = scale
                        scaleY = scale
                        alpha = shown.value
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
                shape = MenuShape,
                color = if (isSystemInDarkTheme()) {
                    LocalExtraColors.current.surface2
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                shadowElevation = 12.dp,
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    rows()
                }
            }
        }
    }
}

@Composable
private fun AddictionRow(
    addiction: Addiction,
    selected: Boolean,
    canExport: Boolean,
    onSelect: () -> Unit,
    onExport: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val name = addictionName(addiction)
    val ink = if (selected) colors.onSecondaryContainer else colors.onSurface
    Row(
        modifier = Modifier
            .clip(RowShape)
            .background(if (selected) colors.secondaryContainer else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .selectable(selected, role = Role.RadioButton, onClick = onSelect)
                .heightIn(min = 56.dp)
                .padding(start = 10.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(46.dp), contentAlignment = Alignment.Center) {
                OwlPicture(addictionOwl(addiction.preset, addiction.owlColor), Modifier.height(OWL_HEIGHT))
            }
            Text(
                name,
                Modifier.weight(1f),
                color = ink,
                fontWeight = if (selected) FontWeight.SemiBold else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(20.dp), tint = ink)
            }
        }
        IconButton(
            onClick = onExport,
            enabled = canExport,
            colors = IconButtonDefaults.iconButtonColors(contentColor = colors.onSurfaceVariant),
        ) {
            Icon(painterResource(R.drawable.ic_export), stringResource(R.string.export_addiction_csv_of, name))
        }
    }
}

@Composable
private fun AddRow(onClick: () -> Unit) {
    val link = LocalExtraColors.current.link
    Row(
        modifier = Modifier
            .clip(RowShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(46.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(20.dp), tint = link)
        }
        Text(
            stringResource(R.string.add_addiction),
            Modifier.weight(1f),
            color = link,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
