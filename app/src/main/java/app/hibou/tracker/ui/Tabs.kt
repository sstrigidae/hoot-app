package app.hibou.tracker.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.ui.addiction.home.HomeViewModel
import app.hibou.tracker.ui.common.PrimaryButton
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal enum class Tab(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    SPORT(R.string.tab_sport, R.drawable.ic_sport),
    ADDICTION(R.string.tab_addiction, R.drawable.ic_addiction),
}

/** The two tabs as pages that follow the finger, with one bottom bar that stays in place over them. */
@Composable
internal fun Tabs(
    pager: PagerState,
    /** False while another screen is opening over the tabs: "Back" is then not theirs. */
    isOnTop: Boolean,
    sport: @Composable (bottomBar: Dp) -> Unit,
    /** [resting] when its page stands still on the screen. */
    addiction: @Composable (bottomBar: Dp, resting: Boolean) -> Unit,
    onAddSet: () -> Unit,
    onAddAddiction: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var barHeight by rememberSaveable { mutableIntStateOf(0) }
    val show: suspend (Int) -> Unit = { page ->
        // Animating to the page the pager still rests on does nothing, so a slide that has not moved
        // away from it yet would go on. Scrolling there stops it.
        if (page == pager.currentPage && pager.currentPageOffsetFraction == 0f) {
            pager.scrollToPage(page)
        } else {
            pager.animateScrollToPage(page, animationSpec = spring(stiffness = SCREEN_STIFFNESS))
        }
    }

    // "Back" leads from the other tab to the first one; the back gesture drags the page with it.
    // Where the pager is heading counts, so "Back" during the slide does not leave the app.
    var backing by remember { mutableStateOf(false) }
    PredictiveBackHandler(enabled = isOnTop && (backing || pager.targetPage != 0)) { events ->
        val from = pager.targetPage
        backing = true
        try {
            events.collect { event ->
                val position = from * (1 - event.progress)
                val page = position.roundToInt()
                pager.scrollToPage(page, position - page)
            }
            // Outside this gesture, so a second "Back" or a tap during the slide is not undone.
            scope.launch { show(0) }
        } catch (cancelled: CancellationException) {
            scope.launch { show(from) }
            throw cancelled
        } finally {
            backing = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        val bottomBar = with(LocalDensity.current) { barHeight.toDp() }
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
            Box(Modifier.fillMaxSize()) {
                when (Tab.entries[page]) {
                    Tab.SPORT -> sport(bottomBar)
                    Tab.ADDICTION -> addiction(bottomBar, !pager.isScrollInProgress && pager.settledPage == page)
                }
            }
        }
        // Where the pages are heading, so a tap changes the bar at once and a drag halfway.
        val selected = Tab.entries[pager.targetPage]
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { barHeight = it.height }
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The tabs grow with the font only so far, or the button beside them loses its words.
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f)),
            ) {
                TabBar(
                    selected,
                    position = { pager.currentPage + pager.currentPageOffsetFraction },
                    onSelect = { tab -> scope.launch { show(tab.ordinal) } },
                )
            }
            ActionButton(selected, onAddSet, onAddAddiction, Modifier.weight(1f))
        }
    }
}

/**
 * The action of the shown tab, one button that changes its label. On the addiction tab: "Add
 * addiction" without one, "I feel an urge" with one; while loading it shows the latter and does nothing.
 */
@Composable
private fun ActionButton(
    tab: Tab,
    onAddSet: () -> Unit,
    onAddAddiction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The home screen's own model: its state decides what the button does.
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val home by viewModel.home.collectAsStateWithLifecycle()
    val label = stringResource(
        when {
            tab == Tab.SPORT -> R.string.add_set
            home != null && home?.current == null -> R.string.add_addiction
            else -> R.string.urge
        },
    )
    PrimaryButton(
        onClick = {
            val loaded = home
            when {
                tab == Tab.SPORT -> onAddSet()
                loaded == null -> {}
                loaded.current == null -> onAddAddiction()
                else -> viewModel.startUrge()
            }
        },
        modifier = modifier.height(64.dp),
        shadow = 6.dp,
    ) {
        AnimatedContent(
            targetState = label,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = {
                (fadeIn(tween(150, delayMillis = 60)) + scaleIn(tween(150, delayMillis = 60), initialScale = 0.92f))
                    .togetherWith(fadeOut(tween(90)))
                    .using(SizeTransform(clip = false))
            },
            contentAlignment = Alignment.Center,
            label = "action",
        ) { text ->
            // Blurred only while it changes.
            val blur by transition.animateFloat({ tween(150) }, label = "blur") {
                if (it == EnterExitState.Visible) 0f else 6f
            }
            Box(
                Modifier.fillMaxWidth().graphicsLayer {
                    val radius = blur.dp.toPx()
                    renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
                },
                contentAlignment = Alignment.Center,
            ) {
                ButtonLabel(text)
            }
        }
    }
}

/** The label in two lines, broken at the space nearest to its middle. */
internal fun inTwoLines(label: String): String {
    val space = label.indices.filter { label[it] == ' ' }.minByOrNull { abs(2 * it + 1 - label.length) }
        ?: return label
    return label.replaceRange(space, space + 1, "\n")
}

/** One line, or two when that does not fit; shrinks rather than cutting a word. */
@Composable
private fun ButtonLabel(label: String) {
    val style = LocalTextStyle.current.copy(lineHeight = 1.2.em, textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val fits = measurer.measure(label, style, softWrap = false).size.width <= constraints.maxWidth
        Text(
            if (fits) label else inTwoLines(label),
            style = style,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
            softWrap = false,
            maxLines = if (fits) 1 else 2,
        )
    }
}

/**
 * The left and right edges of the indicator for the pages at [position], with [tabs] as the measured
 * left and right edges of each tab. The edge in front runs ahead of the one behind, so the indicator
 * stretches on the way.
 */
internal fun indicatorEdges(position: Float, tabs: List<Pair<Float, Float>>): Pair<Float, Float> {
    val page = position.toInt().coerceIn(0, tabs.lastIndex)
    val from = tabs[page]
    val to = tabs.getOrElse(page + 1) { from }
    val part = position - page
    val ahead = 1 - (1 - part).pow(STRETCH)
    val behind = part.pow(STRETCH)
    // The next tab is to the left in a right-to-left layout.
    val rightward = to.first >= from.first
    return lerp(from.first, to.first, if (rightward) behind else ahead) to
        lerp(from.second, to.second, if (rightward) ahead else behind)
}

private const val STRETCH = 1.5f

/** The mark of the chosen tab, behind its icon. */
private val MARK_WIDTH = 52.dp
private val MARK_HEIGHT = 28.dp

@Composable
private fun TabBar(selected: Tab, position: () -> Float, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainer,
        shadowElevation = 6.dp,
    ) {
        var markTop by remember { mutableFloatStateOf(0f) }
        val indicator = colors.secondaryContainer
        /** The left and right edges of each tab. */
        val bounds = remember { mutableStateListOf(*Array(Tab.entries.size) { 0f to 0f }) }
        Row(
            modifier = Modifier
                .padding(4.dp)
                .height(IntrinsicSize.Min)
                .selectableGroup()
                // Read while drawing, so following the finger recomposes nothing.
                .drawBehind {
                    val at = position().coerceIn(0f, Tab.entries.lastIndex.toFloat())
                    val half = MARK_WIDTH.toPx() / 2
                    val marks = bounds.map { (left, right) -> (left + right) / 2 }.map { it - half to it + half }
                    val (left, right) = indicatorEdges(at, marks)
                    // A little flatter halfway between two tabs.
                    val part = at - at.toInt()
                    val height = MARK_HEIGHT.toPx()
                    val squash = height * 0.06f * 4 * part * (1 - part)
                    drawRoundRect(
                        indicator,
                        topLeft = Offset(left, markTop + squash / 2),
                        size = Size(right - left, height - squash),
                        cornerRadius = CornerRadius(14.dp.toPx()),
                    )
                },
        ) {
            Tab.entries.forEach { tab ->
                val isSelected = tab == selected
                val iconColor by animateColorAsState(
                    if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    label = "tab icon",
                )
                val textColor by animateColorAsState(
                    if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                    label = "tab text",
                )
                Column(
                    modifier = Modifier
                        .onPlaced {
                            val left = it.positionInParent().x
                            bounds[tab.ordinal] = left to left + it.size.width
                        }
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(28.dp))
                        .selectable(isSelected, role = Role.Tab) { onSelect(tab) }
                        .widthIn(min = 84.dp)
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.onPlaced { markTop = it.positionInParent().y }.size(MARK_WIDTH, MARK_HEIGHT),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(tab.icon), contentDescription = null, tint = iconColor)
                    }
                    val label = stringResource(tab.label)
                    val style = MaterialTheme.typography.labelMedium
                    Box(contentAlignment = Alignment.Center) {
                        // Holds the width of the bold label, so choosing a tab moves nothing.
                        Text(
                            label,
                            Modifier.alpha(0f).clearAndSetSemantics {},
                            style = style,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            label,
                            color = textColor,
                            style = style,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}
