package app.hibou.tracker.ui.addiction.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.domain.addiction.distributions
import app.hibou.tracker.ui.addiction.relapse.ADDICTION_ID
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class AddictionChartsViewModel(repository: AddictionRepository, addictionId: Long) : ViewModel() {
    /** Null while loading. */
    val data = repository.history(addictionId)
        .map { distributions(it, Instant.now(), ZoneId.systemDefault()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as App).container
                AddictionChartsViewModel(
                    container.addictionRepository,
                    checkNotNull(createSavedStateHandle().get<String>(ADDICTION_ID)).toLong(),
                )
            }
        }
    }
}
