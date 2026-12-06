package com.gusgol.homing.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Guards key values from docs/design/design-system.md against accidental edits. */
class ThemeTest {
    @Test
    fun lightSchemeMatchesSpec() {
        val light = homingColorScheme(darkTheme = false)
        assertEquals(Color(0xFF023727), light.primary)
        assertEquals(Color(0xFFF9FAF6), light.surface)
        assertEquals(Color(0xFFFFFFFF), light.surfaceContainerLowest)
        assertEquals(Color(0xFF4D2320), light.tertiary)
    }

    @Test
    fun darkSchemeMatchesSpec() {
        val dark = homingColorScheme(darkTheme = true)
        assertEquals(Color(0xFFA0D1BB), dark.primary)
        assertEquals(Color(0xFF111412), dark.surface)
        assertEquals(Color(0xFFF9B6B0), dark.tertiary)
    }

    @Test
    fun typographyUsesMobileSizesOnPhonesAndLargeSizesWhenExpanded() {
        val phone = homingTypography(FontFamily.Default, FontFamily.Default, expanded = false)
        val wide = homingTypography(FontFamily.Default, FontFamily.Default, expanded = true)
        assertEquals(30.sp, phone.displayLarge.fontSize)
        assertEquals(26.sp, phone.headlineLarge.fontSize)
        assertEquals(40.sp, wide.displayLarge.fontSize)
        assertEquals(34.sp, wide.headlineLarge.fontSize)
        assertEquals(14.sp, phone.bodyMedium.fontSize)
    }

    @Test
    fun typographySupportsTextFieldLabelAnimation() {
        val typography = homingTypography(FontFamily.Default, FontFamily.Default, expanded = false)
        val halfway = lerp(typography.bodyLarge, typography.bodySmall, 0.5f)

        assertEquals(0.sp, typography.bodyLarge.letterSpacing)
        assertEquals(typography.bodySmall.letterSpacing * 0.5f, halfway.letterSpacing)
    }
}
