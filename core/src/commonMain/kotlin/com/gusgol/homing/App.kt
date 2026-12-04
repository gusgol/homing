package com.gusgol.homing

import androidx.compose.runtime.Composable
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.navigation.HomingNavHost

/** Root composable shared by the Android and iOS entry points. */
@Composable
fun App() {
    HomingTheme {
        HomingNavHost()
    }
}
