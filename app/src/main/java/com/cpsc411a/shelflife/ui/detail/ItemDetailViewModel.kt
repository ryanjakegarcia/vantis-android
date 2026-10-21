package com.cpsc411a.shelflife.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.shelflife.data.ExpiryStatus
import com.cpsc411a.shelflife.data.PantryItem
import com.cpsc411a.shelflife.data.PantryRepository
import com.cpsc411a.shelflife.data.SettingsRepository
import com.cpsc411a.shelflife.data.daysUntil
import com.cpsc411a.shelflife.data.expiryStatus
import com.cpsc411a.shelflife.ui.navigation.Routes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data object NotFound : DetailUiState
    data class Content(
        val item: PantryItem,
        val status: ExpiryStatus,
        val daysLeft: Long
    ) : DetailUiState
}

class ItemDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: PantryRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val itemId: Long = checkNotNull(savedStateHandle[Routes.ITEM_ID_ARG])

    val uiState: StateFlow<DetailUiState> = combine(
        repository.observeItem(itemId),
        settingsRepository.settings
    ) { item, settings ->
        if (item == null) {
            DetailUiState.NotFound
        } else {
            val today = LocalDate.now()
            DetailUiState.Content(
                item = item,
                status = expiryStatus(item.expiresOnEpochDay, today, settings.expiringSoonDays),
                daysLeft = daysUntil(item.expiresOnEpochDay, today)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    /** "I used one": decrement quantity, never below zero. */
    fun useOne() {
        val current = (uiState.value as? DetailUiState.Content)?.item ?: return
        if (current.quantity <= 0) return
        viewModelScope.launch { repository.save(current.copy(quantity = current.quantity - 1)) }
    }

    fun addOne() {
        val current = (uiState.value as? DetailUiState.Content)?.item ?: return
        viewModelScope.launch { repository.save(current.copy(quantity = current.quantity + 1)) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteById(itemId)
            onDeleted()
        }
    }
}
