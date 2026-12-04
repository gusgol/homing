package com.gusgol.homing.data.firebase

import com.gusgol.homing.core.domain.backend.BackendHealth
import com.gusgol.homing.core.domain.backend.BackendHealthCheck
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Firebase-backed [BackendHealthCheck]; callers only see the domain interface. */
fun firebaseBackendHealthCheck(): BackendHealthCheck = FirebaseBackendHealthCheck(Firebase.auth, Firebase.firestore)

/**
 * Writes a probe to `_health/{uid}` for the signed-in user and reads it back. It never signs in by itself, so
 * it cannot create a session behind the app's back. Security Rules allow each user only their own probe.
 */
internal class FirebaseBackendHealthCheck(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) : BackendHealthCheck {
    override suspend fun check(): BackendHealth =
        try {
            val user = auth.currentUser
            if (user == null) {
                BackendHealth.Unhealthy("not-signed-in")
            } else {
                val probe = HealthProbe(nonce = Random.nextLong().toString())
                val document = firestore.collection(HEALTH_COLLECTION).document(user.uid)
                document.set(HealthProbe.serializer(), probe)
                val readBack = document.get().data(HealthProbe.serializer())
                if (readBack == probe) BackendHealth.Healthy else BackendHealth.Unhealthy("probe-mismatch")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Only the error type: messages can contain identifiers or paths.
            BackendHealth.Unhealthy(e::class.simpleName ?: "unknown-error")
        }

    @Serializable
    private data class HealthProbe(
        val nonce: String,
    )

    private companion object {
        const val HEALTH_COLLECTION = "_health"
    }
}
