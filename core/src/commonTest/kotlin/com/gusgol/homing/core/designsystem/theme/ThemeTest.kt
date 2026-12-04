package com.gusgol.homing.core.designsystem.theme

import kotlin.test.Test
import kotlin.test.assertNotEquals

class ThemeTest {
    @Test
    fun lightAndDarkSchemesDiffer() {
        val light = homingColorScheme(darkTheme = false)
        val dark = homingColorScheme(darkTheme = true)

        assertNotEquals(light.background, dark.background)
        assertNotEquals(light.primary, dark.primary)
    }
}
