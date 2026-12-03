package com.gusgol.homing.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Placeholder palette; production visual design is out of scope for the bootstrap.
private val LightColors =
    lightColorScheme(
        primary = Color(0xFF2E6A4F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB2F1CF),
        onPrimaryContainer = Color(0xFF002113),
        secondary = Color(0xFF4D6357),
        background = Color(0xFFF6FBF5),
        surface = Color(0xFFF6FBF5),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF96D5B4),
        onPrimary = Color(0xFF003824),
        primaryContainer = Color(0xFF105238),
        onPrimaryContainer = Color(0xFFB2F1CF),
        secondary = Color(0xFFB4CCBE),
        background = Color(0xFF0F1511),
        surface = Color(0xFF0F1511),
    )

/** Returns the Homing color scheme for the requested mode. */
fun homingColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) DarkColors else LightColors

@Composable
fun HomingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = homingColorScheme(darkTheme), content = content)
}
