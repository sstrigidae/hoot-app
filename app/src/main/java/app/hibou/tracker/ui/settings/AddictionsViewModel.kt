package app.hibou.tracker.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.ui.addiction.relapse.ADDICTION_ID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AddictionsViewModel(repository: AddictionRepository) : ViewModel() {
    /** Null while loading. */
    val addictions = repository.addictions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                AddictionsViewModel((this[APPLICATION_KEY] as App).container.addictionRepository)
            }
        }
    }
}

data class ManagedAddiction(val addiction: Addiction, val relapseCount: Int)

class AddictionViewModel(
    private val repository: AddictionRepository,
    private val settings: SettingsStore,
    private val addictionId: Long,
) : ViewModel() {
    /** The addiction is not there, deleted here or before. */
    var missing by mutableStateOf(false)
        private set

    var nameTaken by mutableStateOf(false)
        private set

    /** Null while loading. Keeps the last value after the deletion, for the closing screen. */
    val data = combine(repository.addictions, repository.relapses(addictionId)) { all, relapses ->
        val addiction = all.find { it.id == addictionId }
        missing = addiction == null
        addiction?.let { ManagedAddiction(it, relapses.size) }
    }
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun nameChanged() {
        nameTaken = false
    }

    fun rename(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { nameTaken = !repository.renameAddiction(addictionId, name) }
    }

    fun setOwlColor(color: PaletteColor?) {
        viewModelScope.launch { withContext(NonCancellable) { repository.setOwlColor(addictionId, color) } }
    }

    fun delete() {
        viewModelScope.launch {
            // Leaving the screen right after the tap must not drop the decision.
            withContext(NonCancellable) {
                repository.deleteAddiction(addictionId)
                settings.forgetJourney(addictionId)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as App).container
                AddictionViewModel(
                    container.addictionRepository,
                    container.settings,
                    checkNotNull(createSavedStateHandle().get<String>(ADDICTION_ID)).toLong(),
                )
            }
        }
    }
}
