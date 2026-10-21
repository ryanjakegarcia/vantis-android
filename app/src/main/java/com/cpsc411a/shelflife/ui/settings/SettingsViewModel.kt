package com.cpsc411a.shelflife.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.shelflife.data.SettingsRepository
import com.cpsc411a.shelflife.data.SortOrder
import com.cpsc411a.shelflife.data.ThemeMode
import com.cpsc411a.shelflife.data.UserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    val settings: StateFlow<UserSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    fun setExpiringSoonDays(days: Int) = viewModelScope.launch { repository.setExpiringSoonDays(days) }
    fun setSortOrder(order: SortOrder) = viewModelScope.launch { repository.setSortOrder(order) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
}
