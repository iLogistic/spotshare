package com.spotshare.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spotshare.app.data.model.DayCount
import com.spotshare.app.data.model.PostSummary
import com.spotshare.app.ui.common.Banner
import com.spotshare.app.ui.common.LoadingBox
import com.spotshare.app.ui.common.MessageBox
import com.spotshare.app.ui.common.RatingHistogram
import com.spotshare.app.ui.common.SimpleTopBar
import com.spotshare.app.ui.common.appViewModel
import com.spotshare.app.ui.common.count
import com.spotshare.app.ui.common.oneDecimal

@Composable
fun DashboardScreen(onBack: () -> Unit, onPostClick: (Int) -> Unit) {
    val vm = appViewModel { DashboardViewModel(it.postRepository, it.interactionRepository, it.session) }
    val state by vm.uiState.collectAsState()

    Scaffold(
        topBar = {
            SimpleTopBar("My stats", onBack) {
                IconButton(onClick = vm::load) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                state.loading && state.posts.isEmpty() -> LoadingBox()
                state.error != null -> MessageBox(
                    state.error ?: "",
                    icon = Icons.Outlined.CloudOff,
                    actionLabel = "Try again",
                    onAction = vm::load,
                )
                state.posts.isEmpty() -> MessageBox(
                    "Post your first spot to see stats here.",
                    icon = Icons.Outlined.BarChart,
                )
                else -> DashboardContent(state, onPostClick)
            }
        }
    }
}

@Composable
private fun DashboardContent(state: DashboardUiState, onPostClick: (Int) -> Unit) {
    val stats = state.stats
    val posts = state.posts
    val views = stats?.totals?.views ?: posts.sumOf { it.views }
    val likes = stats?.totals?.likes ?: posts.sumOf { it.likes }
    val comments = stats?.totals?.comments ?: posts.sumOf { it.comments }
    val ratingCount = stats?.totals?.ratingCount ?: posts.sumOf { it.ratingCount }
    val ratingAvg = stats?.totals?.ratingAvg
        ?: if (ratingCount > 0) posts.sumOf { it.ratingAvg * it.ratingCount } / ratingCount else 0.0
    val perPost: Map<Int, PostSummary> = stats?.perPost?.associateBy { it.postId }.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.statsUnavailable) {
            item { Banner("Detailed stats are unavailable right now. Showing totals only.", Icons.Outlined.Info) }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Spots", posts.size.toString(), Modifier.weight(1f))
                    StatCard("Views", views.toString(), Modifier.weight(1f))
                    StatCard("Likes", likes.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Comments", comments.toString(), Modifier.weight(1f))
                    StatCard("Ratings", ratingCount.toString(), Modifier.weight(1f))
                    StatCard("Avg ★", if (ratingCount > 0) ratingAvg.oneDecimal() else "–", Modifier.weight(1f))
                }
            }
        }
        if (stats != null) {
            item {
                Section("Views in the last ${stats.viewsPerDay.size} days") { ViewsChart(stats.viewsPerDay) }
            }
            item {
                Section("Ratings received") { RatingHistogram(stats.totals.ratingHistogram) }
            }
        }
        item { Text("Your spots", style = MaterialTheme.typography.titleMedium) }
        items(posts.sortedByDescending { perPost[it.id]?.views ?: it.views }, key = { it.id }) { post ->
            val s = perPost[post.id]
            Card(onClick = { onPostClick(post.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(post.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val rating = s?.ratingAvg ?: post.ratingAvg
                    val ratings = s?.ratingCount ?: post.ratingCount
                    Text(
                        "${(s?.views ?: post.views).count("view")} · ${(s?.likes ?: post.likes).count("like")} · " +
                            "${(s?.comments ?: post.comments).count("comment")} · " +
                            (if (ratings > 0) "${rating.oneDecimal()}★ ($ratings)" else "no ratings"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun ViewsChart(days: List<DayCount>) {
    val max = (days.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val barColor = MaterialTheme.colorScheme.primary
    Column {
        Row(
            Modifier.fillMaxWidth().height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEach { day ->
                val barHeight = (110f * day.count / max).coerceAtLeast(2f)
                Box(
                    Modifier
                        .weight(1f)
                        .height(barHeight.dp)
                        .background(barColor, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(days.firstOrNull()?.day?.substring(5) ?: "", style = MaterialTheme.typography.labelSmall)
            Box(Modifier.weight(1f))
            Text("max $max/day", style = MaterialTheme.typography.labelSmall)
            Box(Modifier.weight(1f))
            Text(days.lastOrNull()?.day?.substring(5) ?: "", style = MaterialTheme.typography.labelSmall)
        }
    }
}
