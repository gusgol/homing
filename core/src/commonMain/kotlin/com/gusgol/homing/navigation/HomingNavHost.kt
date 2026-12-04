package com.gusgol.homing.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.gusgol.homing.feature.home.HomeScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** Top-level destinations. Every [NavKey] must also be registered in [navKeySerializers]. */
@Serializable
data object HomeDestination : NavKey

/**
 * Non-JVM targets (iOS) cannot discover [NavKey] subtypes by reflection, so each destination
 * is registered here for back-stack saving and restoring.
 */
internal val navKeySerializers =
    SerializersModule {
        polymorphic(NavKey::class) {
            subclass(HomeDestination::class, HomeDestination.serializer())
        }
    }

private val navSavedStateConfiguration = SavedStateConfiguration { serializersModule = navKeySerializers }

@Composable
fun HomingNavHost() {
    val backStack = rememberNavBackStack(navSavedStateConfiguration, HomeDestination)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider =
            entryProvider {
                entry<HomeDestination> { HomeScreen() }
            },
    )
}
