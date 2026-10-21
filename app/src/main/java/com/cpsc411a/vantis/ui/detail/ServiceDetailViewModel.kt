package com.cpsc411a.vantis.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.vantis.data.ActionResult
import com.cpsc411a.vantis.data.FleetRepository
import com.cpsc411a.vantis.data.SettingsRepository
import com.cpsc411a.vantis.data.asFleetError
import com.cpsc411a.vantis.data.describe
import com.cpsc411a.vantis.data.local.ServiceEntity
import com.cpsc411a.vantis.data.remote.AdmitDto
import com.cpsc411a.vantis.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A 409 from the server: the GPU does not have room. Shown as a dialog. */
data class BlockedAction(val action: String, val message: String, val admit: AdmitDto?)

data class DetailExtras(
    val admit: AdmitDto? = null,
    val logs: List<String> = emptyList(),
    val logsLoading: Boolean = false,
    val logsError: String? = null,
    val actionInFlight: String? = null,
    val blocked: BlockedAction? = null,
    val message: String? = null,
    val loadError: String? = null,
    val unit: String = ""
)

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class NotFound(val message: String) : DetailUiState
    data class Content(val service: ServiceEntity, val extras: DetailExtras) : DetailUiState
}

class ServiceDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: FleetRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val name: String = checkNotNull(savedStateHandle[Routes.NAME_ARG])

    private val extras = MutableStateFlow(DetailExtras())
    private val loaded = MutableStateFlow(false)

    val uiState: StateFlow<DetailUiState> = combine(repository.cachedService(name), extras, loaded) { cached, ex, done ->
        when {
            cached != null -> DetailUiState.Content(cached, ex)
            !done -> DetailUiState.Loading
            else -> DetailUiState.NotFound(ex.loadError ?: "No such service.")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    init {
        load()
        loadLogs()
    }

    fun load() {
        viewModelScope.launch {
            val r = repository.fetchService(name)
            r.onSuccess { dto -> extras.update { it.copy(admit = dto.admit, loadError = null, unit = dto.unit) } }
                .onFailure { e -> extras.update { it.copy(loadError = e.asFleetError().describe()) } }
            loaded.value = true
        }
    }

    fun loadLogs() {
        viewModelScope.launch {
            extras.update { it.copy(logsLoading = true, logsError = null) }
            val lines = settingsRepository.settings.first().logLines
            repository.fetchLogs(name, lines)
                .onSuccess { l -> extras.update { it.copy(logs = l, logsLoading = false) } }
                .onFailure { e -> extras.update { it.copy(logsLoading = false, logsError = e.asFleetError().describe()) } }
        }
    }

    fun run(action: String, confirmVram: Boolean = false) {
        if (extras.value.actionInFlight != null) return
        extras.update { it.copy(actionInFlight = action, blocked = null) }
        viewModelScope.launch {
            val result = repository.runAction(name, action, confirmVram)
            extras.update {
                when (result) {
                    is ActionResult.Done -> it.copy(actionInFlight = null, message = result.message)
                    is ActionResult.Blocked -> it.copy(actionInFlight = null, blocked = BlockedAction(action, result.message, result.admit))
                    is ActionResult.Failed -> it.copy(actionInFlight = null, message = result.error.describe())
                }
            }
            load()
            if (result is ActionResult.Done) loadLogs()
        }
    }

    fun dismissBlocked() = extras.update { it.copy(blocked = null) }
    fun consumeMessage() = extras.update { it.copy(message = null) }
}
