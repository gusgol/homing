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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.search.InviteLink
import com.gusgol.homing.core.domain.search.InviteToken
import com.gusgol.homing.core.domain.search.MembershipRepository
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.feature.auth.ResetPasswordScreen
import com.gusgol.homing.feature.auth.ResetPasswordViewModel
import com.gusgol.homing.feature.auth.SignInScreen
import com.gusgol.homing.feature.auth.SignInViewModel
import com.gusgol.homing.feature.auth.SignUpScreen
import com.gusgol.homing.feature.auth.SignUpViewModel
import com.gusgol.homing.feature.auth.WelcomeScreen
import com.gusgol.homing.feature.listings.CaptureScreen
import com.gusgol.homing.feature.listings.CaptureViewModel
import com.gusgol.homing.feature.listings.ListingDetailScreen
import com.gusgol.homing.feature.listings.ListingDetailViewModel
import com.gusgol.homing.feature.listings.ListingEvaluationViewModel
import com.gusgol.homing.feature.listings.ListingReviewScreen
import com.gusgol.homing.feature.listings.ListingReviewViewModel
import com.gusgol.homing.feature.members.InviteMemberScreen
import com.gusgol.homing.feature.members.InviteMemberViewModel
import com.gusgol.homing.feature.members.JoinSearchScreen
import com.gusgol.homing.feature.members.JoinSearchViewModel
import com.gusgol.homing.feature.members.MembersScreen
import com.gusgol.homing.feature.members.MembersViewModel
import com.gusgol.homing.feature.members.OpenInviteScreen
import com.gusgol.homing.feature.members.OpenInviteViewModel
import com.gusgol.homing.feature.profile.ProfileScreen
import com.gusgol.homing.feature.searches.SearchEditorScreen
import com.gusgol.homing.feature.searches.SearchEditorViewModel
import com.gusgol.homing.feature.searches.SearchWorkspaceScreen
import com.gusgol.homing.feature.searches.SearchWorkspaceViewModel
import com.gusgol.homing.feature.searches.SearchesScreen
import com.gusgol.homing.feature.searches.SearchesViewModel
import com.gusgol.homing.platform.secureRandomBytes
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

/** People in a Search; the owner manages invitations here. */
@Serializable
data class MembersDestination(
    val searchId: String,
) : NavKey

@Serializable
data class InviteMemberDestination(
    val searchId: String,
) : NavKey

/** An invitation opened from a link (deep link or pasted). */
@Serializable
data class JoinSearchDestination(
    val searchId: String,
    val token: String,
) : NavKey

@Serializable
data object OpenInviteDestination : NavKey

/**
 * Captures a listing from a link or an image: into [searchId] when adding from a Search, or into a Search
 * the person picks when [sharedText] or a shared image ([sharedImage], held by PendingShares) came from
 * another app.
 */
@Serializable
data class CaptureDestination(
    val searchId: String? = null,
    val sharedText: String? = null,
    val sharedImage: Boolean = false,
) : NavKey

/** A saved listing, as everyone in the Search sees it. */
@Serializable
data class ListingDetailDestination(
    val searchId: String,
    val listingId: String,
) : NavKey

/** Review and correct a listing's facts. */
@Serializable
data class ListingReviewDestination(
    val searchId: String,
    val listingId: String,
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
            subclass(MembersDestination::class, MembersDestination.serializer())
            subclass(InviteMemberDestination::class, InviteMemberDestination.serializer())
            subclass(JoinSearchDestination::class, JoinSearchDestination.serializer())
            subclass(OpenInviteDestination::class, OpenInviteDestination.serializer())
            subclass(CaptureDestination::class, CaptureDestination.serializer())
            subclass(ListingReviewDestination::class, ListingReviewDestination.serializer())
            subclass(ListingDetailDestination::class, ListingDetailDestination.serializer())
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

/** Opens the Search after joining, on top of the Searches tab, so back returns to the list. */
private fun NavBackStack<NavKey>.openJoinedSearch(searchId: String) {
    clear()
    add(SearchesDestination)
    add(SearchDestination(searchId))
}

@Composable
fun SignedInNavHost(
    user: AuthUser,
    searches: SearchRepository,
    memberships: MembershipRepository,
    listings: ListingRepository,
    evaluations: EvaluationRepository,
    pendingInvites: PendingInvites,
    pendingShares: PendingShares,
    onSignOut: () -> Unit,
) {
    val backStack = rememberNavBackStack(navSavedStateConfiguration, SearchesDestination)
    val current = backStack.lastOrNull()
    val pendingInvite by pendingInvites.link.collectAsStateWithLifecycle()
    LaunchedEffect(pendingInvite) {
        pendingInvite?.let { link ->
            backStack.add(JoinSearchDestination(link.searchId, link.token.value))
            pendingInvites.consume(link)
        }
    }
    val pendingImage by pendingShares.image.collectAsStateWithLifecycle()
    LaunchedEffect(pendingImage) {
        // The capture screen takes the image itself (it's too large for a back-stack key).
        if (pendingImage != null) backStack.add(CaptureDestination(sharedImage = true))
    }
    val pendingShare by pendingShares.text.collectAsStateWithLifecycle()
    LaunchedEffect(pendingShare) {
        pendingShare?.let { text ->
            backStack.add(CaptureDestination(sharedText = text))
            pendingShares.consume(text)
        }
    }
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
                            onOpenInvite = { backStack.add(OpenInviteDestination) },
                        )
                    }
                    entry<ProfileDestination> {
                        ProfileScreen(user = user, onSignOut = onSignOut)
                    }
                    entry<SearchDestination> { key ->
                        SearchWorkspaceScreen(
                            viewModel =
                                viewModel {
                                    SearchWorkspaceViewModel(
                                        key.searchId,
                                        searches,
                                        listings,
                                        evaluations,
                                        user.uid,
                                    )
                                },
                            onAddListing = { backStack.add(CaptureDestination(searchId = key.searchId)) },
                            onOpenListing = { listingId ->
                                backStack.add(ListingDetailDestination(key.searchId, listingId))
                            },
                            onBack = { backStack.back() },
                            onEdit = { backStack.add(SearchEditorDestination(key.searchId)) },
                            onMembers = { backStack.add(MembersDestination(key.searchId)) },
                        )
                    }
                    entry<CaptureDestination> { key ->
                        CaptureScreen(
                            viewModel =
                                viewModel {
                                    CaptureViewModel(
                                        user,
                                        key.searchId,
                                        key.sharedText,
                                        searches,
                                        listings,
                                        sharedImage = if (key.sharedImage) pendingShares.takeImage() else null,
                                    )
                                },
                            onBack = { backStack.back() },
                            onSaved = { saved ->
                                backStack.removeLastOrNull()
                                // From the share sheet, land in the Search the listing went to.
                                if (key.searchId == null) backStack.add(SearchDestination(saved.searchId))
                                backStack.add(ListingReviewDestination(saved.searchId, saved.listingId))
                            },
                        )
                    }
                    entry<ListingDetailDestination> { key ->
                        val detailViewModel =
                            viewModel {
                                ListingDetailViewModel(
                                    key.searchId,
                                    key.listingId,
                                    user.uid,
                                    listings,
                                    evaluations,
                                    searches,
                                    memberships,
                                )
                            }
                        ListingDetailScreen(
                            viewModel = detailViewModel,
                            evaluationViewModel =
                                viewModel {
                                    ListingEvaluationViewModel(
                                        key.searchId,
                                        key.listingId,
                                        user.uid,
                                        evaluations,
                                        memberships,
                                        sharedMembers = detailViewModel.members,
                                    )
                                },
                            onBack = { backStack.back() },
                            onEdit = { backStack.add(ListingReviewDestination(key.searchId, key.listingId)) },
                            onDeleted = { backStack.back() },
                        )
                    }
                    entry<ListingReviewDestination> { key ->
                        ListingReviewScreen(
                            viewModel =
                                viewModel {
                                    ListingReviewViewModel(
                                        key.searchId,
                                        key.listingId,
                                        user.uid,
                                        listings,
                                    )
                                },
                            onBack = { backStack.back() },
                            onSaved = { backStack.back() },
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
                    entry<MembersDestination> { key ->
                        MembersScreen(
                            viewModel = viewModel { MembersViewModel(user, key.searchId, searches, memberships) },
                            onBack = { backStack.back() },
                            onInvite = { backStack.add(InviteMemberDestination(key.searchId)) },
                            onLeft = { backStack.selectTab(SearchesDestination) },
                        )
                    }
                    entry<InviteMemberDestination> { key ->
                        InviteMemberScreen(
                            viewModel =
                                viewModel {
                                    InviteMemberViewModel(
                                        user,
                                        key.searchId,
                                        searches,
                                        memberships,
                                        ::secureRandomBytes,
                                    )
                                },
                            onBack = { backStack.back() },
                        )
                    }
                    entry<OpenInviteDestination> {
                        OpenInviteScreen(
                            viewModel = viewModel { OpenInviteViewModel() },
                            onBack = { backStack.back() },
                            onOpen = { link ->
                                backStack.back()
                                backStack.add(JoinSearchDestination(link.searchId, link.token.value))
                            },
                        )
                    }
                    entry<JoinSearchDestination> { key ->
                        JoinSearchScreen(
                            viewModel =
                                viewModel {
                                    JoinSearchViewModel(
                                        user,
                                        InviteLink(key.searchId, InviteToken(key.token)),
                                        memberships,
                                    )
                                },
                            onJoined = backStack::openJoinedSearch,
                            onClose = { backStack.selectTab(SearchesDestination) },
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
