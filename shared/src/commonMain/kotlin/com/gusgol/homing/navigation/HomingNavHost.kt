package com.gusgol.homing.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gusgol.homing.feature.home.HomeScreen
import kotlinx.serialization.Serializable

/** Type-safe top-level destinations. Add a destination here when a feature needs a screen. */
@Serializable
data object HomeDestination

@Composable
fun HomingNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = HomeDestination) {
        composable<HomeDestination> { HomeScreen() }
    }
}
