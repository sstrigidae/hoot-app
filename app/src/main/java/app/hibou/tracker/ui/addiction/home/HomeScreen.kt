package app.hibou.tracker.ui.addiction.home

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Stats
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.ui.addiction.relapse.RelapseQuestion
import app.hibou.tracker.ui.addiction.relapse.RelapseRefused
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.UndoSnackbar
import app.hibou.tracker.ui.common.isSameMinute
import app.hibou.tracker.ui.common.timeText
import app.hibou.tracker.ui.settings.DataErrorDialog
import app.hibou.tracker.ui.settings.DataSnackbar
import app.hibou.tracker.ui.settings.DataViewModel
import app.hibou.tracker.ui.settings.rememberAddictionImport
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.time.Duration
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    /** Height of the floating bar that covers the bottom of the screen. */
    bottomBar: Dp,
    onAdd: () -> Unit,
    onRelapse: (addictionId: Long, relapseId: Long) -> Unit,
    onUrge: (addictionId: Long, urgeId: Long) -> Unit,
    onHistory: (addictionId: Long) -> Unit,
    actions: @Composable () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    dataViewModel: DataViewModel = viewModel(factory = DataViewModel.Factory),
) {
    val home by viewModel.home.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val current = home?.current
    val importCsv = rememberAddictionImport(dataViewModel)
    LaunchedEffect(viewModel.recorded) {
        viewModel.recorded?.let {
            onRelapse(it.addictionId, it.relapseId)
            viewModel.recordedShown()
        }
    }

    LaunchedEffect(viewModel.openUrge) {
        viewModel.openUrge?.let {
            onUrge(it.addictionId, it.urgeId)
            viewModel.urgeOpened()
        }
    }
    // Every way off the screen ends the undo; a rotation does not.
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.forgetUrge()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        TopAppBar(
            title = {
                if (current == null) {
                    // TopAppBar insets a title by 16 dp; the text edge is 20 dp.
                    Text(stringResource(R.string.tab_addiction), Modifier.padding(start = 4.dp))
                } else {
                    AddictionMenu(home!!, viewModel::select, onAdd)
                }
            },
            actions = {
                if (current != null) {
                    IconButton(onClick = { onHistory(current.addiction.id) }) {
                        Icon(painterResource(R.drawable.ic_history), stringResource(R.string.history))
                    }
                }
                actions()
            },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top),
        )
        when {
            home == null -> Unit
            current == null -> NoAddictions(
                bottomBar,
                onAdd,
                onImport = importCsv.takeIf { dataViewModel.running == null },
            ) {
                DataSnackbar(dataViewModel)
            }
            else -> Counter(
                current.stats,
                current.urge,
                bottomBar,
                onRelapse = viewModel::askRelapse,
                onUrge = viewModel::startUrge,
                onRelapseAfterUrge = viewModel::askWhen,
            ) {
                if (viewModel.discarded != null) {
                    UndoSnackbar(R.string.urge_not_recorded, viewModel::restoreUrge)
                } else {
                    DataSnackbar(dataViewModel)
                }
            }
        }
    }

    if (viewModel.asking != null) RelapseQuestion(viewModel::confirmRelapse, viewModel::cancelRelapse)
    viewModel.askingWhen?.let { urge ->
        var picking by rememberSaveable { mutableStateOf(false) }
        if (picking) {
            MomentPicker(
                initial = urge.at,
                onPick = {
                    viewModel.recordRelapseOfUrge(if (isSameMinute(it, urge.at)) urge.at else it)
                },
                onDismiss = viewModel::cancelWhen,
            )
        } else {
            WhenQuestion(
                urge.at,
                onThen = { viewModel.recordRelapseOfUrge(urge.at) },
                onNow = { viewModel.recordRelapseOfUrge(null) },
                onOther = { picking = true },
                onDismiss = viewModel::cancelWhen,
            )
        }
    }
    viewModel.error?.let { RelapseRefused(it, viewModel::errorShown) }
    DataErrorDialog(dataViewModel)
}

@Composable
private fun WhenQuestion(
    urgeAt: Instant,
    onThen: () -> Unit,
    onNow: () -> Unit,
    onOther: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.relapse_when_question)) },
        text = {
            Column {
                val button = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                TextButton(onThen, button) {
                    Text(stringResource(R.string.relapse_then, timeText(LocalContext.current, urgeAt)))
                }
                TextButton(onNow, button) { Text(stringResource(R.string.now)) }
                TextButton(onOther, button) { Text(stringResource(R.string.other_time)) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AddictionMenu(home: Home, onSelect: (Long) -> Unit, onAdd: () -> Unit) {
    val selected = home.current?.addiction ?: return
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .clickable(role = Role.DropdownList) { open = true }
                .heightIn(min = 48.dp)
                .padding(start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                selected.name,
                Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(painterResource(R.drawable.ic_expand), contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            home.addictions.forEach { addiction ->
                val on = addiction.id == selected.id
                DropdownMenuItem(
                    text = { Text(addiction.name, fontWeight = if (on) FontWeight.SemiBold else null) },
                    onClick = {
                        open = false
                        onSelect(addiction.id)
                    },
                    modifier = Modifier.semantics { this.selected = on },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_addiction)) },
                onClick = {
                    open = false
                    onAdd()
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
            )
        }
    }
}

@Composable
private fun NoAddictions(
    bottomBar: Dp,
    onAdd: () -> Unit,
    /** Null while a file is being imported. */
    onImport: (() -> Unit)?,
    /** Shown just above the buttons. */
    message: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(bottom = bottomBar)) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                stringResource(R.string.no_addictions),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        message()
        TextButton(
            onClick = { onImport?.invoke() },
            enabled = onImport != null,
            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.import_csv), textAlign = TextAlign.Center)
        }
        Button(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 64.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Text(stringResource(R.string.add_addiction), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Counter(
    stats: Stats,
    /** The urge to ask about, if any. */
    urge: Urge?,
    bottomBar: Dp,
    onRelapse: () -> Unit,
    onUrge: () -> Unit,
    onRelapseAfterUrge: () -> Unit,
    /** Shown over the list, just above the buttons. */
    message: @Composable () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val noValue = "–"
    val average = stats.averagePeriod30Days

    @Composable
    fun days(duration: Duration?) =
        if (duration == null) noValue else stringResource(R.string.days_short, decimalDays(duration, locale))

    Column(Modifier.fillMaxSize().padding(bottom = bottomBar)) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                StreakCard(stats)
                StatRow(
                    stringResource(R.string.total_clean),
                    stringResource(R.string.days_short, stats.cleanDays.toString()),
                    first = true,
                )
                StatRow(
                    stringResource(R.string.relapses_7_days),
                    stats.relapses7Days.last.toString(),
                    before = stats.relapses7Days.before.toString(),
                )
                StatRow(
                    stringResource(R.string.relapses_30_days),
                    stats.relapses30Days.last.toString(),
                    before = stats.relapses30Days.before.toString(),
                )
                StatRow(
                    stringResource(R.string.average_period_30_days),
                    days(average.last),
                    before = average.before?.let { decimalDays(it, locale) } ?: noValue,
                    last = true,
                )
            }
            message()
        }
        if (urge != null) UrgeRow(urge.at, onRelapseAfterUrge)
        Row(
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onRelapse,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 64.dp),
                shape = RoundedCornerShape(32.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Text(stringResource(R.string.relapse), textAlign = TextAlign.Center)
            }
            Button(
                onClick = onUrge,
                modifier = Modifier.weight(1.6f).fillMaxHeight().heightIn(min = 64.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Text(
                    stringResource(R.string.urge),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun UrgeRow(at: Instant, onRelapse: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 12.dp, top = 8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.urge_at, timeText(LocalContext.current, at)),
            Modifier.weight(1f).widthIn(min = 128.dp).padding(end = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRelapse) { Text(stringResource(R.string.had_relapse)) }
    }
}

@Composable
private fun StreakCard(stats: Stats) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainer,
    ) {
        Box(Modifier.padding(16.dp)) {
            // The flask is as tall as the texts next to it.
            Box(Modifier.matchParentSize()) {
                Flask(flaskLevel(stats.currentStreak, stats.bestStreak))
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 76.dp).heightIn(min = 248.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    val unit = stringResource(R.string.days_unit)
                    BigNumber(
                        buildAnnotatedString {
                            append(stats.currentStreak.toDays().toString())
                            withStyle(SpanStyle(fontSize = 0.25.em, letterSpacing = 0.em)) { append(" $unit") }
                        },
                        96.sp,
                    )
                    BigNumber(
                        buildAnnotatedString { append(hoursMinutes(stats.currentStreak)) },
                        32.sp,
                        FontWeight.Normal,
                    )
                }
                Column(Modifier.padding(top = 8.dp).semantics(mergeDescendants = true) {}) {
                    Text(stringResource(R.string.best_streak), color = colors.onSurfaceVariant)
                    Text(
                        stringResource(R.string.days_short, stats.bestStreak.toDays().toString()),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }
}

/** One line that shrinks to fit the width. */
@Composable
private fun BigNumber(text: AnnotatedString, size: TextUnit, weight: FontWeight = FontWeight.SemiBold) {
    val style = MaterialTheme.typography.displayLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = weight,
        lineHeight = 1.1.em,
        letterSpacing = (-0.04).em,
    )
    Text(
        text,
        style = style,
        autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = size),
        softWrap = false,
        maxLines = 1,
    )
}

/** Decoration only: the streak and the best one are written next to it. */
@Composable
private fun Flask(level: Float) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .width(56.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(level).background(LocalExtraColors.current.progress, shape))
    }
}

/** A row of the list; [before] is the value for the same number of days earlier. */
@Composable
private fun StatRow(
    label: String,
    value: String,
    before: String? = null,
    first: Boolean = false,
    last: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val top = if (first) 24.dp else 8.dp
    val bottom = if (last) 24.dp else 8.dp
    Surface(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = colors.surfaceContainer,
    ) {
        FlowRow(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, Modifier.weight(1f).widthIn(min = 128.dp).padding(end = 8.dp))
            Text(value, style = MaterialTheme.typography.titleLarge)
            if (before != null) {
                Text(
                    stringResource(R.string.value_before, before),
                    Modifier.widthIn(min = 108.dp),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
