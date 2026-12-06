package com.floatplayer.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Red = Color(0xFFE53935)

@Composable
fun FPTheme(charcoal: Boolean, content: @Composable () -> Unit) {
    val bg = if (charcoal) Color(0xFF121212) else Color(0xFF000000)
    val surface = if (charcoal) Color(0xFF1B1B1B) else Color(0xFF0C0C0C)
    val high = if (charcoal) Color(0xFF262626) else Color(0xFF181818)
    val scheme = darkColorScheme(
        primary = Red,
        onPrimary = Color.White,
        primaryContainer = Color(0xFF5A1412),
        onPrimaryContainer = Color(0xFFFFDAD6),
        secondary = Color(0xFFFF8A80),
        onSecondary = Color.Black,
        background = bg,
        onBackground = Color(0xFFF2F2F2),
        surface = surface,
        onSurface = Color(0xFFF2F2F2),
        surfaceVariant = high,
        onSurfaceVariant = Color(0xFFB5B5B5),
        outline = Color(0xFF3A3A3A),
        outlineVariant = Color(0xFF2A2A2A),
        surfaceContainerLowest = bg,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = high,
        surfaceContainerHighest = high,
        error = Color(0xFFFF6B63)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
