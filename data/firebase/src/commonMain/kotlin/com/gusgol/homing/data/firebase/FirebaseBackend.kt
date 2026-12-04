package com.gusgol.homing.data.firebase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.storage.storage

/** Emulator Suite ports. Keep in sync with `firebase.json`. */
object FirebaseEmulatorPorts {
    const val AUTH = 9099
    const val FIRESTORE = 8080
    const val STORAGE = 9199
}

/**
 * Firebase wiring for the shared code. The default Firebase app itself is created by each platform
 * before this runs: on Android by the Google Services plugin, on iOS by `FirebaseApp.configure()`.
 */
object FirebaseBackend {
    private var emulatorsConfigured = false

    /**
     * Routes Auth, Firestore, and Storage to the local Emulator Suite at [host].
     * Must run before any other Firebase call; repeated calls are ignored.
     */
    fun useEmulators(host: String) {
        if (emulatorsConfigured) return
        Firebase.auth.useEmulator(host, FirebaseEmulatorPorts.AUTH)
        Firebase.firestore.useEmulator(host, FirebaseEmulatorPorts.FIRESTORE)
        Firebase.storage.useEmulator(host, FirebaseEmulatorPorts.STORAGE)
        emulatorsConfigured = true
    }
}
