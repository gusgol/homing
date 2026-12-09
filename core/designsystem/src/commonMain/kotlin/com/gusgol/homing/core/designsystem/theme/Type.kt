package com.gusgol.homing.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.gusgol.homing.core.designsystem.resources.Res
import com.gusgol.homing.core.designsystem.resources.plus_jakarta_sans_medium
import com.gusgol.homing.core.designsystem.resources.plus_jakarta_sans_regular
import com.gusgol.homing.core.designsystem.resources.plus_jakarta_sans_semibold
import com.gusgol.homing.core.designsystem.resources.rubik_medium
import com.gusgol.homing.core.designsystem.resources.rubik_semibold
import com.gusgol.homing.core.designsystem.resources.spline_sans_mono_regular
import org.jetbrains.compose.resources.Font

// Values come from docs/design/design-system.md ("Typography"). Spec px map 1:1 to sp.

/** Typography beyond the Material 3 scale. Read it through [HomingTheme.extendedTypography]. */
@Immutable
data class HomingExtendedTypography(
    /** URLs and technical reference strings (mono-sm). */
    val monoSmall: TextStyle,
)

/** Rubik: headlines and prominent prices. */
@Composable
internal fun rubikFamily(): FontFamily =
    FontFamily(
        Font(Res.font.rubik_medium, FontWeight.Medium),
        Font(Res.font.rubik_semibold, FontWeight.SemiBold),
    )

/** Plus Jakarta Sans: UI copy and metadata. */
@Composable
internal fun plusJakartaSansFamily(): FontFamily =
    FontFamily(
        Font(Res.font.plus_jakarta_sans_regular, FontWeight.Normal),
        Font(Res.font.plus_jakarta_sans_medium, FontWeight.Medium),
        Font(Res.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    )

/** Spline Sans Mono: URLs and technical strings. */
@Composable
internal fun splineSansMonoFamily(): FontFamily = FontFamily(Font(Res.font.spline_sans_mono_regular, FontWeight.Normal))

/**
 * Material 3 type scale for Homing. [expanded] switches display/headline-lg to their large-screen sizes
 * (the spec's default sizes); phones use the `-mobile` variants.
 * Roles the spec doesn't define (displayMedium/Small, headlineSmall, titleSmall, bodySmall) keep Material
 * metrics with the matching Homing family.
 */
internal fun homingTypography(
    display: FontFamily,
    text: FontFamily,
    expanded: Boolean,
): Typography {
    val defaults = Typography()
    return Typography(
        displayLarge =
            if (expanded) {
                style(display, 40, FontWeight.SemiBold, 46, -0.5)
            } else {
                style(display, 30, FontWeight.SemiBold, 36, -0.4)
            },
        displayMedium = defaults.displayMedium.copy(fontFamily = display),
        displaySmall = defaults.displaySmall.copy(fontFamily = display),
        headlineLarge =
            if (expanded) {
                style(display, 34, FontWeight.SemiBold, 40, -0.3)
            } else {
                style(display, 26, FontWeight.SemiBold, 32, -0.25)
            },
        headlineMedium = style(display, 22, FontWeight.Medium, 28, -0.15),
        headlineSmall = defaults.headlineSmall.copy(fontFamily = display),
        titleLarge = style(display, 20, FontWeight.SemiBold, 26, -0.1),
        titleMedium = style(text, 16, FontWeight.SemiBold, 22, 0.0),
        titleSmall = defaults.titleSmall.copy(fontFamily = text),
        // Material 3 interpolates this with bodySmall, whose letter spacing uses sp.
        bodyLarge = style(text, 16, FontWeight.Normal, 24, 0.0).copy(letterSpacing = 0.sp),
        bodyMedium = style(text, 14, FontWeight.Normal, 20, 0.1),
        bodySmall = defaults.bodySmall.copy(fontFamily = text),
        labelLarge = style(text, 14, FontWeight.SemiBold, 20, 0.1),
        labelMedium = style(text, 12, FontWeight.SemiBold, 16, 0.2),
        labelSmall = style(text, 11, FontWeight.Medium, 14, 0.2),
    )
}

internal fun homingExtendedTypography(mono: FontFamily): HomingExtendedTypography =
    HomingExtendedTypography(monoSmall = style(mono, 12, FontWeight.Normal, 16, 0.0))

/**
 * Tabular (fixed-width) digits. Use for currency (`R$ 1.250.000`) and metrics (`112 m²`) so columns of
 * numbers align: `MaterialTheme.typography.titleLarge.tabularNumbers()`.
 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Spec letter-spacing is in px; convert relative to the font size so it scales with user text size. */
private fun style(
    family: FontFamily,
    sizeSp: Int,
    weight: FontWeight,
    lineHeightSp: Int,
    letterSpacingPx: Double,
): TextStyle =
    TextStyle(
        fontFamily = family,
        fontSize = sizeSp.sp,
        fontWeight = weight,
        lineHeight = lineHeightSp.sp,
        letterSpacing = (letterSpacingPx / sizeSp).em,
    )
