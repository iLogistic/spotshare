package com.spotshare.app.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spotshare.app.ui.common.Banner
import com.spotshare.app.ui.common.CategoryFilter
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.PostCard
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.mediaUrl

@Composable
fun FeedScreen(
    isLoggedIn: Boolean,
    unread: Int,
    onPostClick: (Int) -> Unit,
    onUserClick: (Int) -> Unit,
    onNotifications: () -> Unit,
    onLogin: () -> Unit,
) {
    val vm = appViewModel { FeedViewModel(it.postRepository, it.session) }
    val state by vm.uiState.collectAsState()

    val subtitle = when {
        state.fromCache -> "Saved posts"
        state.mode == "for_you" -> "For you"
        else -> "Trending"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SpotShare", fontWeight = FontWeight.Bold)
                        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
                    if (isLoggedIn) {
                        IconButton(onClick = onNotifications) {
                            BadgedBox(badge = { if (unread > 0) Badge { Text(unread.toString()) } }) {
                                Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                            }
                        }
                    } else {
                        TextButton(onClick = onLogin) { Text("Log in") }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            CategoryFilter(selected = state.category, onSelect = vm::selectCategory)
            if (state.loading && state.posts.isNotEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            when {
                state.fromCache -> Banner("Offline: showing the posts saved on your phone.", Icons.Outlined.CloudOff, warning = true)
                state.degraded -> Banner("Personalised feed unavailable right now, showing what's trending.", Icons.Outlined.Info)
            }

            when {
                state.loading && state.posts.isEmpty() -> LoadingBox()
                state.error != null && state.posts.isEmpty() -> MessageBox(
                    text = state.error ?: "",
                    icon = Icons.Outlined.CloudOff,
                    actionLabel = "Try again",
                    onAction = vm::refresh,
                )
                state.posts.isEmpty() -> MessageBox(
                    text = "No spots here yet. Be the first to post one!",
                    icon = Icons.Outlined.Place,
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.posts, key = { it.id }) { post ->
                        PostCard(
                            post = post,
                            imageUrl = mediaUrl(post.thumbUrl),
                            onClick = { onPostClick(post.id) },
                            onAuthorClick = { onUserClick(post.authorId) },
                        )
                    }
                }
            }
        }
    }
}
