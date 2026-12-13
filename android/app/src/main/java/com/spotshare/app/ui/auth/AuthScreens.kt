package com.spotshare.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.spotshare.app.ui.common.Categories
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, onRegister: () -> Unit, onBack: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.userRepository) }
    val state by vm.uiState.collectAsState()

    LaunchedEffect(state.done) { if (state.done) onLoggedIn() }

    Scaffold(topBar = { SimpleTopBar("Log in", onBack) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Welcome back", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Log in to post spots, comment, rate and follow people.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            UsernameField(state.username, vm::onUsername)
            PasswordField(state.password, vm::onPassword)
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            SubmitButton("Log in", state.loading, vm::login)
            TextButton(onClick = onRegister) { Text("No account? Sign up") }
        }
    }
}

@Composable
fun RegisterScreen(onRegistered: () -> Unit, onBack: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.userRepository) }
    val state by vm.uiState.collectAsState()

    LaunchedEffect(state.done) { if (state.done) onRegistered() }

    Scaffold(topBar = { SimpleTopBar("Create account", onBack) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UsernameField(state.username, vm::onUsername)
            PasswordField(state.password, vm::onPassword)
            OutlinedTextField(
                value = state.description,
                onValueChange = vm::onDescription,
                label = { Text("About you (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("What are you into?", style = MaterialTheme.typography.titleSmall)
            Text(
                "We use this to pick spots for your feed.",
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
            SubmitButton("Sign up", state.loading, vm::register)
        }
    }
}

@Composable
private fun UsernameField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("Username") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("Password") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SubmitButton(text: String, loading: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text(text)
        }
    }
}
