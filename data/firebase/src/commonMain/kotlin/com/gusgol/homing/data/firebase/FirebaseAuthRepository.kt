package com.gusgol.homing.data.firebase

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.gusgol.homing.core.domain.auth.AuthError
import com.gusgol.homing.core.domain.auth.AuthRepository
import com.gusgol.homing.core.domain.auth.AuthResult
import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.auth.SessionValidity
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseAuthEmailException
import dev.gitlive.firebase.auth.FirebaseAuthException
import dev.gitlive.firebase.auth.FirebaseAuthInvalidCredentialsException
import dev.gitlive.firebase.auth.FirebaseAuthInvalidUserException
import dev.gitlive.firebase.auth.FirebaseAuthUserCollisionException
import dev.gitlive.firebase.auth.FirebaseAuthWeakPasswordException
import dev.gitlive.firebase.auth.FirebaseUser
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.auth.code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Firebase Auth (email/password) behind the domain [AuthRepository]; SDK types never leave this file. */
fun firebaseAuthRepository(): AuthRepository = FirebaseAuthRepository(Firebase.auth)

internal class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
) : AuthRepository {
    override val currentUser: Flow<AuthUser?> = auth.authStateChanged.map { it?.toDomain() }

    override suspend fun signIn(
        email: String,
        password: String,
    ): AuthResult =
        authCall {
            auth.signInWithEmailAndPassword(email, password).user?.toDomain()
        }

    override suspend fun signUp(
        displayName: String,
        email: String,
        password: String,
    ): AuthResult =
        authCall {
            val user = auth.createUserWithEmailAndPassword(email, password).user
            // The account exists and is signed in now; a failed name update must not fail the sign-up.
            runCatchingNonCancellation { user?.updateProfile(displayName = displayName) }
            user?.toDomain()?.copy(displayName = displayName)
        }

    override suspend fun sendPasswordReset(email: String): AuthError? =
        try {
            auth.sendPasswordResetEmail(email)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // "No account with this email" is reported as success so the screen cannot be used to probe accounts.
            e.toAuthError().takeUnless { it == AuthError.InvalidCredentials }
        }

    override suspend fun verifySession(): SessionValidity {
        val user = auth.currentUser ?: return SessionValidity.Revoked
        return try {
            user.reload()
            SessionValidity.Valid
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when (e.toAuthError()) {
                AuthError.UserDisabled, AuthError.InvalidCredentials -> SessionValidity.Revoked
                else -> SessionValidity.Unverified
            }
        }
    }

    override suspend fun signOut() {
        auth.signOut()
        // Best effort: a failure here must not keep the user signed in.
        try {
            FirebaseBackend.clearLocalData()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The cache is also unreadable by the next account through the server; nothing else to do.
        }
    }

    private inline fun authCall(block: () -> AuthUser?): AuthResult =
        try {
            block()?.let { AuthResult.Success(it) } ?: AuthResult.Failure(AuthError.Unknown)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Failure(e.toAuthError())
        }
}

private inline fun runCatchingNonCancellation(block: () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Best effort.
    }
}

/** Anonymous provider sessions are not Homing accounts. */
private fun FirebaseUser.toDomain(): AuthUser? =
    if (isAnonymous) {
        null
    } else {
        AuthUser(uid = uid, email = email, displayName = displayName, avatarUrl = photoURL)
    }

internal fun Throwable.toAuthError(): AuthError {
    authErrorForCode((this as? FirebaseAuthException)?.code)?.let { return it }
    return when (this) {
        is FirebaseNetworkException -> AuthError.Network
        is FirebaseTooManyRequestsException -> AuthError.TooManyRequests
        is FirebaseAuthWeakPasswordException -> AuthError.WeakPassword
        is FirebaseAuthUserCollisionException -> AuthError.EmailAlreadyInUse
        is FirebaseAuthEmailException -> AuthError.InvalidEmail
        is FirebaseAuthInvalidCredentialsException -> AuthError.InvalidCredentials
        is FirebaseAuthInvalidUserException -> AuthError.InvalidCredentials
        else -> AuthError.Unknown
    }
}

/**
 * Error codes as GitLive reports them: Android uses Firebase's `ERROR_*` strings, iOS the numeric
 * `AuthErrorCode` values. Codes take precedence over exception types, which are coarser on Android.
 */
internal fun authErrorForCode(code: String?): AuthError? =
    when (code) {
        "ERROR_INVALID_EMAIL", "17008" -> AuthError.InvalidEmail

        "ERROR_USER_DISABLED", "17005" -> AuthError.UserDisabled

        "ERROR_USER_NOT_FOUND", "17011",
        "ERROR_WRONG_PASSWORD", "17009",
        "ERROR_INVALID_CREDENTIAL", "17004",
        "ERROR_USER_TOKEN_EXPIRED", "17021",
        "ERROR_INVALID_USER_TOKEN", "17017",
        -> AuthError.InvalidCredentials

        "ERROR_EMAIL_ALREADY_IN_USE", "17007" -> AuthError.EmailAlreadyInUse

        "ERROR_WEAK_PASSWORD", "17026" -> AuthError.WeakPassword

        "ERROR_TOO_MANY_REQUESTS", "17010" -> AuthError.TooManyRequests

        "ERROR_NETWORK_REQUEST_FAILED", "17020" -> AuthError.Network

        else -> null
    }
