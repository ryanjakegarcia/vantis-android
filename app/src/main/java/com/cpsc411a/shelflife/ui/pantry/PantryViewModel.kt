package com.cpsc411a.shelflife.ui.pantry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.shelflife.data.ExpiryStatus
import com.cpsc411a.shelflife.data.PantryItem
import com.cpsc411a.shelflife.data.PantryRepository
import com.cpsc411a.shelflife.data.SettingsRepository
import com.cpsc411a.shelflife.data.SortOrder
import com.cpsc411a.shelflife.data.daysUntil
import com.cpsc411a.shelflife.data.expiryStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class PantryFilter(val label: String) {
    ALL("All"),
    EXPIRING_SOON("Expiring soon"),
    EXPIRED("Expired"),
    FRESH("Fresh")
}

/** A pantry row plus the derived info the list needs to render it. */
data class PantryRow(
    val item: PantryItem,
    val status: ExpiryStatus,
    val daysLeft: Long
)

sealed interface PantryUiState {
    data object Loading : PantryUiState
    data class Content(
        val rows: List<PantryRow>,
        val filter: PantryFilter,
        val totalCount: Int,
        val expiringSoonCount: Int,
        val expiredCount: Int,
        val expiringSoonDays: Int
    ) : PantryUiState {
        val isEmptyPantry: Boolean get() = totalCount == 0
        val isEmptyFilter: Boolean get() = rows.isEmpty() && totalCount > 0
    }
}

class PantryViewModel(
    private val repository: PantryRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(PantryFilter.ALL)
    val filter: StateFlow<PantryFilter> = _filter.asStateFlow()

    val uiState: StateFlow<PantryUiState> = combine(
        repository.observeAll(),
        settingsRepository.settings,
        _filter
    ) { items, settings, filter ->
        val today = LocalDate.now()
        val rows = items.map { item ->
            PantryRow(
                item = item,
                status = expiryStatus(item.expiresOnEpochDay, today, settings.expiringSoonDays),
                daysLeft = daysUntil(item.expiresOnEpochDay, today)
            )
        }
        val sorted = when (settings.sortOrder) {
            SortOrder.EXPIRY -> rows.sortedBy { it.item.expiresOnEpochDay }
            SortOrder.NAME -> rows.sortedBy { it.item.name.lowercase() }
            SortOrder.RECENTLY_ADDED -> rows.sortedByDescending { it.item.id }
        }
        val visible = when (filter) {
            PantryFilter.ALL -> sorted
            PantryFilter.EXPIRING_SOON -> sorted.filter { it.status == ExpiryStatus.EXPIRING_SOON }
            PantryFilter.EXPIRED -> sorted.filter { it.status == ExpiryStatus.EXPIRED }
            PantryFilter.FRESH -> sorted.filter { it.status == ExpiryStatus.FRESH }
        }
        PantryUiState.Content(
            rows = visible,
            filter = filter,
            totalCount = rows.size,
            expiringSoonCount = rows.count { it.status == ExpiryStatus.EXPIRING_SOON },
            expiredCount = rows.count { it.status == ExpiryStatus.EXPIRED },
            expiringSoonDays = settings.expiringSoonDays
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PantryUiState.Loading
    )

    fun setFilter(filter: PantryFilter) {
        _filter.value = filter
    }

    fun delete(item: PantryItem) {
        viewModelScope.launch { repository.delete(item) }
    }

    /** Lets the list offer "undo" after a swipe-to-delete. */
    fun restore(item: PantryItem) {
        viewModelScope.launch { repository.save(item) }
    }
}
