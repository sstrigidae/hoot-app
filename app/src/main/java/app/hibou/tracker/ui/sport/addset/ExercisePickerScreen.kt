package app.hibou.tracker.ui.sport.addset

import android.icu.text.Collator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.alphabetical
import app.hibou.tracker.domain.sport.matches
import app.hibou.tracker.domain.sport.searchWords
import app.hibou.tracker.ui.sport.setValue

@Composable
fun ExercisePickerScreen(
    onBack: () -> Unit,
    onSelect: (exerciseId: String) -> Unit,
    viewModel: ExercisePickerViewModel = viewModel(factory = ExercisePickerViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    // Read from the configuration, so names follow a system language change.
    val locale = LocalConfiguration.current.locales[0]
    val language = locale.language

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            TextField(
                value = query,
                onValueChange = {
                    query = it
                    listState.requestScrollToItem(0)
                },
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.search_exercise)) },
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
        }

        val loaded = data ?: return@Column
        val catalog = remember(loaded.exercises, locale) {
            alphabetical(loaded.exercises, language, Collator.getInstance(locale))
        }
        val searching = searchWords(query).isNotEmpty()
        val found = if (searching) catalog.filter { it.matches(query) } else catalog

        val secondsPattern = stringResource(R.string.seconds_value)
        val value: (Exercise) -> String? = { exercise ->
            loaded.lastSets[exercise.id]?.let { setValue(exercise.type, it, locale, secondsPattern) }
        }
        val recentTitle = stringResource(R.string.recent)
        val frequentTitle = stringResource(R.string.frequent)

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!searching) {
                group("recent", recentTitle, loaded.groups.recent, language, value, onSelect)
                group("frequent", frequentTitle, loaded.groups.frequent, language, value, onSelect)
                if (loaded.groups.recent.isNotEmpty()) item("gap") { Spacer(Modifier.height(16.dp)) }
            }
            group("all", null, found, language, value, onSelect)
        }
    }
}

private fun LazyListScope.group(
    key: String,
    title: String?,
    exercises: List<Exercise>,
    language: String,
    value: (Exercise) -> String?,
    onSelect: (String) -> Unit,
) {
    if (exercises.isEmpty()) return
    if (title != null) {
        item(key) {
            Text(
                title,
                Modifier
                    .padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
                    .semantics { heading() },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
    // The same exercise can be in two groups, so the group is part of the key.
    itemsIndexed(exercises, key = { _, exercise -> "$key:${exercise.id}" }) { index, exercise ->
        val top = if (index == 0) 24.dp else 8.dp
        val bottom = if (index == exercises.lastIndex) 24.dp else 8.dp
        Surface(
            onClick = { onSelect(exercise.id) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Row(
                modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(exercise.name(language), Modifier.weight(1f))
                value(exercise)?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}
