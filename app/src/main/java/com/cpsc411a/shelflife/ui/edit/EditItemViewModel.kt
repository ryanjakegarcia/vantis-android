package com.cpsc411a.shelflife.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.shelflife.data.Category
import com.cpsc411a.shelflife.data.PantryItem
import com.cpsc411a.shelflife.data.PantryRepository
import com.cpsc411a.shelflife.data.StorageLocation
import com.cpsc411a.shelflife.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Everything the form shows, including validation errors. Single source of truth for the screen. */
data class EditItemFormState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = true,
    val name: String = "",
    val quantity: String = "1",
    val category: Category = Category.PRODUCE,
    val location: StorageLocation = StorageLocation.FRIDGE,
    val expiresOn: LocalDate = LocalDate.now().plusDays(7),
    val notes: String = "",
    val nameError: String? = null,
    val quantityError: String? = null,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val title: String get() = if (isEditing) "Edit item" else "Add item"
}

class EditItemViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: PantryRepository
) : ViewModel() {

    private val itemId: Long = savedStateHandle[Routes.ITEM_ID_ARG] ?: Routes.NEW_ITEM_ID
    private var original: PantryItem? = null

    private val _form = MutableStateFlow(EditItemFormState(isEditing = itemId != Routes.NEW_ITEM_ID))
    val form: StateFlow<EditItemFormState> = _form.asStateFlow()

    init {
        viewModelScope.launch {
            if (itemId != Routes.NEW_ITEM_ID) {
                repository.getItem(itemId)?.let { item ->
                    original = item
                    _form.update {
                        it.copy(
                            name = item.name,
                            quantity = item.quantity.toString(),
                            category = Category.fromName(item.category),
                            location = StorageLocation.fromName(item.location),
                            expiresOn = LocalDate.ofEpochDay(item.expiresOnEpochDay),
                            notes = item.notes
                        )
                    }
                }
            }
            _form.update { it.copy(isLoading = false) }
        }
    }

    fun onNameChange(value: String) = _form.update { it.copy(name = value, nameError = null) }
    fun onQuantityChange(value: String) =
        _form.update { it.copy(quantity = value.filter(Char::isDigit).take(4), quantityError = null) }
    fun onCategoryChange(value: Category) = _form.update { it.copy(category = value) }
    fun onLocationChange(value: StorageLocation) = _form.update { it.copy(location = value) }
    fun onExpiresOnChange(value: LocalDate) = _form.update { it.copy(expiresOn = value) }
    fun onNotesChange(value: String) = _form.update { it.copy(notes = value) }

    fun save() {
        val state = _form.value
        val nameError = if (state.name.isBlank()) "Name is required" else null
        val qty = state.quantity.toIntOrNull()
        val quantityError = when {
            qty == null -> "Enter a number"
            qty < 0 -> "Cannot be negative"
            else -> null
        }
        if (nameError != null || quantityError != null) {
            _form.update { it.copy(nameError = nameError, quantityError = quantityError) }
            return
        }
        _form.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val item = PantryItem(
                id = original?.id ?: 0L,
                name = state.name.trim(),
                quantity = qty!!,
                category = state.category.name,
                location = state.location.name,
                expiresOnEpochDay = state.expiresOn.toEpochDay(),
                addedOnEpochDay = original?.addedOnEpochDay ?: today,
                notes = state.notes.trim()
            )
            repository.save(item)
            _form.update { it.copy(isSaving = false, saved = true) }
        }
    }
}
