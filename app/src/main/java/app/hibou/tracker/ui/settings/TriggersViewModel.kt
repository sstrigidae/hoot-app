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
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.TriggerNameError
import app.hibou.tracker.ui.addiction.relapse.ADDICTION_ID
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TriggersViewModel(
    private val repository: AddictionRepository,
    private val addictionId: Long,
) : ViewModel() {
    /** Null while loading. The hidden ones go last. */
    val triggers = repository.triggers(addictionId)
        .map { all -> all.sortedBy(Trigger::hidden) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Why the last name was refused. */
    var error by mutableStateOf<TriggerNameError?>(null)
        private set

    /** The last name is saved, so its panel can close. */
    var saved by mutableStateOf(false)
        private set

    private var saving = false

    /** A panel with a name opens, or the name in it changes. */
    fun resetResult() {
        error = null
        saved = false
    }

    /** A null [id] adds a new trigger. */
    fun save(id: Long?, name: String, builtinNames: Map<BuiltinTrigger, String>) {
        if (saving || saved) return
        saving = true
        viewModelScope.launch {
            error = repository.saveTrigger(addictionId, id, name, builtinNames)
            saved = error == null
            saving = false
        }
    }

    fun setHidden(trigger: Trigger, hidden: Boolean) {
        viewModelScope.launch { repository.setTriggerHidden(trigger.id, hidden) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                TriggersViewModel(
                    (this[APPLICATION_KEY] as App).container.addictionRepository,
                    checkNotNull(createSavedStateHandle().get<String>(ADDICTION_ID)).toLong(),
                )
            }
        }
    }
}
