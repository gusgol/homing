package com.gusgol.homing.core.domain.auth

import kotlinx.coroutines.flow.Flow

/** The signed-in person, as reported by the identity provider. Every field but [uid] may be missing. */
data class AuthUser(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val avatarUrl: String?,
)

/** Why an auth operation failed, independent of the provider. */
enum class AuthError {
    /** Wrong email/password, or no account with that email. Deliberately not distinguished. */
    InvalidCredentials,
    EmailAlreadyInUse,
    WeakPassword,
    InvalidEmail,
    UserDisabled,
    TooManyRequests,
    Network,
    Unknown,
}

sealed interface AuthResult {
    data class Success(
        val user: AuthUser,
    ) : AuthResult

    data class Failure(
        val error: AuthError,
    ) : AuthResult
}

/** Result of asking the provider whether a restored session is still valid. */
enum class SessionValidity {
    Valid,

    /** The account was deleted or disabled, or its tokens were revoked: the session must end. */
    Revoked,

    /** Could not check (for example offline). Keep the session; the provider re-checks on token refresh. */
    Unverified,
}

/** Identity provider port. Implemented in a data module (`:data:firebase`). */
interface AuthRepository {
    /**
     * The current user, emitting the restored value first and then on every sign-in, sign-out, and session
     * loss. Anonymous provider sessions are reported as `null`.
     */
    val currentUser: Flow<AuthUser?>

    suspend fun signIn(
        email: String,
        password: String,
    ): AuthResult

    /** Creates an email/password account, signs it in, and sets its display name. */
    suspend fun signUp(
        displayName: String,
        email: String,
        password: String,
    ): AuthResult

    /** Sends a password reset email. Returns null on success. */
    suspend fun sendPasswordReset(email: String): AuthError?

    suspend fun verifySession(): SessionValidity

    suspend fun signOut()
}

enum class ProfileError {
    /** The backend could not be reached. Bootstrap is retried on the next session start. */
    Offline,

    /** The backend refused the write (for example a Security Rules rejection). */
    Rejected,
    Unknown,
}

sealed interface ProfileBootstrapResult {
    data object Success : ProfileBootstrapResult

    data class Failure(
        val error: ProfileError,
    ) : ProfileBootstrapResult
}

/** Stores the minimal user profile (`users/{uid}`). */
interface UserProfileRepository {
    /**
     * Creates the profile on first sign-in or refreshes it afterwards. Idempotent: calling it any number of
     * times, even concurrently, leaves exactly one profile with its original creation time. A null field in
     * [user] never erases a value already stored.
     */
    suspend fun ensureProfile(user: AuthUser): ProfileBootstrapResult
}
