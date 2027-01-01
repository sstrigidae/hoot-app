package app.hibou.tracker.ui.sport.addset

import android.icu.text.Collator
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Category
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.alphabetical
import app.hibou.tracker.domain.sport.categories
import app.hibou.tracker.domain.sport.mainZones
import app.hibou.tracker.domain.sport.search
import app.hibou.tracker.domain.sport.searchWords
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.sport.MuscleMark
import app.hibou.tracker.ui.sport.setValue
import kotlin.math.min

@Composable
fun ExercisePickerScreen(
    onBack: () -> Unit,
    onSelect: (exerciseId: String) -> Unit,
    onCreate: (name: String) -> Unit,
    viewModel: ExercisePickerViewModel = viewModel(factory = ExercisePickerViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    // Each view has its own position, so the start view comes back where it was left.
    val startState = rememberLazyListState()
    val categoryState = rememberLazyListState()
    val searchState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val searching = searchWords(query).isNotEmpty()
    var previewId by rememberSaveable { mutableStateOf<String?>(null) }
    val preview: (Exercise) -> Unit = {
        focusManager.clearFocus()
        previewId = it.id
    }

    // Read from the configuration, so names follow a system language change.
    val locale = LocalConfiguration.current.locales[0]
    val language = locale.language

    val stepBack = {
        when {
            query.isNotEmpty() -> query = ""
            category != null -> category = null
            else -> onBack()
        }
    }
    BackHandler(enabled = query.isNotEmpty() || category != null) { stepBack() }
    val create = { name: String ->
        focusManager.clearFocus()
        onCreate(name)
    }

    val title = stringResource(R.string.search_exercise)
    Column(Modifier.fillMaxSize().safeDrawingPadding().semantics { paneTitle = title }) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = stepBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            TextField(
                value = query,
                onValueChange = {
                    query = it
                    searchState.requestScrollToItem(0)
                },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.search_exercise)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                trailingIcon = if (query.isEmpty()) {
                    null
                } else {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            IconButton(onClick = { create("") }) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.new_exercise))
            }
        }

        if (!searching) {
            CategoryRow(category) {
                focusManager.clearFocus()
                category = if (it == category) null else it
                categoryState.requestScrollToItem(0)
            }
        }

        val loaded = data ?: return@Column
        val catalog = remember(loaded.exercises, locale) {
            alphabetical(loaded.exercises, language, Collator.getInstance(locale))
        }

        val secondsPattern = stringResource(R.string.seconds_value)
        val value: (Exercise) -> String? = { exercise ->
            loaded.lastSets[exercise.id]?.let { setValue(exercise.type, it, locale, secondsPattern) }
        }
        val muscleRow: @Composable (Exercise, RoundedCornerShape) -> Unit = { exercise, shape ->
            ExerciseRow(
                name = AnnotatedString(exercise.name(language)),
                value = value(exercise),
                shape = shape,
                onClick = { onSelect(exercise.id) },
                onLongClick = { preview(exercise) },
                otherName = exercise.englishSubtitle(language)?.let(::AnnotatedString),
                difficulty = exercise.difficulty,
            ) {
                ExerciseMuscleMark(exercise)
            }
        }
        val selected = category

        when {
            searching -> {
                val found = remember(catalog, query, language, loaded.lastSets) {
                    search(catalog, query, language, loaded.lastSets.keys)
                }
                // An exercise done for the first time moves up, above where the list was left.
                var doneCount by rememberSaveable { mutableIntStateOf(loaded.lastSets.size) }
                if (doneCount != loaded.lastSets.size) {
                    doneCount = loaded.lastSets.size
                    searchState.requestScrollToItem(0)
                }
                if (found.isEmpty()) Message(R.string.nothing_found)
                ExerciseList(searchState) {
                    group("found", null, found, { it.exercise.id }) { result, shape ->
                        val exercise = result.exercise
                        val shown = exercise.name(language)
                        ExerciseRow(
                            name = if (result.otherName == null) underlined(shown, result.ranges) else AnnotatedString(shown),
                            value = value(exercise),
                            shape = shape,
                            onClick = { onSelect(exercise.id) },
                            onLongClick = { preview(exercise) },
                            difficulty = exercise.difficulty,
                            // In Ukrainian the English name is already there; a match only underlines it.
                            otherName = result.otherName?.let { underlined(it, result.ranges) }
                                ?: exercise.englishSubtitle(language)?.let(::AnnotatedString),
                        ) {
                            ExerciseMuscleMark(exercise)
                        }
                    }
                    item("create") {
                        val name = query.trim()
                        AppTextButton(
                            onClick = { create(name) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp),
                        ) {
                            Text(stringResource(R.string.create_named, name), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            selected != null -> {
                val byType = remember(catalog, selected) {
                    catalog.filter { selected in it.categories() }.groupBy { it.type }
                }
                val titles = ExerciseType.entries.associateWith { stringResource(it.label) }
                ExerciseList(categoryState) {
                    ExerciseType.entries.forEach { type ->
                        group(type.name, titles.getValue(type), byType[type].orEmpty(), Exercise::id) { exercise, shape ->
                            ExerciseRow(
                                name = AnnotatedString(exercise.name(language)),
                                value = value(exercise),
                                shape = shape,
                                onClick = { onSelect(exercise.id) },
                                onLongClick = { preview(exercise) },
                                otherName = exercise.englishSubtitle(language)?.let(::AnnotatedString),
                                difficulty = exercise.difficulty,
                            ) {
                                TypeMark(exercise)
                            }
                        }
                    }
                }
            }
            loaded.groups.recent.isEmpty() -> Message(R.string.picker_hint)
            else -> {
                val recentTitle = stringResource(R.string.recent)
                val frequentTitle = stringResource(R.string.frequent)
                ExerciseList(startState) {
                    group("recent", recentTitle, loaded.groups.recent, Exercise::id, muscleRow)
                    group("frequent", frequentTitle, loaded.groups.frequent, Exercise::id, muscleRow)
                }
            }
        }

        loaded.exercises.find { it.id == previewId }?.let { exercise ->
            ExercisePreviewSheet(exercise, language) { previewId = null }
        }
    }
}

@Composable
private fun ExerciseList(
    state: LazyListState,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        content = content,
    )
}

@Composable
private fun Message(@StringRes text: Int) {
    Text(
        stringResource(text),
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ExerciseMuscleMark(exercise: Exercise) {
    val zones = exercise.mainZones()
    // An imported exercise has no zones.
    MuscleMark(zones, zones.firstOrNull() ?: MuscleZone.CHEST, 46.dp)
}

private val Category.label: Int
    get() = when (this) {
        Category.CHEST -> R.string.category_chest
        Category.BACK -> R.string.category_back
        Category.SHOULDERS -> R.string.category_shoulders
        Category.ARMS -> R.string.category_arms
        Category.ABS -> R.string.category_abs
        Category.LEGS -> R.string.category_legs
    }

/** The zone the category's cut-out is centred on. */
private val Category.focus: MuscleZone
    get() = when (this) {
        Category.CHEST -> MuscleZone.CHEST
        Category.BACK -> MuscleZone.LATS
        Category.SHOULDERS -> MuscleZone.FRONT_DELT
        Category.ARMS -> MuscleZone.BICEPS
        Category.ABS -> MuscleZone.CORE
        Category.LEGS -> MuscleZone.QUADS
    }

@Composable
private fun CategoryRow(selected: Category?, onClick: (Category) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Letter spacing would not shrink with the size.
    val labelStyle = LocalTextStyle.current.copy(letterSpacing = 0.em)
    val measurer = rememberTextMeasurer()
    val labels = Category.entries.map { stringResource(it.label) }
    BoxWithConstraints {
        // Six cells in the row's padding and gaps, each with its own padding.
        val room = with(LocalDensity.current) {
            (constraints.maxWidth - (24.dp + 4.dp * 5).toPx()) / 6 - 4.dp.toPx()
        }
        val style = labelStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        val widest = labels.maxOf { measurer.measure(it, style, softWrap = false).size.width }
        // One size for all six, so that a long name or a large font shrinks them together.
        val scale = min(1f, room / widest)
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Category.entries.forEach { category ->
                val isSelected = category == selected
                Surface(
                    selected = isSelected,
                    onClick = { onClick(category) },
                    modifier = Modifier.weight(1f).shelf(MaterialTheme.shapes.medium),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) colors.primary else colors.surfaceContainer,
                    contentColor = if (isSelected) colors.onPrimary else colors.onSurface,
                ) {
                    Column(
                        modifier = Modifier.heightIn(min = 80.dp).padding(horizontal = 2.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                    ) {
                        MuscleMark(category.zones, category.focus, 44.dp)
                        Text(
                            stringResource(category.label),
                            style = labelStyle.copy(fontSize = 12.sp * scale),
                            overflow = TextOverflow.Visible,
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}
