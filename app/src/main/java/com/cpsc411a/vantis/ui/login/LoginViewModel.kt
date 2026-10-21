package com.cpsc411a.vantis.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cpsc411a.vantis.data.FleetRepository
import com.cpsc411a.vantis.data.LoginResult
import com.cpsc411a.vantis.data.Settings
import com.cpsc411a.vantis.data.SettingsRepository
import com.cpsc411a.vantis.data.describe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val baseUrl: String = Settings.DEFAULT_BASE_URL,
    val username: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val signedIn: Boolean = false
) {
    val canSubmit: Boolean get() = !isSubmitting && baseUrl.isNotBlank() && username.isNotBlank() && password.isNotEmpty()
}

class LoginViewModel(
    private val repository: FleetRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val s = settingsRepository.settings.first()
            _state.update { it.copy(baseUrl = s.baseUrl, username = s.username) }
        }
    }

    fun onBaseUrlChange(v: String) = _state.update { it.copy(baseUrl = v, error = null) }
    fun onUsernameChange(v: String) = _state.update { it.copy(username = v, error = null) }
    fun onPasswordChange(v: String) = _state.update { it.copy(password = v, error = null) }

    fun signIn() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            when (val r = repository.login(s.baseUrl, s.username.trim(), s.password)) {
                LoginResult.Success -> _state.update { it.copy(isSubmitting = false, password = "", signedIn = true) }
                LoginResult.WrongPassword -> _state.update { it.copy(isSubmitting = false, error = "Wrong user name or password.") }
                is LoginResult.LockedOut -> _state.update { it.copy(isSubmitting = false, error = r.message) }
                is LoginResult.Failed -> _state.update { it.copy(isSubmitting = false, error = r.error.describe()) }
            }
        }
    }

    fun useDemo() {
        viewModelScope.launch {
            repository.enterDemoMode()
            _state.update { it.copy(signedIn = true) }
        }
    }
}
