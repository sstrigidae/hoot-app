package app.hibou.tracker.ui.sport.charts

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.ui.common.BarChart
import app.hibou.tracker.ui.common.ChartBar
import app.hibou.tracker.ui.sport.weightText
import app.hibou.tracker.ui.sport.zoneName
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Sets per week of one muscle zone, and the way to the progress of an exercise. */
@Composable
fun ChartsScreen(
    onBack: () -> Unit,
    onExerciseProgress: () -> Unit,
    viewModel: ChartsViewModel = viewModel(factory = ChartsViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.charts),
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        }

        val loaded = data ?: return@Column
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        ) {
            ZoneMenu(loaded.zone, locale, viewModel::selectZone)
            WeeksCard(loaded, locale)
            Surface(
                onClick = onExerciseProgress,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).semantics { role = Role.Button },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Box(
                    Modifier.heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(stringResource(R.string.progress_by_exercise))
                }
            }
        }
    }
}

@Composable
private fun ZoneMenu(selected: MuscleZone, locale: Locale, onSelect: (MuscleZone) -> Unit) {
    var open by remember { mutableStateOf(false) }

    @Composable
    fun title(zone: MuscleZone) = stringResource(zoneName(zone)).replaceFirstChar { it.titlecase(locale) }

    Box(Modifier.padding(bottom = 12.dp)) {
        Surface(
            onClick = { open = true },
            modifier = Modifier.semantics { role = Role.DropdownList },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier.heightIn(min = 48.dp).padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title(selected), Modifier.weight(1f, fill = false).padding(end = 8.dp))
                Icon(painterResource(R.drawable.ic_expand), contentDescription = null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MuscleZone.entries.forEach { zone ->
                DropdownMenuItem(
                    text = { Text(title(zone)) },
                    onClick = {
                        open = false
                        onSelect(zone)
                    },
                )
            }
        }
    }
}

@Composable
private fun WeeksCard(data: ChartsData, locale: Locale) {
    val dates = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(
                stringResource(R.string.sets_per_week),
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (data.weeks.isEmpty()) {
                Text(
                    stringResource(R.string.charts_empty),
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                val bars = data.weeks.map {
                    ChartBar(it.load.toFloat(), weightText(it.load, locale), dates.format(it.monday), it.isCurrent)
                }
                // Another zone has other weeks, so it starts at its newest end again.
                key(data.zone) { BarChart(bars) }
            }
        }
    }
}
