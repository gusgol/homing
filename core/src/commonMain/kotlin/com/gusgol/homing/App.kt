package com.gusgol.homing

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.auth.AuthSession
import com.gusgol.homing.core.domain.auth.SessionState
import com.gusgol.homing.feature.auth.ProfileSetupFailedScreen
import com.gusgol.homing.feature.auth.SessionLoadingScreen
import com.gusgol.homing.navigation.SignedInNavHost
import com.gusgol.homing.navigation.SignedOutNavHost
import kotlinx.coroutines.launch

/**
 * Root UI. What is shown is derived only from [AuthSession.state]: signed-in screens exist only while a
 * session does, and losing the session (sign-out, revocation) replaces them immediately.
 */
@Composable
fun App(session: AuthSession) {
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
                    SignedInNavHost(onSignOut = signOut)
                }

                is SessionState.ProfileSetupFailed -> {
                    ProfileSetupFailedScreen(onRetry = session::retryProfileSetup, onSignOut = signOut)
                }
            }
        }
    }
}
