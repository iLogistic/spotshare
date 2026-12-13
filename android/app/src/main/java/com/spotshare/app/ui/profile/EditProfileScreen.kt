package com.spotshare.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.UserRepository
import com.spotshare.app.data.session.SessionStore
import com.spotshare.app.ui.common.Categories
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class EditProfileUiState(
    val loading: Boolean = true,
    val description: String = "",
    val interests: Set<String> = emptySet(),
    val saving: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
)

class EditProfileViewModel(
    private val users: UserRepository,
    session: SessionStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private val myId = session.session.value?.userId

    init {
        load()
    }

    fun load() {
        val id = myId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val user = users.user(id)
                _uiState.update {
                    it.copy(loading = false, description = user.description, interests = user.interests.toSet())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }

    fun onDescription(text: String) = _uiState.update { it.copy(description = text.take(280)) }

    fun toggleInterest(id: String) = _uiState.update {
        it.copy(interests = if (id in it.interests) it.interests - id else it.interests + id)
    }

    fun save() {
        viewModelScope.launch {
            _uiState.update { it.copy(saving = true, error = null) }
            try {
                val s = _uiState.value
                users.updateProfile(s.description, s.interests.toList())
                _uiState.update { it.copy(saving = false, saved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(saving = false, error = e.userMessage()) }
            }
        }
    }
}

@Composable
fun EditProfileScreen(onDone: () -> Unit) {
    val vm = appViewModel { EditProfileViewModel(it.userRepository, it.session) }
    val state by vm.uiState.collectAsState()

    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    Scaffold(topBar = { SimpleTopBar("Edit profile", onDone) }) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                state.loading -> LoadingBox()
                state.error != null && state.description.isEmpty() && state.interests.isEmpty() ->
                    MessageBox(state.error ?: "", actionLabel = "Try again", onAction = vm::load)
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = state.description,
                        onValueChange = vm::onDescription,
                        label = { Text("About you") },
                        minLines = 3,
                        supportingText = { Text("${state.description.length}/280") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Interests", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Your \"For you\" feed shows more spots from these categories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Categories.all.forEach { category ->
                            FilterChip(
                                selected = category.id in state.interests,
                                onClick = { vm.toggleInterest(category.id) },
                                label = { Text("${category.emoji} ${category.label}") },
                            )
                        }
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(onClick = vm::save, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                        if (state.saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Save")
                    }
                }
            }
        }
    }
}
