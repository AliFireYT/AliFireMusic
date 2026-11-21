package com.alifire.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFFFF5A1F),
    secondary = Color(0xFFFFB238),
    background = Color(0xFF0F0A07),
    surface = Color(0xFF1C120B),
    onPrimary = Color(0xFF180D07),
    onBackground = Color(0xFFF5EBE0),
    onSurface = Color(0xFFF5EBE0)
)

@Composable
fun AliFireTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
