package app.hibou.tracker.ui.sport.exercise

import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.ChartRange
import app.hibou.tracker.domain.Slot
import app.hibou.tracker.domain.chartSlots
import app.hibou.tracker.domain.sport.DayBest
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.fields
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.TimeChart
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.rememberNumberWriter
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.sport.weightText
import app.hibou.tracker.ui.theme.LargeCardShape
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** The best of each day, and of each month the best of its days. A day without the exercise has no value. */
internal fun progressSlots(progress: List<DayBest>, range: ChartRange, today: LocalDate): List<Slot> =
    chartSlots(progress.associate { it.day to it.value.toDouble() }, range, today, empty = null) { it.max() }

/** A value of the progress chart with its unit. [kg] and [seconds] are the patterns of the two units. */
internal fun progressText(
    field: SetField,
    value: Double,
    decimals: Int,
    locale: Locale,
    kg: String,
    seconds: String,
    number: (Double, Int) -> String,
): String = when (field) {
    SetField.WEIGHT -> kg.format(locale, number(value, decimals))
    // The pattern of seconds takes whole ones only, and an average has a fraction.
    SetField.SECONDS -> seconds.format(locale, value.roundToInt())
    else -> number(value, decimals)
}

/** Progress and records of one exercise. */
@Composable
fun ExerciseScreen(
    onBack: () -> Unit,
    viewModel: ExerciseViewModel = viewModel(factory = ExerciseViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    // The day or month whose value is shown over the chart.
    var selected by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(
            data?.exercise?.name(locale.language).orEmpty(),
            onBack,
            subtitle = data?.exercise?.englishSubtitle(locale.language),
        )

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
                // A tap on anything that does not take it itself hides the value.
                .pointerInput(Unit) { detectTapGestures { selected = null } }
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        ) {
            ProgressCard(loaded, selected, { selected = it }, locale)
            Records(loaded, locale)
        }
    }
}

@Composable
private fun ProgressCard(data: ExerciseData, selected: LocalDate?, onSelect: (LocalDate?) -> Unit, locale: Locale) {
    val field = data.exercise.type.fields.first()
    val kg = stringResource(R.string.kg_value)
    val seconds = stringResource(R.string.seconds_value)
    val number = rememberNumberWriter(locale)
    Surface(
        modifier = Modifier.fillMaxWidth().shelf(LargeCardShape),
        shape = LargeCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        TimeChart(
            title = stringResource(field.label),
            series = data.exercise.id,
            slotsOf = { progressSlots(data.progress, it, data.today) },
            selected = selected,
            onSelect = onSelect,
            locale = locale,
            modifier = Modifier.padding(vertical = 16.dp),
            joined = true,
            write = { value, decimals -> progressText(field, value, decimals, locale, kg, seconds, number) },
            averageDecimals = if (field == SetField.SECONDS) 0 else 1,
        )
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
            val shape = groupShape(first = index == 0, last = index == records.lastIndex)
            Surface(
                modifier = Modifier.fillMaxWidth().shelf(shape, 2.dp).semantics(mergeDescendants = true) {},
                shape = shape,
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
