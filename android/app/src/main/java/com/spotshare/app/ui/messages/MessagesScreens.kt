package com.spotshare.app.ui.messages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spotshare.app.data.model.Message
import com.spotshare.app.data.model.Post
import com.spotshare.app.ui.common.Avatar
import com.spotshare.app.ui.common.Banner
import com.spotshare.app.ui.common.Categories
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.timeAgo

@Composable
fun ConversationsScreen(
    unread: Int,
    onOpenChat: (Int, String) -> Unit,
    onNotifications: () -> Unit,
) {
    val vm = appViewModel { ConversationsViewModel(it.socialRepository) }
    val state by vm.uiState.collectAsState()

    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            SimpleTopBar("Inbox") {
                IconButton(onClick = onNotifications) {
                    BadgedBox(badge = { if (unread > 0) Badge { Text(unread.toString()) } }) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                state.loading && state.conversations.isEmpty() -> LoadingBox()
                state.error != null && state.conversations.isEmpty() -> MessageBox(
                    state.error ?: "",
                    icon = Icons.Outlined.CloudOff,
                    actionLabel = "Try again",
                    onAction = vm::refresh,
                )
                state.conversations.isEmpty() -> MessageBox(
                    "No messages yet. Open someone's profile to message them, or share a spot with a friend.",
                    icon = Icons.Outlined.Forum,
                )
                else -> LazyColumn {
                    items(state.conversations, key = { it.userId }) { c ->
                        ListItem(
                            headlineContent = {
                                Text(c.username, fontWeight = if (c.unread > 0) FontWeight.Bold else FontWeight.Normal)
                            },
                            supportingContent = { Text(c.lastText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Avatar(c.username) },
                            trailingContent = {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(timeAgo(c.lastAt), style = MaterialTheme.typography.labelSmall)
                                    if (c.unread > 0) Badge { Text(c.unread.toString()) }
                                }
                            },
                            modifier = Modifier.clickable { onOpenChat(c.userId, c.username) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    otherUserId: Int,
    otherUsername: String,
    onBack: () -> Unit,
    onPostClick: (Int) -> Unit,
    onUserClick: (Int) -> Unit,
) {
    val vm = appViewModel { ChatViewModel(otherUserId, it.socialRepository, it.postRepository, it.session) }
    val state by vm.uiState.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.size - 1)
    }

    Scaffold(
        topBar = {
            SimpleTopBar(otherUsername, onBack) {
                TextButton(onClick = { onUserClick(otherUserId) }) { Text("Profile") }
            }
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.text,
                        onValueChange = vm::onText,
                        placeholder = { Text("Message") },
                        maxLines = 4,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = vm::send, enabled = state.text.isNotBlank() && !state.sending) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            state.error?.let { Banner(it, Icons.Outlined.CloudOff, warning = true) }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(state.messages, key = { it.id }) { message ->
                    MessageBubble(
                        message = message,
                        mine = message.senderId == state.myId,
                        sharedPost = message.postId?.let { state.sharedPosts[it] },
                        onPostClick = onPostClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: Message, mine: Boolean, sharedPost: Post?, onPostClick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                message.postId?.let { postId ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth().clickable { onPostClick(postId) },
                    ) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Place, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(6.dp))
                            Column {
                                Text(sharedPost?.title ?: "Shared a spot", style = MaterialTheme.typography.titleSmall)
                                sharedPost?.let {
                                    Text(
                                        "${Categories.label(it.category)} · by ${it.authorUsername}",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                    if (message.text.isNotBlank()) Spacer(Modifier.size(6.dp))
                }
                if (message.text.isNotBlank()) Text(message.text)
                Text(
                    timeAgo(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}
