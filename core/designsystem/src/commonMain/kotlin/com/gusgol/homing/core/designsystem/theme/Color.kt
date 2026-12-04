package com.gusgol.homing.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Values come from docs/design/design-system.md ("Colors"). Change them there first.

internal val HomingLightColorScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF023727),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF1F4E3D),
        onPrimaryContainer = Color(0xFFD8F3E5),
        inversePrimary = Color(0xFFA0D1BB),
        secondary = Color(0xFF50625A),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD0E4D9),
        onSecondaryContainer = Color(0xFF23342C),
        tertiary = Color(0xFF4D2320),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF683935),
        onTertiaryContainer = Color(0xFFFFDAD6),
        background = Color(0xFFF9FAF6),
        onBackground = Color(0xFF1A1C1B),
        surface = Color(0xFFF9FAF6),
        onSurface = Color(0xFF1A1C1B),
        surfaceVariant = Color(0xFFDCE5DE),
        onSurfaceVariant = Color(0xFF414944),
        surfaceTint = Color(0xFF023727),
        inverseSurface = Color(0xFF2E312F),
        inverseOnSurface = Color(0xFFF0F1EE),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF717974),
        outlineVariant = Color(0xFFC0C8C3),
        surfaceBright = Color(0xFFF9FAF6),
        surfaceDim = Color(0xFFD9DAD7),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F4F1),
        surfaceContainer = Color(0xFFEDEEEB),
        surfaceContainerHigh = Color(0xFFE7E8E5),
        surfaceContainerHighest = Color(0xFFE2E3E0),
    )

internal val HomingDarkColorScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFA0D1BB),
        onPrimary = Color(0xFF033828),
        primaryContainer = Color(0xFF1F4E3D),
        onPrimaryContainer = Color(0xFFD8F3E5),
        inversePrimary = Color(0xFF396755),
        secondary = Color(0xFFB7CBC0),
        onSecondary = Color(0xFF23342C),
        secondaryContainer = Color(0xFF394B42),
        onSecondaryContainer = Color(0xFFD3E7DC),
        tertiary = Color(0xFFF9B6B0),
        onTertiary = Color(0xFF4E2421),
        tertiaryContainer = Color(0xFF683935),
        onTertiaryContainer = Color(0xFFFFDAD6),
        background = Color(0xFF111412),
        onBackground = Color(0xFFE2E3E0),
        surface = Color(0xFF111412),
        onSurface = Color(0xFFE2E3E0),
        surfaceVariant = Color(0xFF414944),
        onSurfaceVariant = Color(0xFFC0C8C3),
        surfaceTint = Color(0xFFA0D1BB),
        inverseSurface = Color(0xFFE2E3E0),
        inverseOnSurface = Color(0xFF2E312F),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8A938D),
        outlineVariant = Color(0xFF414944),
        surfaceBright = Color(0xFF373A38),
        surfaceDim = Color(0xFF111412),
        surfaceContainerLowest = Color(0xFF0C0F0D),
        surfaceContainerLow = Color(0xFF1A1C1B),
        surfaceContainer = Color(0xFF1E201F),
        surfaceContainerHigh = Color(0xFF282B29),
        surfaceContainerHighest = Color(0xFF333533),
    )

/** Homing colors outside the Material 3 roles. Read them through [HomingTheme.extendedColors]. */
@Immutable
data class HomingExtendedColors(
    /** Warm accent for subtle highlights (e.g. collaborative warmth). */
    val accentWarm: Color,
    /** Positive status (e.g. "Visited", successful extraction). */
    val success: Color,
    /** Caution status (e.g. partial extraction, data needing review). */
    val warning: Color,
)

// The spec defines one value per token for both modes; revisit dark-mode contrast when these are first used.
internal val HomingLightExtendedColors =
    HomingExtendedColors(
        accentWarm = Color(0xFFB86B43),
        success = Color(0xFF1F6F4A),
        warning = Color(0xFF9A5B13),
    )

internal val HomingDarkExtendedColors = HomingLightExtendedColors
