package com.alifire.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFF8B5CF6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF302052),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF06151A),
    secondaryContainer = Color(0xFF12343D),
    onSecondaryContainer = Color(0xFFB9F4FC),
    tertiary = Color(0xFFA78BFA),
    background = Color(0xFF090A12),
    onBackground = Color(0xFFF4F4F8),
    surface = Color(0xFF151625),
    onSurface = Color(0xFFF4F4F8),
    surfaceVariant = Color(0xFF202136),
    onSurfaceVariant = Color(0xFFB4B5C8),
    outline = Color(0xFF3A3B52),
    outlineVariant = Color(0xFF292A3D),
    error = Color(0xFFFF6B75)
)

@Composable
fun AliFireTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
