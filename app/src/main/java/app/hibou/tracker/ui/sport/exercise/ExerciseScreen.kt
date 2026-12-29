package app.hibou.tracker.ui.sport.exercise

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.fields
import app.hibou.tracker.ui.common.ChartPoint
import app.hibou.tracker.ui.common.LineChart
import app.hibou.tracker.ui.sport.weightText
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Progress and records of one exercise. */
@Composable
fun ExerciseScreen(
    onBack: () -> Unit,
    viewModel: ExerciseViewModel = viewModel(factory = ExerciseViewModel.Factory),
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
                data?.exercise?.name(locale.language).orEmpty(),
                Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        }

        val loaded = data ?: return@Column
        if (loaded.progress.isEmpty()) {
            Text(
                stringResource(R.string.progress_empty),
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            return@Column
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        ) {
            ProgressCard(loaded, locale)
            Records(loaded, locale)
        }
    }
}

@Composable
private fun ProgressCard(data: ExerciseData, locale: Locale) {
    val field = data.exercise.type.fields.first()
    val dates = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    val points = data.progress.map {
        ChartPoint(it.value.toFloat(), valueText(field, it.value, locale), dates.format(it.day))
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(
                stringResource(field.label),
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LineChart(points)
        }
    }
}

@Composable
private fun Records(data: ExerciseData, locale: Locale) {
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.records),
        Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
        color = colors.onSurfaceVariant,
    )
    val records = data.records.entries.toList()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        records.forEachIndexed { index, (field, value) ->
            val top = if (index == 0) 24.dp else 8.dp
            val bottom = if (index == records.lastIndex) 24.dp else 8.dp
            Surface(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                color = colors.surfaceContainer,
                contentColor = colors.onSurface,
            ) {
                FlowRow(
                    modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.Center,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(field.label))
                    Text(
                        valueText(field, value, locale),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun valueText(field: SetField, value: BigDecimal, locale: Locale): String = when (field) {
    SetField.WEIGHT -> stringResource(R.string.kg_value, weightText(value.toDouble(), locale))
    SetField.ADDED_WEIGHT -> stringResource(R.string.added_kg_value, weightText(value.toDouble(), locale))
    SetField.REPS -> value.toInt().toString()
    SetField.SECONDS -> stringResource(R.string.seconds_value, value.toInt())
}

@get:StringRes
private val SetField.label: Int
    get() = when (this) {
        SetField.WEIGHT -> R.string.type_weight
        SetField.ADDED_WEIGHT -> R.string.added_weight
        SetField.REPS -> R.string.reps
        SetField.SECONDS -> R.string.type_seconds
    }
