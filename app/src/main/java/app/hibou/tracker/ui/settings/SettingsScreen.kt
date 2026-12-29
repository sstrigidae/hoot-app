package app.hibou.tracker.ui.settings

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.data.settings.WEEKLY_GOAL_RANGE
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.groupShape

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCustomExercises: () -> Unit,
    onAddictions: () -> Unit,
    onData: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val weeklyGoal by viewModel.weeklyGoal.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        BackBar(R.string.settings, onBack)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            // Older versions of Android have no language of a single app.
            val hasLanguage = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            if (hasLanguage) LanguageCard()
            weeklyGoal?.let {
                WeeklyGoalCard(it, groupShape(first = !hasLanguage, last = false), viewModel::changeWeeklyGoal)
            }
            val middle = groupShape(first = false, last = false)
            RowCard(R.string.custom_exercises, shape = middle, onClick = onCustomExercises)
            RowCard(R.string.addictions, shape = middle, onClick = onAddictions)
            RowCard(R.string.data, shape = groupShape(first = false, last = true), onClick = onData)
        }
    }
}

/** By tag; each is named in itself, whatever the language on the screen. */
private val LANGUAGES = listOf("uk" to "Українська", "en" to "English")

/** A full width row of a group that is one button. */
@Composable
internal fun RowCard(
    @StringRes title: Int,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {},
    shape: Shape = groupShape(first = true, last = true),
    onClick: () -> Unit,
) = RowCard(stringResource(title), enabled, trailing, shape, onClick)

@Composable
internal fun RowCard(
    title: String,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {},
    shape: Shape = groupShape(first = true, last = true),
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                Modifier.weight(1f),
                color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            )
            trailing()
        }
    }
}

/** Shows the language in use, also when it is the one of the system. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun LanguageCard() {
    val locales = LocalContext.current.getSystemService(LocaleManager::class.java)
    val current = if (LocalConfiguration.current.locales[0].language == "uk") "uk" else "en"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = groupShape(first = true, last = false),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.language))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                LANGUAGES.forEachIndexed { index, (tag, name) ->
                    SegmentedButton(
                        selected = tag == current,
                        // The system keeps the choice and recreates the activity.
                        onClick = { locales.applicationLocales = LocaleList.forLanguageTags(tag) },
                        shape = SegmentedButtonDefaults.itemShape(index, LANGUAGES.size),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            name,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 10.sp,
                                maxFontSize = LocalTextStyle.current.fontSize,
                            ),
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyGoalCard(days: Int, shape: Shape, onChange: (Int) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.weekly_goal))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepButton("−", R.string.fewer_days, days > WEEKLY_GOAL_RANGE.first) { onChange(-1) }
                Text(
                    days.toString(),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.headlineLarge,
                )
                StepButton("+", R.string.more_days, days < WEEKLY_GOAL_RANGE.last) { onChange(1) }
            }
        }
    }
}

@Composable
private fun StepButton(label: String, @StringRes description: Int, enabled: Boolean, onClick: () -> Unit) {
    val text = stringResource(description)
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(56.dp).semantics { contentDescription = text },
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
    }
}
