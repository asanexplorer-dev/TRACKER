package com.example.cardrotator.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFFFFD500),
    onPrimary = Color.Black,
    secondary = Color(0xFF9CDBFF),
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF151515),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFE6E6E6),
    error = Color(0xFFFF7B7B),
    outline = Color(0xFFBBBBBB),
)

@Composable
fun CardRotatorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
