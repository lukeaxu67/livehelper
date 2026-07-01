package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = GourmetOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5D2700),
    secondary = FlameAmber,
    onSecondary = Color.Black,
    background = DeepCharcoal,
    onBackground = OnBackgroundLight,
    surface = SlateGrey,
    onSurface = OnSurfaceLight,
    outline = BorderGrey,
    error = AlertRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = GourmetOrange,
    onPrimary = Color.White,
    secondary = FlameAmber,
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF212121),
    surface = Color.White,
    onSurface = Color(0xFF212121),
    outline = Color(0xFFEEEEEE),
    error = AlertRed
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Force eye-safe dark theme by default
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
