package com.gusgol.homing.core.domain.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AuthSessionTest {
    private val auth = FakeAuthRepository()
    private val profiles = FakeUserProfileRepository()

    private fun TestScope.session() = AuthSession(auth, profiles, backgroundScope)

    @Test
    fun startsLoadingThenSignedOutWithoutAUser() =
        runTest {
            val session = session()
            assertEquals(SessionState.Loading, session.state.value)
            runCurrent()
            assertEquals(SessionState.SignedOut(), session.state.value)
        }

    @Test
    fun restoredUserIsVerifiedBootstrappedAndSignedIn() =
        runTest {
            auth.currentUser.value = alice
            val gate = CompletableDeferred<Unit>().also { auth.verifyGate = it }
            val session = session()
            runCurrent()
            assertEquals(SessionState.Loading, session.state.value)

            gate.complete(Unit)
            runCurrent()

            assertEquals(SessionState.SignedIn(alice), session.state.value)
            assertEquals(1, profiles.createdCount["alice"])
        }

    @Test
    fun signInSignOutAndSignInAgainFollowTheProvider() =
        runTest {
            val session = session()
            runCurrent()

            assertIs<AuthResult.Success>(session.signIn(" bob@example.test ", "secret123"))
            runCurrent()
            val bob = (session.state.value as SessionState.SignedIn).user
            assertEquals("bob@example.test", bob.email)

            session.signOut()
            runCurrent()
            assertEquals(SessionState.SignedOut(sessionExpired = false), session.state.value)

            session.signIn("bob@example.test", "secret123")
            runCurrent()
            assertEquals(SessionState.SignedIn(bob), session.state.value)
            assertEquals(1, profiles.createdCount[bob.uid], "profile must be created once")
        }

    @Test
    fun revokedSessionEndsAndIsReportedAsExpired() =
        runTest {
            auth.currentUser.value = alice
            auth.validity = SessionValidity.Revoked
            val session = session()
            runCurrent()

            assertEquals(SessionState.SignedOut(sessionExpired = true), session.state.value)
            assertEquals(listOf("signOut"), auth.calls)
            assertEquals(null, profiles.profiles["alice"], "no profile write for a revoked session")
        }

    @Test
    fun unverifiableSessionOfflineStillSignsIn() =
        runTest {
            auth.currentUser.value = alice
            auth.verifyGate = CompletableDeferred() // never completes: verification times out
            val session = session()
            runCurrent()
            advanceTimeBy(6.seconds)
            runCurrent()

            assertEquals(SessionState.SignedIn(alice), session.state.value)
        }

    @Test
    fun offlineProfileBootstrapDoesNotBlockTheSession() =
        runTest {
            auth.currentUser.value = alice
            profiles.failures += ProfileError.Offline
            val session = session()
            runCurrent()

            assertEquals(SessionState.SignedIn(alice), session.state.value)
        }

    @Test
    fun rejectedProfileBootstrapIsRecoverableByRetry() =
        runTest {
            auth.currentUser.value = alice
            profiles.failures += ProfileError.Rejected
            val session = session()
            runCurrent()
            assertEquals(SessionState.ProfileSetupFailed(alice), session.state.value)

            session.retryProfileSetup()
            runCurrent()

            assertEquals(SessionState.SignedIn(alice), session.state.value)
            assertEquals(1, profiles.createdCount["alice"])
        }

    @Test
    fun signingOutFromAFailedProfileSetupReturnsToSignedOut() =
        runTest {
            auth.currentUser.value = alice
            profiles.failures += ProfileError.Unknown
            val session = session()
            runCurrent()

            session.signOut()
            runCurrent()

            assertEquals(SessionState.SignedOut(), session.state.value)
        }

    @Test
    fun signUpStoresTheDisplayNameEvenIfBootstrapRanFirst() =
        runTest {
            val session = session()
            runCurrent()

            val result = session.signUp(" Carol ", "carol@example.test", "secret123")
            runCurrent()

            assertIs<AuthResult.Success>(result)
            assertEquals("Carol", profiles.profiles["u-carol@example.test"]?.displayName)
            assertEquals(1, profiles.createdCount["u-carol@example.test"])
            assertIs<SessionState.SignedIn>(session.state.first())
        }

    @Test
    fun failedSignInKeepsTheUserSignedOutAndReportsTheError() =
        runTest {
            auth.nextResult = AuthResult.Failure(AuthError.InvalidCredentials)
            val session = session()
            runCurrent()

            val result = session.signIn("bob@example.test", "wrong")
            runCurrent()

            assertEquals(AuthResult.Failure(AuthError.InvalidCredentials), result)
            assertEquals(SessionState.SignedOut(), session.state.value)
        }
}
