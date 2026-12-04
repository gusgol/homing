package com.gusgol.homing.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

private val LocalHomingExtendedColors = staticCompositionLocalOf { HomingLightExtendedColors }
private val LocalHomingExtendedTypography =
    staticCompositionLocalOf<HomingExtendedTypography> { error("HomingTheme is not applied") }
private val LocalHomingSpacing = staticCompositionLocalOf { HomingSpacing() }
private val LocalHomingMotion = staticCompositionLocalOf { HomingMotion() }

/** Returns the Homing Material 3 color scheme for the requested mode. */
fun homingColorScheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme) HomingDarkColorScheme else HomingLightColorScheme

/**
 * Applies the Homing design system: Material 3 colors, typography, and shapes, plus Homing tokens.
 * Use `MaterialTheme.colorScheme/typography/shapes` for Material roles and [HomingTheme] for the rest.
 */
@Composable
fun HomingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val windowWidth =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val expanded = windowWidth >= HomingBreakpoints.Expanded
    val display = rubikFamily()
    val text = plusJakartaSansFamily()
    val mono = splineSansMonoFamily()
    val typography = remember(display, text, expanded) { homingTypography(display, text, expanded) }
    val extendedTypography = remember(mono) { homingExtendedTypography(mono) }

    CompositionLocalProvider(
        LocalHomingExtendedColors provides if (darkTheme) HomingDarkExtendedColors else HomingLightExtendedColors,
        LocalHomingExtendedTypography provides extendedTypography,
    ) {
        MaterialTheme(
            colorScheme = homingColorScheme(darkTheme),
            typography = typography,
            shapes = HomingShapes,
            content = content,
        )
    }
}

/** Homing tokens that Material 3 has no slot for. Only valid inside [HomingTheme]. */
object HomingTheme {
    val extendedColors: HomingExtendedColors
        @Composable @ReadOnlyComposable
        get() = LocalHomingExtendedColors.current

    val extendedTypography: HomingExtendedTypography
        @Composable @ReadOnlyComposable
        get() = LocalHomingExtendedTypography.current

    val spacing: HomingSpacing
        @Composable @ReadOnlyComposable
        get() = LocalHomingSpacing.current

    val motion: HomingMotion
        @Composable @ReadOnlyComposable
        get() = LocalHomingMotion.current
}
