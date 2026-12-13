package com.spotshare.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF00695C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA7F3E6),
    onPrimaryContainer = Color(0xFF00201B),
    secondary = Color(0xFFD84315),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBCF),
    onSecondaryContainer = Color(0xFF3A0B00),
    tertiaryContainer = Color(0xFFE3F2FD),
    onTertiaryContainer = Color(0xFF0D2A44),
    background = Color(0xFFF6FAF8),
    surface = Color(0xFFF6FAF8),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7DD8C8),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF005046),
    onPrimaryContainer = Color(0xFFA7F3E6),
    secondary = Color(0xFFFFB59D),
    onSecondary = Color(0xFF5D1900),
    secondaryContainer = Color(0xFF842800),
    onSecondaryContainer = Color(0xFFFFDBCF),
    tertiaryContainer = Color(0xFF1C3A57),
    onTertiaryContainer = Color(0xFFD1E4FF),
)

@Composable
fun SpotShareTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
