package com.cpsc411a.shelflife.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cpsc411a.shelflife.ShelfLifeApplication
import com.cpsc411a.shelflife.ui.detail.ItemDetailViewModel
import com.cpsc411a.shelflife.ui.edit.EditItemViewModel
import com.cpsc411a.shelflife.ui.pantry.PantryViewModel
import com.cpsc411a.shelflife.ui.settings.SettingsViewModel

/**
 * Builds every ViewModel in the app, injecting repositories from [ShelfLifeApplication].
 * Screens call `viewModel(factory = AppViewModelProvider.Factory)`.
 */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            PantryViewModel(app().container.pantryRepository, app().container.settingsRepository)
        }
        initializer {
            ItemDetailViewModel(
                savedStateHandle = this.createSavedStateHandle(),
                repository = app().container.pantryRepository,
                settingsRepository = app().container.settingsRepository
            )
        }
        initializer {
            EditItemViewModel(
                savedStateHandle = this.createSavedStateHandle(),
                repository = app().container.pantryRepository
            )
        }
        initializer {
            SettingsViewModel(app().container.settingsRepository)
        }
    }
}

private fun CreationExtras.app(): ShelfLifeApplication =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ShelfLifeApplication
