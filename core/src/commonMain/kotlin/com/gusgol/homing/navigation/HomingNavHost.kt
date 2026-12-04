package com.gusgol.homing.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.gusgol.homing.core.designsystem.icon.HomingIcons
import com.gusgol.homing.core.domain.auth.AuthSession
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.feature.auth.ResetPasswordScreen
import com.gusgol.homing.feature.auth.ResetPasswordViewModel
import com.gusgol.homing.feature.auth.SignInScreen
import com.gusgol.homing.feature.auth.SignInViewModel
import com.gusgol.homing.feature.auth.SignUpScreen
import com.gusgol.homing.feature.auth.SignUpViewModel
import com.gusgol.homing.feature.auth.WelcomeScreen
import com.gusgol.homing.feature.profile.ProfileScreen
import com.gusgol.homing.feature.searches.SearchEditorScreen
import com.gusgol.homing.feature.searches.SearchEditorViewModel
import com.gusgol.homing.feature.searches.SearchWorkspaceScreen
import com.gusgol.homing.feature.searches.SearchWorkspaceViewModel
import com.gusgol.homing.feature.searches.SearchesScreen
import com.gusgol.homing.feature.searches.SearchesViewModel
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.nav_profile
import com.gusgol.homing.resources.nav_searches
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.jetbrains.compose.resources.stringResource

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

/** Top-level tab: the user's Searches (B1). */
@Serializable
data object SearchesDestination : NavKey

/** Top-level tab: profile and sign-out. */
@Serializable
data object ProfileDestination : NavKey

@Serializable
data class SearchDestination(
    val searchId: String,
) : NavKey

/** Creates a Search when [searchId] is null; otherwise edits it. */
@Serializable
data class SearchEditorDestination(
    val searchId: String? = null,
) : NavKey

/** Tabs of the signed-in bottom bar, in order. */
internal val topLevelDestinations: List<NavKey> = listOf(SearchesDestination, ProfileDestination)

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
            subclass(SearchesDestination::class, SearchesDestination.serializer())
            subclass(ProfileDestination::class, ProfileDestination.serializer())
            subclass(SearchDestination::class, SearchDestination.serializer())
            subclass(SearchEditorDestination::class, SearchEditorDestination.serializer())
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

/** Switches tab: the tab becomes the only entry, so back from a tab leaves the app. */
internal fun NavBackStack<NavKey>.selectTab(tab: NavKey) {
    if (size == 1 && first() == tab) return
    clear()
    add(tab)
}

@Composable
fun SignedInNavHost(
    user: AuthUser,
    searches: SearchRepository,
    onSignOut: () -> Unit,
) {
    val backStack = rememberNavBackStack(navSavedStateConfiguration, SearchesDestination)
    val current = backStack.lastOrNull()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        // Each screen handles the status bar and keyboard itself.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (current in topLevelDestinations) {
                HomingNavigationBar(selected = current, onSelect = backStack::selectTab)
            }
        },
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.back() },
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            entryProvider =
                entryProvider {
                    entry<SearchesDestination> {
                        SearchesScreen(
                            viewModel = viewModel { SearchesViewModel(user, searches) },
                            onOpenSearch = { id -> backStack.add(SearchDestination(id)) },
                            onCreateSearch = { backStack.add(SearchEditorDestination()) },
                        )
                    }
                    entry<ProfileDestination> {
                        ProfileScreen(user = user, onSignOut = onSignOut)
                    }
                    entry<SearchDestination> { key ->
                        SearchWorkspaceScreen(
                            viewModel = viewModel { SearchWorkspaceViewModel(key.searchId, searches) },
                            onBack = { backStack.back() },
                            onEdit = { backStack.add(SearchEditorDestination(key.searchId)) },
                        )
                    }
                    entry<SearchEditorDestination> { key ->
                        SearchEditorScreen(
                            viewModel = viewModel { SearchEditorViewModel(user, searches, key.searchId) },
                            onBack = { backStack.back() },
                            onSaved = { id, created ->
                                backStack.back()
                                // A new Search opens right away; an edit returns to where it started.
                                if (created) backStack.add(SearchDestination(id))
                            },
                        )
                    }
                },
        )
    }
}

@Composable
private fun HomingNavigationBar(
    selected: NavKey?,
    onSelect: (NavKey) -> Unit,
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        topLevelDestinations.forEach { tab ->
            val (icon, label) =
                when (tab) {
                    SearchesDestination -> HomingIcons.Home to Res.string.nav_searches
                    else -> HomingIcons.Person to Res.string.nav_profile
                }
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(stringResource(label)) },
                colors =
                    NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
            )
        }
    }
}
