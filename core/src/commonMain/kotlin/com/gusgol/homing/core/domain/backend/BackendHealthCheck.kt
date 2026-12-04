package com.gusgol.homing.core.domain.backend

/** Result of a backend round-trip check. Provider-agnostic: no SDK types leak out of the data layer. */
sealed interface BackendHealth {
    data object Healthy : BackendHealth

    /** [reason] is a short, privacy-safe description (e.g. an error type), never user data. */
    data class Unhealthy(
        val reason: String,
    ) : BackendHealth
}

/** Verifies the app can authenticate against the backend and read back what it wrote. */
fun interface BackendHealthCheck {
    suspend fun check(): BackendHealth
}
