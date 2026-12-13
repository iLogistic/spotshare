package com.spotshare.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spotshare.app.ui.common.Avatar
import com.spotshare.app.ui.common.Banner
import com.spotshare.app.ui.common.Categories
import com.spotshare.app.ui.common.PostCard
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.mediaUrl

@Composable
fun ProfileScreen(
    userId: Int,
    onBack: (() -> Unit)?,
    onPostClick: (Int) -> Unit,
    onEditProfile: () -> Unit,
    onDashboard: () -> Unit,
    onLists: () -> Unit,
    onMessage: (Int, String) -> Unit,
    onLogin: () -> Unit,
) {
    val vm = appViewModel(key = "profile-$userId") {
        ProfileViewModel(userId, it.userRepository, it.postRepository, it.socialRepository, it.session)
    }
    val state by vm.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }

    val username = state.user?.username ?: state.posts.firstOrNull()?.authorUsername ?: ""

    Scaffold(
        topBar = {
            SimpleTopBar(title = if (state.isMe) "My profile" else username, onBack = onBack) {
                IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
                if (state.isMe) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Log out") },
                                leadingIcon = { Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    vm.logout()
                                },
                            )
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (username.isNotEmpty()) Avatar(username, 80.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(username, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    state.user?.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val interests = state.user?.interests.orEmpty()
                    if (interests.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            interests.forEach { SuggestionChip(onClick = {}, label = { Text(Categories.label(it)) }) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        Count("Spots", state.posts.size.toString())
                        Count("Followers", state.follow?.followers?.toString() ?: "–")
                        Count("Following", state.follow?.following?.toString() ?: "–")
                    }
                }
            }

            if (state.userUnavailable) {
                item { Banner("Profile details are unavailable right now.", Icons.Outlined.Info) }
            }

            item {
                when {
                    state.isMe -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onEditProfile, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Edit, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        Button(onClick = onDashboard, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.BarChart, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Stats")
                        }
                        OutlinedButton(onClick = onLists, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Bookmarks, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Lists")
                        }
                    }
                    state.loggedIn -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val following = state.follow?.isFollowing == true
                        if (following) {
                            OutlinedButton(onClick = vm::toggleFollow, enabled = state.follow != null, modifier = Modifier.weight(1f)) {
                                Text("Following")
                            }
                        } else {
                            Button(onClick = vm::toggleFollow, enabled = state.follow != null, modifier = Modifier.weight(1f)) {
                                Text("Follow")
                            }
                        }
                        OutlinedButton(
                            onClick = { onMessage(userId, username) },
                            enabled = username.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.MailOutline, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Message")
                        }
                    }
                    else -> TextButton(onClick = onLogin, modifier = Modifier.fillMaxWidth()) {
                        Text("Log in to follow and message $username")
                    }
                }
            }

            item { Text("Spots", style = MaterialTheme.typography.titleMedium) }
            if (state.postsFromCache) {
                item { Banner("Offline: showing saved spots.", Icons.Outlined.CloudOff, warning = true) }
            }
            if (!state.loading && state.posts.isEmpty()) {
                item {
                    Text(
                        state.postsError ?: if (state.isMe) "You haven't posted any spots yet." else "No spots yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.posts, key = { it.id }) { post ->
                PostCard(
                    post = post,
                    imageUrl = mediaUrl(post.thumbUrl),
                    onClick = { onPostClick(post.id) },
                    onAuthorClick = {},
                )
            }
        }
    }
}

@Composable
private fun Count(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
