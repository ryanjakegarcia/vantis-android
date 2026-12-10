package com.cpsc411a.vantis.ui.services

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.vantis.data.FleetError
import com.cpsc411a.vantis.data.FleetRepository
import com.cpsc411a.vantis.data.SettingsRepository
import com.cpsc411a.vantis.data.asFleetError
import com.cpsc411a.vantis.data.describe
import com.cpsc411a.vantis.data.local.ServiceEntity
import com.cpsc411a.vantis.data.remote.HealthSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ServiceFilter(val label: String) {
    ALL("All"), RUNNING("Running"), STOPPED("Stopped"), PROBLEMS("Problems")
}

sealed interface ServicesUiState {
    /** No cache yet and the first fetch is in flight. */
    data object Loading : ServicesUiState

    /** No cache and the fetch failed: nothing to show but the reason. */
    data class Failed(val message: String, val unauthorized: Boolean) : ServicesUiState

    data class Content(
        val services: List<ServiceEntity>,
        val filter: ServiceFilter,
        val summary: HealthSummary,
        val runningCount: Int,
        val totalCount: Int,
        val isRefreshing: Boolean,
        /** Non-null when the latest refresh failed but we still have a snapshot. */
        val offlineReason: String?,
        val unauthorized: Boolean,
        val lastFetchMillis: Long?,
        val demoMode: Boolean
    ) : ServicesUiState
}

class ServicesViewModel(
    private val repository: FleetRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val filter = MutableStateFlow(ServiceFilter.ALL)
    private val refreshing = MutableStateFlow(false)
    private val lastError = MutableStateFlow<FleetError?>(null)
    private val attempted = MutableStateFlow(false)
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val inputs = combine(repository.cachedServices, repository.lastFetch, filter, settingsRepository.settings) { services, last, f, s ->
        Quad(services, last, f, s.demoMode)
    }

    val uiState: StateFlow<ServicesUiState> = combine(inputs, refreshing, lastError, attempted) { (services, last, f, demo), busy, err, tried ->
        val state: ServicesUiState = when {
            services.isEmpty() && !tried -> ServicesUiState.Loading
            services.isEmpty() && err != null -> ServicesUiState.Failed(err.describe(), err == FleetError.Unauthorized)
            else -> {
                val visible = when (f) {
                    ServiceFilter.ALL -> services
                    ServiceFilter.RUNNING -> services.filter { it.running }
                    ServiceFilter.STOPPED -> services.filter { !it.running }
                    ServiceFilter.PROBLEMS -> services.filter { it.status == "err" || it.status == "loop" || it.healthStatus == "fail" || it.healthStatus == "warn" || it.bootDrift.isNotBlank() }
                }
                ServicesUiState.Content(
                    services = visible,
                    filter = f,
                    summary = HealthSummary(
                        pass = services.count { it.healthStatus == "pass" },
                        warn = services.count { it.healthStatus == "warn" },
                        fail = services.count { it.healthStatus == "fail" },
                        skip = services.count { it.healthStatus == "skip" }
                    ),
                    runningCount = services.count { it.running },
                    totalCount = services.size,
                    isRefreshing = busy,
                    offlineReason = err?.describe(),
                    unauthorized = err == FleetError.Unauthorized,
                    lastFetchMillis = last,
                    demoMode = demo
                )
            }
        }
        state
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ServicesUiState.Loading)

    init {
        refresh()
        // Auto-refresh on the interval from Settings; 0 disables it.
        viewModelScope.launch {
            settingsRepository.settings.map { it.autoRefreshSeconds }.distinctUntilChanged().collectLatest { secs ->
                if (secs <= 0) return@collectLatest
                while (true) {
                    delay(secs * 1000L)
                    refresh(silent = true)
                }
            }
        }
    }

    fun setFilter(f: ServiceFilter) { filter.value = f }

    fun refresh(silent: Boolean = false) {
        if (refreshing.value) return
        viewModelScope.launch {
            if (!silent) refreshing.value = true
            val result = repository.refreshServices()
            attempted.value = true
            lastError.value = result.exceptionOrNull()?.asFleetError()
            refreshing.value = false
        }
    }

    fun quickAction(name: String, action: String) {
        viewModelScope.launch {
            val r = repository.runAction(name, action)
            _message.value = when (r) {
                is com.cpsc411a.vantis.data.ActionResult.Done -> r.message
                is com.cpsc411a.vantis.data.ActionResult.Blocked -> "${r.message}. Open $name to start anyway."
                is com.cpsc411a.vantis.data.ActionResult.Failed -> r.error.describe()
            }
            refresh(silent = true)
        }
    }

    fun consumeMessage() { _message.value = null }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
