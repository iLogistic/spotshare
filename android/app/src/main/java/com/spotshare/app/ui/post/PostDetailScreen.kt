package com.spotshare.app.ui.post

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.spotshare.app.data.model.Comment
import com.spotshare.app.data.model.Post
import com.spotshare.app.ui.common.Avatar
import com.spotshare.app.ui.common.Banner
import com.spotshare.app.ui.common.CategoryTag
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.RatingHistogram
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.StarRating
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.count
import com.spotshare.app.ui.common.mediaUrl
import com.spotshare.app.ui.common.oneDecimal
import com.spotshare.app.ui.common.timeAgo
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PostDetailScreen(
    postId: Int,
    isMetered: Boolean,
    onBack: () -> Unit,
    onUserClick: (Int) -> Unit,
    onLogin: () -> Unit,
) {
    val vm = appViewModel {
        PostDetailViewModel(postId, it.postRepository, it.interactionRepository, it.socialRepository, it.session)
    }
    val state by vm.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var showLists by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }

    val post = state.post
    val loggedIn = state.myUserId != null
    val canComment = loggedIn && post != null && !state.interactionsUnavailable

    Scaffold(
        topBar = {
            SimpleTopBar(title = post?.title ?: "Spot", onBack = onBack) {
                if (post != null && loggedIn) {
                    IconButton(onClick = { vm.loadFollowing(); showShare = true }) {
                        Icon(Icons.Filled.Share, contentDescription = "Share")
                    }
                    IconButton(onClick = { vm.loadLists(); showLists = true }) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save to list")
                    }
                    if (post.authorId == state.myUserId) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (canComment) {
                CommentInput(
                    text = state.commentText,
                    sending = state.sending,
                    onText = vm::onCommentText,
                    onSend = vm::sendComment,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                post == null && state.loading -> LoadingBox()
                post == null -> MessageBox(
                    text = state.error ?: "Spot not found.",
                    icon = Icons.Outlined.CloudOff,
                    actionLabel = "Try again",
                    onAction = vm::load,
                )
                else -> PostContent(
                    post = post,
                    state = state,
                    isMetered = isMetered,
                    loggedIn = loggedIn,
                    onUserClick = onUserClick,
                    onLogin = onLogin,
                    onRate = vm::rate,
                    onReact = vm::react,
                    onDeleteComment = vm::deleteComment,
                )
            }
        }
    }

    if (showLists) {
        SaveToListDialog(
            lists = state.lists,
            containing = state.listsContaining,
            onToggle = vm::setInList,
            onCreate = vm::createListAndSave,
            onDismiss = { showLists = false },
        )
    }
    if (showShare) {
        ShareDialog(
            following = state.following,
            onShare = { ids, text -> vm.share(ids, text) },
            onDismiss = { showShare = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this spot?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.deletePost() }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PostContent(
    post: Post,
    state: PostDetailUiState,
    isMetered: Boolean,
    loggedIn: Boolean,
    onUserClick: (Int) -> Unit,
    onLogin: () -> Unit,
    onRate: (Int) -> Unit,
    onReact: (Int) -> Unit,
    onDeleteComment: (Int) -> Unit,
) {
    val imageUrl = mediaUrl(if (isMetered) post.thumbUrl else post.imageUrl)

    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        if (state.fromCache) {
            item { Banner("Offline: this is the saved copy of this spot.", Icons.Outlined.CloudOff, warning = true) }
        }
        if (imageUrl != null) {
            item {
                Column {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = post.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
                    )
                    if (isMetered) {
                        Text(
                            "Low-resolution photo to save mobile data",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable { onUserClick(post.authorId) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(post.authorUsername)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(post.authorUsername, style = MaterialTheme.typography.titleSmall)
                            Text(
                                timeAgo(post.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    CategoryTag(post.category)
                }
                Text(post.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                if (post.body.isNotBlank()) Text(post.body, style = MaterialTheme.typography.bodyLarge)
                CaptureDetails(post)
            }
        }

        item {
            Column {
                HorizontalDivider()
                InteractionsSection(state, loggedIn, onLogin, onRate, onReact)
                HorizontalDivider()
                Text(
                    if (state.interactionsLoaded && !state.interactionsUnavailable) "Comments (${state.comments.size})" else "Comments",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
                if (!state.interactionsLoaded) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                } else if (state.comments.isEmpty() && !state.interactionsUnavailable) {
                    Text(
                        if (loggedIn) "No comments yet. Say something!" else "No comments yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
        items(state.comments, key = { it.id }) { comment ->
            CommentRow(
                comment = comment,
                isMine = comment.userId == state.myUserId,
                onUserClick = { onUserClick(comment.userId) },
                onDelete = { onDeleteComment(comment.id) },
            )
        }
    }
}

@Composable
private fun CaptureDetails(post: Post) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val (sourceIcon, sourceText) = when (post.source) {
                "camera" -> Icons.Outlined.CameraAlt to "Taken live with the camera"
                "gallery" -> Icons.Outlined.Image to "Uploaded from the gallery"
                else -> Icons.Outlined.Info to "Text note"
            }
            DetailLine(sourceIcon, sourceText)

            if (post.latitude != null && post.longitude != null) {
                val coords = String.format(Locale.US, "%.5f, %.5f", post.latitude, post.longitude)
                Row(
                    Modifier.clickable {
                        val label = Uri.encode(post.title)
                        val uri = Uri.parse("geo:${post.latitude},${post.longitude}?q=${post.latitude},${post.longitude}($label)")
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: ActivityNotFoundException) {
                        }
                    },
                ) { DetailLine(Icons.Outlined.Place, "$coords  ·  Open in maps") }
            } else {
                DetailLine(Icons.Outlined.Place, "No location recorded")
            }

            post.deviceTilt?.let { tilt ->
                DetailLine(Icons.Outlined.ScreenRotation, "Phone tilt when taken: ${tilt.roundToInt()}°")
            }
        }
    }
}

@Composable
private fun DetailLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun InteractionsSection(
    state: PostDetailUiState,
    loggedIn: Boolean,
    onLogin: () -> Unit,
    onRate: (Int) -> Unit,
    onReact: (Int) -> Unit,
) {
    if (state.interactionsUnavailable) {
        Banner("Ratings, likes and comments are temporarily unavailable.", Icons.Outlined.Info)
        return
    }
    val summary = state.summary ?: return

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (summary.ratingCount > 0) summary.ratingAvg.oneDecimal() else "–",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                StarRating(rating = summary.ratingAvg.roundToInt(), onRate = null, size = 18.dp)
                Text(
                    "${summary.ratingCount.count("rating")} · ${summary.views.count("view")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RatingHistogram(summary.ratingHistogram)

        if (loggedIn) {
            Text("Your rating", style = MaterialTheme.typography.titleSmall)
            StarRating(rating = summary.myRating, onRate = onRate)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = summary.myReaction == 1,
                    onClick = { onReact(1) },
                    label = { Text("Like · ${summary.likes}") },
                    leadingIcon = { Icon(Icons.Outlined.ThumbUp, contentDescription = null, Modifier.size(18.dp)) },
                )
                FilterChip(
                    selected = summary.myReaction == -1,
                    onClick = { onReact(-1) },
                    label = { Text("Dislike · ${summary.dislikes}") },
                    leadingIcon = { Icon(Icons.Outlined.ThumbDown, contentDescription = null, Modifier.size(18.dp)) },
                )
            }
        } else {
            Text("${summary.likes.count("like")} · ${summary.dislikes.count("dislike")}", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onLogin) { Text("Log in to rate, like and comment") }
        }
    }
}

@Composable
private fun CommentRow(comment: Comment, isMine: Boolean, onUserClick: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Box(Modifier.clickable(onClick = onUserClick)) { Avatar(comment.username, 32.dp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(comment.username, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(8.dp))
                Text(
                    timeAgo(comment.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
        }
        if (isMine) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete comment", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CommentInput(text: String, sending: Boolean, onText: (String) -> Unit, onSend: () -> Unit) {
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
                value = text,
                onValueChange = onText,
                placeholder = { Text("Write a comment…") },
                maxLines = 3,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSend, enabled = text.isNotBlank() && !sending) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}

@Composable
private fun SaveToListDialog(
    lists: List<com.spotshare.app.data.model.FavoriteList>,
    containing: Set<Int>,
    onToggle: (Int, Boolean) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save to list") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (lists.isEmpty()) Text("You don't have any lists yet. Create one below.")
                lists.forEach { list ->
                    val checked = list.id in containing
                    Row(
                        Modifier.fillMaxWidth().clickable { onToggle(list.id, !checked) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = { onToggle(list.id, it) })
                        Text(list.name)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.take(40) },
                        label = { Text("New list") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onCreate(newName); newName = "" },
                        enabled = newName.isNotBlank(),
                    ) { Text("Create") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun ShareDialog(
    following: List<com.spotshare.app.data.model.UserRef>,
    onShare: (List<Int>, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(setOf<Int>()) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share with") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (following.isEmpty()) {
                    Text("You can share spots with people you follow. Follow someone first!")
                }
                following.forEach { user ->
                    val checked = user.id in selected
                    Row(
                        Modifier.fillMaxWidth().clickable { selected = if (checked) selected - user.id else selected + user.id },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = checked,
                            onCheckedChange = { selected = if (it) selected + user.id else selected - user.id },
                        )
                        Avatar(user.username, 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(user.username)
                    }
                }
                if (following.isNotEmpty()) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(300) },
                        label = { Text("Add a message (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onShare(selected.toList(), text); onDismiss() },
                enabled = selected.isNotEmpty(),
            ) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
