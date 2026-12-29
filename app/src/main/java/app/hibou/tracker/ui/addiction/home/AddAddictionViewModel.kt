package app.hibou.tracker.ui.addiction.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.settings.SettingsStore
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.launch

class AddAddictionViewModel(
    private val repository: AddictionRepository,
    private val settings: SettingsStore,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    var nameTaken by mutableStateOf(false)
        private set

    var startInFuture by mutableStateOf(false)
        private set

    /** Set once the addiction is in the database and chosen. */
    var added by mutableStateOf(false)
        private set

    private var saving = false

    fun nameChanged() {
        nameTaken = false
    }

    /** A null [start] means now. */
    fun startChanged(start: Instant?) {
        startInFuture = start != null && start > now()
    }

    fun add(name: String, start: Instant?) {
        startChanged(start)
        if (saving || name.isBlank() || startInFuture) return
        saving = true
        val startAt = start ?: now()
        viewModelScope.launch {
            val id = repository.addAddiction(name.trim(), startAt)
            if (id == null) {
                nameTaken = true
                saving = false
            } else {
                settings.setLastAddictionId(id)
                added = true
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as App).container
                AddAddictionViewModel(container.addictionRepository, container.settings)
            }
        }
    }
}

/** The moment of a local time on the day that the date picker gives as UTC midnight [dateMillis]. */
internal fun pickedMoment(dateMillis: Long, hour: Int, minute: Int, zone: ZoneId): Instant =
    Instant.ofEpochMilli(dateMillis).atZone(ZoneOffset.UTC).toLocalDate()
        .atTime(hour, minute)
        .atZone(zone)
        .toInstant()
