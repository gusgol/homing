package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.auth.AuthUser
import com.gusgol.homing.core.domain.auth.ProfileBootstrapResult
import com.gusgol.homing.core.domain.auth.ProfileError
import com.gusgol.homing.core.domain.auth.UserProfileRepository
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.FirebaseFirestoreException
import dev.gitlive.firebase.firestore.FirestoreExceptionCode
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.code
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

/** `users/{uid}` profile store. Shape and rules: firebase/firestore.rules. */
fun firestoreUserProfileRepository(): UserProfileRepository =
    FirestoreUserProfileRepository {
        FirebaseBackend.firestore
    }

internal class FirestoreUserProfileRepository(
    private val firestoreProvider: () -> FirebaseFirestore,
) : UserProfileRepository {
    private val firestore get() = firestoreProvider()

    override suspend fun ensureProfile(user: AuthUser): ProfileBootstrapResult =
        try {
            val document = firestore.collection(USERS).document(user.uid)
            // A transaction makes create-or-update atomic, so concurrent first sign-ins create one profile.
            firestore.runTransaction {
                val snapshot = get(document)
                if (snapshot.exists) {
                    val stored = snapshot.data(ProfileFields.serializer())
                    update(document, ProfileUpdate.serializer(), stored.mergedWith(user))
                } else {
                    set(document, NewProfile.serializer(), NewProfile.from(user))
                }
            }
            ProfileBootstrapResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProfileBootstrapResult.Failure(e.toProfileError())
        }

    /** The editable fields of a stored profile (timestamps are ignored when reading). */
    @Serializable
    internal data class ProfileFields(
        val displayName: String? = null,
        val email: String? = null,
        val avatarUrl: String? = null,
    ) {
        /** Provider values win, but a missing (null) provider value never erases a stored one. */
        fun mergedWith(user: AuthUser) =
            ProfileUpdate(
                displayName = user.displayName ?: displayName,
                email = user.email ?: email,
                avatarUrl = user.avatarUrl ?: avatarUrl,
            )
    }

    @Serializable
    internal data class ProfileUpdate(
        val displayName: String?,
        val email: String?,
        val avatarUrl: String?,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    )

    @Serializable
    internal data class NewProfile(
        val uid: String,
        val displayName: String?,
        val email: String?,
        val avatarUrl: String?,
        val createdAt: BaseTimestamp = Timestamp.ServerTimestamp,
        val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp,
    ) {
        companion object {
            fun from(user: AuthUser) = NewProfile(user.uid, user.displayName, user.email, user.avatarUrl)
        }
    }

    private companion object {
        const val USERS = "users"
    }
}

internal fun Throwable.toProfileError(): ProfileError =
    when ((this as? FirebaseFirestoreException)?.code) {
        FirestoreExceptionCode.UNAVAILABLE, FirestoreExceptionCode.DEADLINE_EXCEEDED -> ProfileError.Offline
        FirestoreExceptionCode.PERMISSION_DENIED, FirestoreExceptionCode.UNAUTHENTICATED -> ProfileError.Rejected
        else -> ProfileError.Unknown
    }
