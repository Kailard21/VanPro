package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A1219),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = CyanAccent,
    onSecondary = Color(0xFF001E2B),
    secondaryContainer = CyanSoftBg,
    onSecondaryContainer = CyanAccent,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerSoftBg,
    onErrorContainer = Color(0xFFFFB4AB)
)

private val LightColorScheme = lightColorScheme(
    primary = LightCrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = LightActiveQueueBg,
    onPrimaryContainer = LightCrimsonPrimary,
    secondary = LightBlueAccent,
    onSecondary = Color.White,
    secondaryContainer = LightCyanSoftBg,
    onSecondaryContainer = LightBlueAccent,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B)
)

@Composable
fun TubeQueueTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TubeQueueTypography,
        content = content
    )
}
