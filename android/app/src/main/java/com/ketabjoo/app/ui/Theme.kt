package com.ketabjoo.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4FD8),
    onPrimary = Color.White,
    secondary = Color(0xFF14B8A6),
    onSecondary = Color.White,
    background = Color(0xFFF4F5FB),
    onBackground = Color(0xFF1D2233),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D2233),
    surfaceVariant = Color(0xFFE9EBF5),
    onSurfaceVariant = Color(0xFF5B6272),
    outlineVariant = Color(0xFFE4E7F0)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8F83FF),
    onPrimary = Color(0xFF14122B),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF0B221F),
    background = Color(0xFF12141D),
    onBackground = Color(0xFFE9EBF3),
    surface = Color(0xFF1B1E2B),
    onSurface = Color(0xFFE9EBF3),
    surfaceVariant = Color(0xFF262A3D),
    onSurfaceVariant = Color(0xFF9AA1B4),
    outlineVariant = Color(0xFF2A2E3F)
)

@Composable
fun KetabjooTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
