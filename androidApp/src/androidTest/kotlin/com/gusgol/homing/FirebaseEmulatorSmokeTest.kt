package com.gusgol.homing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.core.domain.auth.AuthResult
import com.gusgol.homing.core.domain.auth.ProfileBootstrapResult
import com.gusgol.homing.core.domain.auth.SessionValidity
import com.gusgol.homing.core.domain.backend.BackendHealth
import com.gusgol.homing.data.firebase.FirebaseBackend
import com.gusgol.homing.data.firebase.firebaseAuthRepository
import com.gusgol.homing.data.firebase.firebaseBackendHealthCheck
import com.gusgol.homing.data.firebase.firestoreUserProfileRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/**
 * End-to-end against the Firebase Emulator Suite on the host (Auth, Firestore, and the real Security Rules).
 * Run with: firebase emulators:exec --only auth,firestore "./gradlew :androidApp:connectedDevDebugAndroidTest"
 */
@RunWith(AndroidJUnit4::class)
class FirebaseEmulatorSmokeTest {
    private val auth by lazy { firebaseAuthRepository() }
    private val profiles by lazy { firestoreUserProfileRepository() }

    @Before
    fun useEmulators() {
        FirebaseBackend.useEmulators(host = "10.0.2.2")
    }

    @Test
    fun signUpBootstrapsTheProfileIdempotentlyAndTheUserCanSignBackIn() =
        runTest(timeout = 60.seconds) {
            auth.signOut()
            val email = "smoke-${Random.nextInt(0, Int.MAX_VALUE)}@example.test"
            val password = "password-123"

            val signUp = assertIs<AuthResult.Success>(auth.signUp("Smoke Test", email, password))
            assertEquals("Smoke Test", signUp.user.displayName)
            assertEquals(signUp.user, auth.currentUser.first())

            // First call creates users/{uid}; the second takes the update path, which the rules only allow
            // when uid and createdAt are unchanged.
            assertEquals(ProfileBootstrapResult.Success, profiles.ensureProfile(signUp.user))
            assertEquals(ProfileBootstrapResult.Success, profiles.ensureProfile(signUp.user.copy(displayName = null)))
            assertEquals(BackendHealth.Healthy, firebaseBackendHealthCheck().check())

            auth.signOut()
            assertNull(auth.currentUser.first())
            assertEquals(BackendHealth.Unhealthy("not-signed-in"), firebaseBackendHealthCheck().check())

            assertEquals(AuthResult.Failure(AuthError.InvalidCredentials), auth.signIn(email, "wrong-password"))
            assertEquals(AuthResult.Failure(AuthError.EmailAlreadyInUse), auth.signUp("Again", email, password))
            val signIn = assertIs<AuthResult.Success>(auth.signIn(email, password))
            assertEquals(signUp.user.uid, signIn.user.uid)
            assertEquals(SessionValidity.Valid, auth.verifySession())
            assertEquals(null, auth.sendPasswordReset(email))
            auth.signOut()
        }
}
