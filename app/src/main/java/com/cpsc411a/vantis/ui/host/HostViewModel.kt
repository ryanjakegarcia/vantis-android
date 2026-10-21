package com.cpsc411a.vantis.ui.host

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.vantis.data.FleetRepository
import com.cpsc411a.vantis.data.asFleetError
import com.cpsc411a.vantis.data.describe
import com.cpsc411a.vantis.data.remote.HostDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HostUiState {
    data object Loading : HostUiState
    data class Failed(val message: String) : HostUiState
    data class Content(val host: HostDto, val isRefreshing: Boolean) : HostUiState
}

class HostViewModel(private val repository: FleetRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<HostUiState>(HostUiState.Loading)
    val uiState: StateFlow<HostUiState> = _uiState.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val current = _uiState.value
            if (current is HostUiState.Content) _uiState.value = current.copy(isRefreshing = true)
            repository.fetchHost()
                .onSuccess { _uiState.value = HostUiState.Content(it, isRefreshing = false) }
                .onFailure { e ->
                    val msg = e.asFleetError().describe()
                    // Keep the old data on screen if we had any.
                    _uiState.value = (current as? HostUiState.Content)?.copy(isRefreshing = false) ?: HostUiState.Failed(msg)
                }
        }
    }
}
