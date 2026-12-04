package com.gusgol.homing.core.domain.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

val alice = AuthUser(uid = "alice", email = "alice@example.test", displayName = "Alice", avatarUrl = null)

class FakeAuthRepository(
    initialUser: AuthUser? = null,
) : AuthRepository {
    override val currentUser = MutableStateFlow(initialUser)
    var validity = SessionValidity.Valid
    var verifyGate: CompletableDeferred<Unit>? = null
    var nextResult: AuthResult? = null
    var resetError: AuthError? = null
    val calls = mutableListOf<String>()

    override suspend fun signIn(
        email: String,
        password: String,
    ): AuthResult {
        calls += "signIn:$email"
        return complete(AuthUser("u-$email", email, null, null))
    }

    override suspend fun signUp(
        displayName: String,
        email: String,
        password: String,
    ): AuthResult {
        calls += "signUp:$displayName:$email"
        return complete(AuthUser("u-$email", email, displayName, null))
    }

    private fun complete(user: AuthUser): AuthResult {
        val result = nextResult ?: AuthResult.Success(user)
        if (result is AuthResult.Success) currentUser.value = result.user
        return result
    }

    override suspend fun sendPasswordReset(email: String): AuthError? {
        calls += "reset:$email"
        return resetError
    }

    override suspend fun verifySession(): SessionValidity {
        verifyGate?.await()
        return validity
    }

    override suspend fun signOut() {
        calls += "signOut"
        currentUser.value = null
    }
}

/** In-memory profile store with the same idempotency contract as the Firestore adapter. */
class FakeUserProfileRepository : UserProfileRepository {
    val profiles = mutableMapOf<String, AuthUser>()
    val createdCount = mutableMapOf<String, Int>()
    val failures = ArrayDeque<ProfileError>()

    override suspend fun ensureProfile(user: AuthUser): ProfileBootstrapResult {
        failures.removeFirstOrNull()?.let { return ProfileBootstrapResult.Failure(it) }
        val existing = profiles[user.uid]
        profiles[user.uid] =
            if (existing == null) {
                createdCount[user.uid] = (createdCount[user.uid] ?: 0) + 1
                user
            } else {
                existing.copy(
                    email = user.email ?: existing.email,
                    displayName = user.displayName ?: existing.displayName,
                    avatarUrl = user.avatarUrl ?: existing.avatarUrl,
                )
            }
        return ProfileBootstrapResult.Success
    }
}
