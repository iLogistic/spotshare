package com.spotshare.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class AuthUiState(
    val username: String = "",
    val password: String = "",
    val description: String = "",
    val interests: Set<String> = emptySet(),
    val loading: Boolean = false,
    val error: String? = null,
    val done: Boolean = false,
)

class AuthViewModel(private val users: UserRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onUsername(value: String) = _uiState.update { it.copy(username = value.take(30), error = null) }
    fun onPassword(value: String) = _uiState.update { it.copy(password = value.take(64), error = null) }
    fun onDescription(value: String) = _uiState.update { it.copy(description = value.take(280)) }

    fun toggleInterest(id: String) = _uiState.update {
        it.copy(interests = if (id in it.interests) it.interests - id else it.interests + id)
    }

    fun login() {
        val s = _uiState.value
        if (s.username.isBlank() || s.password.isEmpty()) {
            _uiState.update { it.copy(error = "Enter your username and password.") }
            return
        }
        submit { users.login(s.username, s.password) }
    }

    fun register() {
        val s = _uiState.value
        val problem = when {
            s.username.trim().length < 3 -> "Username needs at least 3 characters."
            s.password.length < 6 -> "Password needs at least 6 characters."
            else -> null
        }
        if (problem != null) {
            _uiState.update { it.copy(error = problem) }
            return
        }
        submit { users.register(s.username, s.password, s.description, s.interests.toList()) }
    }

    private fun submit(action: suspend () -> Unit) {
        if (_uiState.value.loading) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                action()
                _uiState.update { it.copy(loading = false, done = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }
}
