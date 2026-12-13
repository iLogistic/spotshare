package com.spotshare.app.ui.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.spotshare.app.data.model.FavoriteList
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.PostCard
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.count
import com.spotshare.app.ui.common.mediaUrl

@Composable
fun ListsScreen(onBack: () -> Unit, onOpenList: (Int) -> Unit) {
    val vm = appViewModel { ListsViewModel(it.socialRepository) }
    val state by vm.uiState.collectAsState()

    LaunchedEffect(Unit) { vm.load() }
    var toDelete by remember { mutableStateOf<FavoriteList?>(null) }

    Scaffold(topBar = { SimpleTopBar("My lists", onBack) }) { padding ->
        Column(Modifier.padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = state.newName,
                    onValueChange = vm::onNewName,
                    label = { Text("New list name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = vm::create, enabled = state.newName.isNotBlank(), modifier = Modifier.padding(start = 8.dp)) {
                    Text("Create")
                }
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }
            when {
                state.loading -> LoadingBox()
                state.lists.isEmpty() -> MessageBox(
                    "Create lists like \"Lisbon food\" or \"Weekend hikes\" and save spots to them.",
                    icon = Icons.Outlined.Bookmarks,
                )
                else -> LazyColumn {
                    items(state.lists, key = { it.id }) { list ->
                        ListItem(
                            headlineContent = { Text(list.name) },
                            supportingContent = { Text(list.postIds.size.count("spot")) },
                            trailingContent = {
                                IconButton(onClick = { toDelete = list }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete list")
                                }
                            },
                            modifier = Modifier.clickable { onOpenList(list.id) },
                        )
                    }
                }
            }
        }
    }

    toDelete?.let { list ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete \"${list.name}\"?") },
            text = { Text("The spots themselves won't be deleted.") },
            confirmButton = {
                TextButton(onClick = { vm.delete(list.id); toDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
fun ListDetailScreen(
    listId: Int,
    onBack: () -> Unit,
    onPostClick: (Int) -> Unit,
    onUserClick: (Int) -> Unit,
) {
    val vm = appViewModel { ListDetailViewModel(listId, it.socialRepository, it.postRepository) }
    val state by vm.uiState.collectAsState()

    Scaffold(topBar = { SimpleTopBar(state.name.ifEmpty { "List" }, onBack) }) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                state.loading -> LoadingBox()
                state.error != null && state.posts.isEmpty() -> MessageBox(
                    state.error ?: "",
                    icon = Icons.Outlined.CloudOff,
                    actionLabel = "Try again",
                    onAction = vm::load,
                )
                state.posts.isEmpty() -> MessageBox(
                    "This list is empty. Open a spot and tap the bookmark icon to add it here.",
                    icon = Icons.Outlined.Bookmarks,
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.posts, key = { it.id }) { post ->
                        Column {
                            PostCard(
                                post = post,
                                imageUrl = mediaUrl(post.thumbUrl),
                                onClick = { onPostClick(post.id) },
                                onAuthorClick = { onUserClick(post.authorId) },
                            )
                            TextButton(onClick = { vm.remove(post.id) }) { Text("Remove from list") }
                        }
                    }
                }
            }
        }
    }
}
