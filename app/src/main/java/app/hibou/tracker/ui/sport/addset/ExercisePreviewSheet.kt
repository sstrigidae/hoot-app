package app.hibou.tracker.ui.sport.addset

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import app.hibou.tracker.App
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.zonesByLevel
import app.hibou.tracker.ui.common.NameWithSubtitle
import app.hibou.tracker.ui.common.SoftSheetMotion
import app.hibou.tracker.ui.common.pullsFromTop
import app.hibou.tracker.ui.sport.BodyFigures
import app.hibou.tracker.ui.sport.figure.CloseUps
import app.hibou.tracker.ui.sport.figure.ExerciseFigure
import app.hibou.tracker.ui.sport.figure.Figures
import app.hibou.tracker.ui.sport.figure.GripAndStance
import app.hibou.tracker.ui.sport.figure.MuscleCloseUp
import app.hibou.tracker.ui.sport.figure.animationsOn
import app.hibou.tracker.ui.sport.figure.figurePalette
import app.hibou.tracker.ui.sport.names
import app.hibou.tracker.ui.theme.LocalExtraColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@get:StringRes
private val Involvement.label: Int
    get() = when (this) {
        Involvement.PRIMARY -> R.string.level_primary
        Involvement.SECONDARY -> R.string.level_secondary
        Involvement.MINOR -> R.string.level_minor
    }

/** The colour of a level of involvement; it does not depend on the sets done. */
internal fun levelColor(level: Involvement, low: Color, high: Color) = when (level) {
    Involvement.PRIMARY -> high
    Involvement.SECONDARY -> lerp(low, high, 0.5f)
    Involvement.MINOR -> low
}

private val FIGURE_HEIGHT = 400.dp

private val PEEK_HEIGHT = 56.dp

private val CORNER = 32.dp

/** A 1 dp line along the rounded top edge: the colour of the panel hardly differs from that of the screen. */
private fun Modifier.topEdge(color: Color) = drawWithContent {
    drawContent()
    val line = 1.dp.toPx()
    val radius = CORNER.toPx()
    // The upper half of a rounded rectangle as high as both corners.
    clipRect(bottom = radius) {
        drawRoundRect(
            color,
            Offset(line / 2, line / 2),
            Size(size.width - line, 2 * radius),
            CornerRadius(radius - line / 2),
            Stroke(line),
        )
    }
}

/**
 * The screen [content] with the panel under it that shows how the exercise is done and which muscles it
 * works. The panel waits as a strip at the bottom; a drag up or a tap opens it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePreviewSheet(
    exercise: Exercise,
    language: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val container = LocalExtraColors.current.sheet
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var headerHeight by remember { mutableIntStateOf(0) }

    Column(modifier) {
        SoftSheetMotion { inside ->
            val sheet = rememberStandardBottomSheetState(SheetValue.PartiallyExpanded)
            val open = sheet.targetValue == SheetValue.Expanded
            val toggle: () -> Unit = {
                scope.launch { if (open) sheet.partialExpand() else sheet.expand() }
            }
            BackHandler(enabled = open) { toggle() }
            LaunchedEffect(open) { if (open) focusManager.clearFocus() }

            BottomSheetScaffold(
                sheetContent = {
                    inside {
                        PanelHeader(open, toggle, Modifier.onSizeChanged { headerHeight = it.height })
                        Column(Modifier.weight(1f, fill = false).pullsFromTop(scroll).verticalScroll(scroll)) {
                            PreviewContent(exercise, language, open && sheet.currentValue == SheetValue.Expanded)
                        }
                    }
                },
                // Cut off at its lower edge, so the closed panel does not show through under the system bar.
                modifier = Modifier.weight(1f).clipToBounds(),
                scaffoldState = rememberBottomSheetScaffoldState(sheet),
                // Taller than usual when a large font needs it.
                sheetPeekHeight = with(LocalDensity.current) { max(PEEK_HEIGHT, headerHeight.toDp()) },
                sheetShape = RoundedCornerShape(topStart = CORNER, topEnd = CORNER),
                sheetContainerColor = container,
                sheetDragHandle = null,
                containerColor = colors.background,
            ) { padding ->
                inside { Box(Modifier.padding(padding)) { content() } }
            }
        }
        // The panel goes on under the system bar.
        Spacer(Modifier.fillMaxWidth().background(container).windowInsetsBottomHeight(WindowInsets.safeDrawing))
    }
}

/** The handle and the title: all that is seen of the closed panel. */
@Composable
private fun PanelHeader(open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .topEdge(LocalExtraColors.current.line)
            .clickable(onClick = onToggle)
            .semantics {
                if (open) {
                    collapse { onToggle(); true }
                } else {
                    expand { onToggle(); true }
                }
            }
            .heightIn(min = PEEK_HEIGHT)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(32.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.exercise_panel),
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            // Points where the panel will go.
            Icon(painterResource(R.drawable.ic_expand), null, Modifier.rotate(if (open) 0f else 180f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewContent(exercise: Exercise, language: String, open: Boolean) {
    val colors = LocalExtraColors.current
    val container = (LocalContext.current.applicationContext as App).container
    val read by produceState<Pair<Figures, CloseUps>?>(null) {
        value = withContext(Dispatchers.IO) { container.figures to container.closeUps }
    }
    val animations = animationsOn()
    var playing by rememberSaveable(exercise.id) { mutableStateOf(animations) }
    // Holds the height until the figures are read, so an open panel stays open after a rotation.
    val (figures, closeUps) = read ?: return Spacer(Modifier.height(FIGURE_HEIGHT))
    val figure = figures.exercises[exercise.id] // custom exercises have none
    val palette = figurePalette(colors.sheet)
    val color = { level: Involvement ->
        // The list under the figure uses the figure's own colours.
        if (figure == null) levelColor(level, colors.heatLow, colors.heatHigh) else Color(palette.level(level))
    }

    Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp)) {
        // With a large font the button goes under the name, so the name keeps the whole width.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.widthIn(min = 210.dp).weight(1f)) {
                NameWithSubtitle(
                    AnnotatedString(exercise.name(language)),
                    exercise.englishSubtitle(language)?.let(::AnnotatedString),
                    nameModifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                exercise.level?.let { level ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(
                                if (exercise.difficulty == null) R.string.technique else R.string.difficulty,
                                stringResource(level.difficultyName),
                            ),
                            Modifier.weight(1f, fill = false),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 16.sp,
                        )
                        exercise.difficulty?.let { DifficultyBars(it) }
                    }
                }
            }
            if (figure != null) {
                FilledTonalButton(onClick = { playing = !playing }) {
                    Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play), null)
                    Text(
                        stringResource(if (playing) R.string.pause_animation else R.string.play_animation),
                        Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        val place = Modifier.fillMaxWidth().height(FIGURE_HEIGHT).padding(vertical = 16.dp)
        if (figure != null) {
            ExerciseFigure(
                figures,
                figure,
                exercise.zones,
                palette,
                stringResource(R.string.figure_description, exercise.name(language)),
                language,
                // Moves only in the open panel.
                playing && open,
                place,
            )
        } else {
            BodyFigures(place) { zone -> exercise.zones[zone]?.let(color) ?: colors.zoneIdle }
        }
        exercise.zonesByLevel().forEach { (level, zones) ->
            Row(
                modifier = Modifier.padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(14.dp).background(color(level), CircleShape))
                Text(
                    stringResource(level.label),
                    Modifier.widthIn(min = 104.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 16.sp,
                )
                Text(names(zones), Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (figure != null) {
            val drawings = closeUps.exercises[exercise.id]
            listOfNotNull(drawings?.hands, drawings?.feet).forEach {
                GripAndStance(closeUps, it, language, Modifier.padding(top = 16.dp))
            }
            MuscleCloseUp(figures.anatomy, figure.detail, language, Modifier.padding(top = 16.dp))
        }
    }
}
