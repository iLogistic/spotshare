package com.spotshare.app.ui.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.AppNotification
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.NotificationRepository
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.timeAgo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class NotificationsUiState(
    val loading: Boolean = true,
    val items: List<AppNotification> = emptyList(),
    val error: String? = null,
    val markedRead: Boolean = false,
)

class NotificationsViewModel(private val repository: NotificationRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val items = repository.list()
                _uiState.update { it.copy(loading = false, items = items) }
                repository.markAllRead()
                _uiState.update { it.copy(markedRead = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onPostClick: (Int) -> Unit,
    onUserClick: (Int) -> Unit,
    onSeen: () -> Unit,
) {
    val vm = appViewModel { NotificationsViewModel(it.notificationRepository) }
    val state by vm.uiState.collectAsState()

    LaunchedEffect(state.markedRead) { if (state.markedRead) onSeen() }

    Scaffold(topBar = { SimpleTopBar("Notifications", onBack) }) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                state.loading && state.items.isEmpty() -> LoadingBox()
                state.error != null && state.items.isEmpty() -> MessageBox(
                    state.error ?: "",
                    icon = Icons.Outlined.CloudOff,
                    actionLabel = "Try again",
                    onAction = vm::load,
                )
                state.items.isEmpty() -> MessageBox(
                    "Nothing yet. You'll be notified about new followers, comments, likes, messages and new spots from people you follow.",
                    icon = Icons.Outlined.Notifications,
                )
                else -> LazyColumn {
                    items(state.items, key = { it.id }) { n ->
                        val target: (() -> Unit)? = when {
                            n.postId != null -> { { onPostClick(n.postId) } }
                            n.actorId != null -> { { onUserClick(n.actorId) } }
                            else -> null
                        }
                        ListItem(
                            headlineContent = {
                                Text(n.text, fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold)
                            },
                            supportingContent = { Text(timeAgo(n.createdAt)) },
                            leadingContent = { Icon(iconFor(n.type), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            colors = ListItemDefaults.colors(
                                containerColor = if (n.read) Color.Transparent else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            ),
                            modifier = if (target != null) Modifier.clickable(onClick = target) else Modifier,
                        )
                    }
                }
            }
        }
    }
}

private fun iconFor(type: String): ImageVector = when (type) {
    "new_post" -> Icons.Outlined.Place
    "comment" -> Icons.Outlined.ChatBubbleOutline
    "rating" -> Icons.Outlined.StarBorder
    "like" -> Icons.Outlined.ThumbUp
    "follow" -> Icons.Outlined.PersonAdd
    "message" -> Icons.Outlined.MailOutline
    "share" -> Icons.Outlined.Share
    else -> Icons.Outlined.Notifications
}
