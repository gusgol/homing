package com.gusgol.homing

import com.gusgol.homing.core.domain.auth.AuthSession
import com.gusgol.homing.data.firebase.FirebaseBackend
import com.gusgol.homing.data.firebase.firebaseAuthRepository
import com.gusgol.homing.data.firebase.firestoreEvaluationRepository
import com.gusgol.homing.data.firebase.firestoreListingRepository
import com.gusgol.homing.data.firebase.firestoreMembershipRepository
import com.gusgol.homing.data.firebase.firestoreSearchRepository
import com.gusgol.homing.data.firebase.firestoreUserProfileRepository
import kotlinx.coroutines.MainScope

/**
 * Composition root for the backend, called once from each platform entry point after the platform
 * has created the default Firebase app.
 *
 * @param firebaseEmulatorHost host of the local Emulator Suite, or null to use the real Firebase project.
 */
fun initializeBackend(firebaseEmulatorHost: String?) {
    if (firebaseEmulatorHost.isNullOrBlank()) return
    FirebaseBackend.useEmulators(firebaseEmulatorHost)
}

/** App-lifetime objects. Created on first use, which must come after [initializeBackend]. */
object AppGraph {
    val dependencies: AppDependencies by lazy {
        AppDependencies(
            session =
                AuthSession(
                    auth = firebaseAuthRepository(),
                    profiles = firestoreUserProfileRepository(),
                    scope = MainScope(),
                ),
            searches = firestoreSearchRepository(),
            memberships = firestoreMembershipRepository(),
            listings = firestoreListingRepository(),
            evaluations = firestoreEvaluationRepository(),
        )
    }
}

/** Platform entry points pass every opened URL here; invite links are kept until a signed-in screen shows them. */
fun openUrl(url: String): Boolean = AppGraph.dependencies.pendingInvites.open(url)

/** Text shared into the app (a listing link, usually inside a message); opens the capture screen. */
fun shareText(text: String): Boolean = AppGraph.dependencies.pendingShares.share(text)

/** An image shared into the app (a screenshot of a listing); opens the capture screen. */
fun shareImage(bytes: ByteArray): Boolean = AppGraph.dependencies.pendingShares.shareImage(bytes)
