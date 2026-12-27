package com.jack.agent.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val JackBackground = Color(0xFF0B0F14)
val JackSurface = Color(0xFF121821)
val JackSurfaceElevated = Color(0xFF192230)
val JackBorder = Color(0xFF233042)
val JackCyan = Color(0xFF22D3EE)
val JackBlue = Color(0xFF3B82F6)
val JackTextPrimary = Color(0xFFF1F5F9)
val JackTextMuted = Color(0xFF94A3B8)
val JackSuccess = Color(0xFF10B981)
val JackWarning = Color(0xFFF59E0B)
val JackDanger = Color(0xFFEF4444)

private val JackColorScheme = darkColorScheme(
    primary = JackCyan,
    secondary = JackBlue,
    background = JackBackground,
    surface = JackSurface,
    surfaceVariant = JackSurfaceElevated,
    onPrimary = Color(0xFF061318),
    onSecondary = Color.White,
    onBackground = JackTextPrimary,
    onSurface = JackTextPrimary,
    onSurfaceVariant = JackTextMuted,
    error = JackDanger,
    outline = JackBorder
)

@Composable
fun JackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JackColorScheme,
        content = content
    )
}
