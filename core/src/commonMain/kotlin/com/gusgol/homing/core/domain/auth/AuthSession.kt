package com.gusgol.homing.core.domain.auth

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What the app should show, derived from the provider's auth state and the profile bootstrap. */
sealed interface SessionState {
    /** Restoring or checking the session. Always bounded by timeouts; never shown indefinitely. */
    data object Loading : SessionState

    /** No session. [sessionExpired] is true when the previous session was revoked rather than ended by the user. */
    data class SignedOut(
        val sessionExpired: Boolean = false,
    ) : SessionState

    data class SignedIn(
        val user: AuthUser,
    ) : SessionState

    /** Signed in, but the profile could not be created. Recoverable: [AuthSession.retryProfileSetup] or sign out. */
    data class ProfileSetupFailed(
        val user: AuthUser,
    ) : SessionState
}

/**
 * App-wide session: the single source of truth for whether someone is signed in. It is observed reactively
 * from [AuthRepository.currentUser], so no screen relies on a cached flag.
 *
 * When a user appears it (1) verifies the session with the provider, ending it if revoked, and (2) bootstraps
 * the profile. Being offline does not block a restored session.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthSession(
    private val auth: AuthRepository,
    private val profiles: UserProfileRepository,
    scope: CoroutineScope,
    private val verifyTimeout: Duration = 5.seconds,
    private val profileTimeout: Duration = 15.seconds,
) {
    @Volatile
    private var endedByRevocation = false
    private val retries = Channel<Unit>(Channel.CONFLATED)

    val state: StateFlow<SessionState> =
        auth.currentUser
            .distinctUntilChanged()
            .transformLatest { user ->
                if (user == null) {
                    emit(SessionState.SignedOut(sessionExpired = endedByRevocation))
                } else {
                    endedByRevocation = false
                    start(user)
                }
            }.stateIn(scope, SharingStarted.Eagerly, SessionState.Loading)

    private suspend fun FlowCollector<SessionState>.start(user: AuthUser) {
        emit(SessionState.Loading)
        val validity = withTimeoutOrNull(verifyTimeout) { auth.verifySession() } ?: SessionValidity.Unverified
        if (validity == SessionValidity.Revoked) {
            endedByRevocation = true
            auth.signOut() // currentUser then emits null, which ends this collector.
            return
        }
        while (true) {
            val result =
                withTimeoutOrNull(profileTimeout) { profiles.ensureProfile(user) }
                    ?: ProfileBootstrapResult.Failure(ProfileError.Offline)
            if (result is ProfileBootstrapResult.Failure && result.error != ProfileError.Offline) {
                emit(SessionState.ProfileSetupFailed(user))
                retries.receive()
                emit(SessionState.Loading)
            } else {
                emit(SessionState.SignedIn(user))
                return
            }
        }
    }

    suspend fun signIn(
        email: String,
        password: String,
    ): AuthResult = auth.signIn(email.trim(), password)

    /**
     * Creates the account and its profile. Runs to completion even if the calling screen goes away, because
     * the screen is replaced as soon as the provider reports the new user.
     */
    suspend fun signUp(
        displayName: String,
        email: String,
        password: String,
    ): AuthResult =
        withContext(NonCancellable) {
            val result = auth.signUp(displayName.trim(), email.trim(), password)
            // The session bootstrap may already have run without the display name; refresh it now.
            if (result is AuthResult.Success) profiles.ensureProfile(result.user)
            result
        }

    suspend fun sendPasswordReset(email: String): AuthError? = auth.sendPasswordReset(email.trim())

    fun retryProfileSetup() {
        retries.trySend(Unit)
    }

    suspend fun signOut() {
        auth.signOut()
    }
}
