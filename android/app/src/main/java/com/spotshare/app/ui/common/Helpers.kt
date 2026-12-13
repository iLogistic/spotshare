package com.spotshare.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.spotshare.app.AppContainer
import com.spotshare.app.SpotShareApp
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = (LocalContext.current.applicationContext as SpotShareApp).container
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}

@Composable
fun mediaUrl(path: String?): String? =
    (LocalContext.current.applicationContext as SpotShareApp).container.network.mediaUrl(path)

object Categories {
    data class Category(val id: String, val label: String, val emoji: String)

    val all = listOf(
        Category("food", "Food & Drinks", "🍽️"),
        Category("nature", "Nature", "🌿"),
        Category("urban", "Urban", "🏙️"),
        Category("culture", "Culture", "🎭"),
        Category("nightlife", "Nightlife", "🌙"),
        Category("sports", "Sports", "⚽"),
    )

    fun label(id: String): String = all.find { it.id == id }?.let { "${it.emoji} ${it.label}" } ?: id
}

fun timeAgo(iso: String): String {
    val then = runCatching { LocalDateTime.parse(iso).toInstant(ZoneOffset.UTC) }.getOrNull() ?: return ""
    val age = Duration.between(then, Instant.now())
    return when {
        age.toMinutes() < 1 -> "just now"
        age.toMinutes() < 60 -> "${age.toMinutes()} min ago"
        age.toHours() < 24 -> "${age.toHours()} h ago"
        age.toDays() < 7 -> "${age.toDays()} d ago"
        else -> then.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
    }
}

fun Double.oneDecimal(): String = String.format(Locale.US, "%.1f", this)

fun Int.count(word: String): String = if (this == 1) "1 $word" else "$this ${word}s"
