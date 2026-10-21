package com.cpsc411a.vantis.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.vantis.data.FleetRepository
import com.cpsc411a.vantis.data.Settings
import com.cpsc411a.vantis.data.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: FleetRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    fun setAutoRefresh(seconds: Int) = viewModelScope.launch { settingsRepository.setAutoRefreshSeconds(seconds) }
    fun setLogLines(lines: Int) = viewModelScope.launch { settingsRepository.setLogLines(lines) }

    fun signOut(onDone: () -> Unit) = viewModelScope.launch {
        repository.signOut()
        onDone()
    }
}
