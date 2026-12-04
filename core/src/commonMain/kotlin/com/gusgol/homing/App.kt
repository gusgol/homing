package com.gusgol.homing

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.setSingletonImageLoaderFactory
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.auth.AuthSession
import com.gusgol.homing.core.domain.auth.SessionState
import com.gusgol.homing.core.domain.listing.EvaluationRepository
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.search.MembershipRepository
import com.gusgol.homing.core.domain.search.SearchRepository
import com.gusgol.homing.feature.auth.ProfileSetupFailedScreen
import com.gusgol.homing.feature.auth.SessionLoadingScreen
import com.gusgol.homing.navigation.PendingInvites
import com.gusgol.homing.navigation.PendingShares
import com.gusgol.homing.navigation.SignedInNavHost
import com.gusgol.homing.navigation.SignedOutNavHost
import com.gusgol.homing.ui.components.remotePhotoLoader
import kotlinx.coroutines.launch

/** What the UI needs from the backend; built by the composition root (:shared). */
class AppDependencies(
    val session: AuthSession,
    val searches: SearchRepository,
    val memberships: MembershipRepository,
    val listings: ListingRepository,
    /** Status, ratings and comments (issue #11). */
    val evaluations: EvaluationRepository,
    /** Invite links handed over by the platform (deep links). */
    val pendingInvites: PendingInvites = PendingInvites(),
    val pendingShares: PendingShares = PendingShares(),
)

/**
 * Root UI. What is shown is derived only from [AuthSession.state]: signed-in screens exist only while a
 * session does, and losing the session (sign-out, revocation) replaces them immediately.
 */
@Composable
fun App(dependencies: AppDependencies) {
    val session = dependencies.session
    setSingletonImageLoaderFactory(::remotePhotoLoader)
    HomingTheme {
        val state by session.state.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        val signOut: () -> Unit = { scope.launch { session.signOut() } }
        val motion = HomingTheme.motion
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = { fadeIn(motion.surfaceEnter()) togetherWith fadeOut(motion.surfaceExit()) },
        ) { current ->
            when (current) {
                SessionState.Loading -> {
                    SessionLoadingScreen()
                }

                is SessionState.SignedOut -> {
                    SignedOutNavHost(session, sessionExpired = current.sessionExpired)
                }

                is SessionState.SignedIn -> {
                    SignedInNavHost(
                        user = current.user,
                        searches = dependencies.searches,
                        memberships = dependencies.memberships,
                        listings = dependencies.listings,
                        evaluations = dependencies.evaluations,
                        pendingInvites = dependencies.pendingInvites,
                        pendingShares = dependencies.pendingShares,
                        onSignOut = signOut,
                    )
                }

                is SessionState.ProfileSetupFailed -> {
                    ProfileSetupFailedScreen(onRetry = session::retryProfileSetup, onSignOut = signOut)
                }
            }
        }
    }
}
