package com.spotshare.app.ui.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spotshare.app.data.model.User
import com.spotshare.app.ui.common.Avatar
import com.spotshare.app.ui.common.CategoryFilter
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.PostCard
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.mediaUrl

@Composable
fun ExploreScreen(onPostClick: (Int) -> Unit, onUserClick: (Int) -> Unit) {
    val vm = appViewModel { ExploreViewModel(it.postRepository, it.userRepository) }
    val state by vm.uiState.collectAsState()

    Scaffold(topBar = { SimpleTopBar("Explore") }) { padding ->
        Column(Modifier.padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::onQuery,
                placeholder = { Text(if (state.tab == 0) "Search spots" else "Search people") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { vm.onQuery("") }) { Icon(Icons.Filled.Clear, contentDescription = "Clear") }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            TabRow(selectedTabIndex = state.tab) {
                Tab(selected = state.tab == 0, onClick = { vm.onTab(0) }, text = { Text("Spots") })
                Tab(selected = state.tab == 1, onClick = { vm.onTab(1) }, text = { Text("People") })
            }
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())

            if (state.tab == 0) {
                Spacer(Modifier.padding(top = 8.dp))
                CategoryFilter(selected = state.category, onSelect = vm::onCategory)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = state.type == null, onClick = { vm.onType(null) }, label = { Text("All") })
                    FilterChip(selected = state.type == "photo", onClick = { vm.onType("photo") }, label = { Text("Photos") })
                    FilterChip(selected = state.type == "note", onClick = { vm.onType("note") }, label = { Text("Notes") })
                    Spacer(Modifier.weight(1f))
                    SortMenu(selected = state.sort, onSelect = vm::onSort)
                }
                when {
                    state.error != null -> MessageBox(state.error ?: "", icon = Icons.Outlined.CloudOff)
                    !state.loading && state.posts.isEmpty() -> MessageBox("No spots match your search.", icon = Icons.Outlined.SearchOff)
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
            } else {
                when {
                    state.error != null -> MessageBox(state.error ?: "", icon = Icons.Outlined.CloudOff)
                    !state.loading && state.users.isEmpty() -> MessageBox("Nobody found with that name.", icon = Icons.Outlined.SearchOff)
                    else -> LazyColumn {
                        items(state.users, key = { it.id }) { user -> UserRow(user, onClick = { onUserClick(user.id) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortMenu(selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Icon(Icons.Filled.SwapVert, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text(SORT_OPTIONS.first { it.first == selected }.second)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SORT_OPTIONS.forEach { (id, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(id)
                        open = false
                    },
                    leadingIcon = { if (id == selected) Icon(Icons.Filled.Check, contentDescription = null) },
                )
            }
        }
    }
}

@Composable
fun UserRow(user: User, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(user.username) },
        supportingContent = if (user.description.isNotBlank()) {
            { Text(user.description, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else {
            null
        },
        leadingContent = { Avatar(user.username) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
