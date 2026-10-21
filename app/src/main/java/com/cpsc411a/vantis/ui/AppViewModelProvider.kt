package com.cpsc411a.vantis.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cpsc411a.vantis.VantisApplication
import com.cpsc411a.vantis.ui.detail.ServiceDetailViewModel
import com.cpsc411a.vantis.ui.host.HostViewModel
import com.cpsc411a.vantis.ui.login.LoginViewModel
import com.cpsc411a.vantis.ui.services.ServicesViewModel
import com.cpsc411a.vantis.ui.settings.SettingsViewModel

/** Every ViewModel is built here with repositories pulled from the Application. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { LoginViewModel(app().container.fleetRepository, app().container.settingsRepository) }
        initializer { ServicesViewModel(app().container.fleetRepository, app().container.settingsRepository) }
        initializer {
            ServiceDetailViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = app().container.fleetRepository,
                settingsRepository = app().container.settingsRepository
            )
        }
        initializer { HostViewModel(app().container.fleetRepository) }
        initializer { SettingsViewModel(app().container.fleetRepository, app().container.settingsRepository) }
    }
}

private fun CreationExtras.app(): VantisApplication =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as VantisApplication
