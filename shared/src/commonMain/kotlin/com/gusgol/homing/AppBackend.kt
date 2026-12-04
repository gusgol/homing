package com.gusgol.homing

import com.gusgol.homing.data.firebase.FirebaseBackend
import com.gusgol.homing.data.firebase.firebaseBackendHealthCheck
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/**
 * Composition root for the backend, called once from each platform entry point after the platform
 * has created the default Firebase app.
 *
 * @param firebaseEmulatorHost host of the local Emulator Suite, or null to use the real Firebase project.
 */
fun initializeBackend(firebaseEmulatorHost: String?) {
    if (firebaseEmulatorHost.isNullOrBlank()) return
    FirebaseBackend.useEmulators(firebaseEmulatorHost)
    // Local-development diagnostic only: prove the app can reach the emulators.
    MainScope().launch {
        println("Homing backend health (emulator): ${firebaseBackendHealthCheck().check()}")
    }
}
