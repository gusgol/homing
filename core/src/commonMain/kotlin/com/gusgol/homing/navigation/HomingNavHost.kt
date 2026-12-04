package com.gusgol.homing.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.gusgol.homing.core.domain.auth.AuthSession
import com.gusgol.homing.feature.auth.ResetPasswordScreen
import com.gusgol.homing.feature.auth.ResetPasswordViewModel
import com.gusgol.homing.feature.auth.SignInScreen
import com.gusgol.homing.feature.auth.SignInViewModel
import com.gusgol.homing.feature.auth.SignUpScreen
import com.gusgol.homing.feature.auth.SignUpViewModel
import com.gusgol.homing.feature.auth.WelcomeScreen
import com.gusgol.homing.feature.home.HomeScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

// Destinations. Signed-out and signed-in destinations live in separate back stacks (see App), so a
// protected screen can never be reached, or restored, without a session. Every NavKey must also be
// registered in navKeySerializers.

@Serializable
data object WelcomeDestination : NavKey

@Serializable
data object SignInDestination : NavKey

@Serializable
data object SignUpDestination : NavKey

@Serializable
data class ResetPasswordDestination(
    val email: String = "",
) : NavKey

@Serializable
data object HomeDestination : NavKey

/**
 * Non-JVM targets (iOS) cannot discover [NavKey] subtypes by reflection, so each destination
 * is registered here for back-stack saving and restoring.
 */
internal val navKeySerializers =
    SerializersModule {
        polymorphic(NavKey::class) {
            subclass(WelcomeDestination::class, WelcomeDestination.serializer())
            subclass(SignInDestination::class, SignInDestination.serializer())
            subclass(SignUpDestination::class, SignUpDestination.serializer())
            subclass(ResetPasswordDestination::class, ResetPasswordDestination.serializer())
            subclass(HomeDestination::class, HomeDestination.serializer())
        }
    }

private val navSavedStateConfiguration = SavedStateConfiguration { serializersModule = navKeySerializers }

/** Pushes [key], first popping back to an existing entry of the same type so the stack never loops. */
internal fun NavBackStack<NavKey>.navigateSingleTop(key: NavKey) {
    val existing = indexOfFirst { it::class == key::class }
    if (existing >= 0) {
        while (size > existing) removeAt(lastIndex)
    }
    add(key)
}

private fun NavBackStack<NavKey>.back() {
    if (size > 1) removeAt(lastIndex)
}

@Composable
fun SignedOutNavHost(
    session: AuthSession,
    sessionExpired: Boolean,
) {
    val backStack = rememberNavBackStack(navSavedStateConfiguration, WelcomeDestination)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.back() },
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<WelcomeDestination> {
                    WelcomeScreen(
                        sessionExpired = sessionExpired,
                        onGetStarted = { backStack.navigateSingleTop(SignUpDestination) },
                        onSignIn = { backStack.navigateSingleTop(SignInDestination) },
                    )
                }
                entry<SignInDestination> {
                    SignInScreen(
                        viewModel = viewModel { SignInViewModel(session) },
                        onBack = { backStack.back() },
                        onForgotPassword = { email -> backStack.navigateSingleTop(ResetPasswordDestination(email)) },
                        onCreateAccount = { backStack.navigateSingleTop(SignUpDestination) },
                    )
                }
                entry<SignUpDestination> {
                    SignUpScreen(
                        viewModel = viewModel { SignUpViewModel(session) },
                        onBack = { backStack.back() },
                        onSignIn = { backStack.navigateSingleTop(SignInDestination) },
                    )
                }
                entry<ResetPasswordDestination> { key ->
                    ResetPasswordScreen(
                        viewModel = viewModel { ResetPasswordViewModel(session, key.email) },
                        onBack = { backStack.back() },
                        onSignIn = { backStack.navigateSingleTop(SignInDestination) },
                    )
                }
            },
    )
}

@Composable
fun SignedInNavHost(onSignOut: () -> Unit) {
    val backStack = rememberNavBackStack(navSavedStateConfiguration, HomeDestination)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.back() },
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<HomeDestination> { HomeScreen(onSignOut = onSignOut) }
            },
    )
}
